import { healthSessions } from "./coach-sessions.ts";

Deno.test("Health keeps compact fields and ordering without mutating the shared rows", () => {
  const rows = [{
    id: "session", revision: 3, number: 7, performed_on: "2025-05-01", title: "Example",
    source: "demo", program_workout_key: "one", light: true, notes: "session marker",
    started_at: "2025-05-01T09:00:00Z", finished_at: "2025-05-01T09:03:30Z",
    session_exercises: [
      { exercise_name: "Empty", position: 2, session_sets: [] },
      {
        exercise_id: "lift", exercise_name: "Demo", position: 1, substituted_for: "another",
        planned_sets: 2, planned_rep_min: 3, planned_rep_max: 5, planned_rir_min: 0, planned_rir_max: 1,
        planned_load: 0, planned_unit: "plates", notes: "exercise marker",
        session_sets: [
          { position: 4, unit: "bodyweight", load: null, duration_s: 12, notes: "set marker" },
          { position: 0, unit: "plates", load: 0, reps: 3.5, rir: 0, notes: "" },
        ],
      },
    ],
  }, {
    number: 8, performed_on: "2025-05-02", light: false, title: "", notes: null, session_exercises: [],
    started_at: "2025-05-02T09:00:00Z", finished_at: "2025-05-02T08:00:00Z",
  }];
  const before = JSON.stringify(rows);
  const expected = [{
    number: 7, date: "2025-05-01", title: "Example", source: "demo", workout: "one", light: true,
    minutes: 4, notes: "session marker", exercises: [{
      name: "Demo", substituted: true, plan: { sets: 2, reps: "3-5", rir: "0-1", load: 0, unit: "plates" },
      notes: "exercise marker", sets: [
        { load: 0, unit: "plates", reps: 3.5, rir: 0 },
        { unit: "bodyweight", seconds: 12, notes: "set marker" },
      ],
    }, { name: "Empty" }],
  }, { number: 8, date: "2025-05-02" }];
  if (JSON.stringify(healthSessions(rows)) !== JSON.stringify(expected)) throw Error("compact output changed");
  if (JSON.stringify(rows) !== before) throw Error("input mutated");
});
