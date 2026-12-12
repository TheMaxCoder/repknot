// Offline experiment only. Never point a replay at a real workspace.
import { type Batch, refreshViews } from "./refresh.ts";

interface Input {
  batch: Batch;
  checkins: unknown[];
  context: unknown[];
  program: unknown;
  coach_notes: unknown[];
  metadata: Record<string, unknown>;
}

async function hash(text: string) {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text))).toHex();
}

/** The synthetic writer and reader must share a stable lock inode, separate from the files they replace. */
export class HandoffReplay {
  readonly dir = Deno.makeTempDirSync({ prefix: "coach-replay-" });

  [Symbol.dispose]() {
    Deno.removeSync(this.dir, { recursive: true });
  }

  private async acquire() {
    const file = await Deno.open(`${this.dir}/.generation`, { read: true, write: true, create: true });
    try {
      if (await file.tryLock(true)) return file;
    } catch (error) {
      file.close();
      throw error;
    }
    file.close();
    return null;
  }

  async refresh(load: () => Promise<Input>, afterWrite?: (name: string) => void) {
    using lock = await this.acquire();
    if (!lock) return null;
    // Invalidate before loading. A failed attempt must not let the previous one appear current.
    await lock.truncate(0);
    const { batch, checkins, context, program, coach_notes, metadata } = await load();
    const { health, evidence } = refreshViews(batch);
    const files = { sessions: health, checkins, context, program, coach_notes, export: metadata };
    const hashes = new Map<string, string>();
    for (const [name, value] of Object.entries(files)) {
      const json = JSON.stringify(value, null, 1);
      if (json === undefined) throw Error("Missing refresh input");
      const text = json + "\n";
      hashes.set(name, await hash(text));
      await Deno.writeTextFile(`${this.dir}/${name}.json`, text);
      afterWrite?.(name);
    }
    // Even if a correction leaves compact files byte-identical, it must retire the old evidence.
    const generation = crypto.randomUUID();
    const bytes = new TextEncoder().encode(generation);
    if (await lock.write(bytes) !== bytes.length) throw Error("Incomplete generation marker");
    return () => this.read(generation, hashes, evidence);
  }

  private async read(generation: string, hashes: Map<string, string>, evidence: ReturnType<typeof refreshViews>["evidence"]) {
    using lock = await this.acquire();
    if (!lock) return null;
    try {
      if (await Deno.readTextFile(`${this.dir}/.generation`) !== generation) return null;
      const context: Record<string, unknown> = {};
      for (const [name, expected] of hashes) {
        const text = await Deno.readTextFile(`${this.dir}/${name}.json`);
        if (await hash(text) !== expected) return null;
        context[name] = JSON.parse(text);
      }
      // Return the checked values, never paths which could change after unlock.
      return { context, evidence: structuredClone(evidence) };
    } catch (error) {
      if (error instanceof Deno.errors.NotFound) return null;
      throw error;
    }
  }
}
