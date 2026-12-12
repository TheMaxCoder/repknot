import { HandoffReplay } from "./handoff.ts";

function check(value: unknown, message: string): asserts value {
  if (!value) throw Error(message);
}

function input(revision = 1) {
  const scope = { owner: "owner", sessions: [{ id: "workout", revision, exercises: [] }] };
  return Promise.resolve({
    batch: {
      owner: scope.owner, before: scope, after: structuredClone(scope),
      rows: [{
        id: "workout", user_id: scope.owner, number: 1, light: false, revision,
        performed_on: "2025-05-01", session_exercises: [],
      }],
    },
    checkins: [], context: [], program: { name: "Example" }, coach_notes: [], metadata: { sessions: 1 },
  });
}

const files = ["sessions", "checkins", "context", "program", "coach_notes", "export"];

Deno.test("every interrupted write invalidates older evidence; a new complete refresh recovers", async () => {
  using replay = new HandoffReplay();
  for (const stop of ["load", ...files]) {
    const read = await replay.refresh(input);
    check(read && await read(), "missing baseline");
    const fault = Error("synthetic interruption");
    try {
      await replay.refresh(() => {
        if (stop === "load") throw fault;
        return input(2);
      }, (file) => {
        if (file === stop) throw fault;
      });
      throw Error("fault not exercised");
    } catch (error) {
      if (error !== fault) throw error;
    }
    check(await read() === null, `stale after ${stop}`);
  }
  const recovered = await replay.refresh(input);
  check(recovered && await recovered(), "refresh did not recover");
});

Deno.test("block a concurrent reader and writer, including during data acquisition", async () => {
  using replay = new HandoffReplay();
  const previous = await replay.refresh(input);
  check(previous, "missing baseline");
  const current = await replay.refresh(async () => {
    check(await previous() === null, "read during refresh");
    check(await replay.refresh(() => { throw Error("overlapping load"); }) === null, "second writer");
    return input(2);
  });
  check(current, "refresh failed");
  check(await previous() === null, "identical files revived a retired revision");
  const result = await current();
  check(result && result.evidence[0].revision === 2, "wrong revision");
  result.evidence[0].revision = 9;
  check((await current())?.evidence[0].revision === 2, "caller modified the next read");
  check(!JSON.stringify(result.context).includes("revision"), "technical fields leaked");
  check(Object.keys(result.context).length === files.length, "incomplete context");
  const disk = Array.from(Deno.readDirSync(replay.dir), (entry) => entry.name).sort();
  check(disk.join() === [".generation", ...files.map((f) => `${f}.json`)].sort().join(), "unexpected storage");
});

Deno.test("missing, partial and valid but different context files all block use", async () => {
  using replay = new HandoffReplay();
  for (const name of files) {
    const read = await replay.refresh(input);
    check(read, "missing baseline");
    const path = `${replay.dir}/${name}.json`;
    for (const text of ["{", '{"other":true}']) {
      await Deno.writeTextFile(path, text);
      check(await read() === null, `changed ${name}`);
    }
    await Deno.remove(path);
    check(await read() === null, `missing ${name}`);
  }
});
