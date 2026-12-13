import { healthSessions } from "./coach-sessions.ts";
import { workoutEvidence } from './workout-evidence.ts';

Deno.test('history follows the recorded version and ordered sets without exposing identifiers or raw notes', () => {
  const catalog = [{ id: 'private-a', slug: 'press' }, { id: 'private-b', slug: 'row' }];
  const versions = [1, 2].map(version => ({ id: `private-${version}`, key: 'split', version,
    program_workouts: [{ key: 'A', program_exercises: [{ exercise_id: 'private-a', sets: version, rest_s_max: 90 }] }] }));
  const input = [{ number: 1, program_id: 'private-1', program_workout_key: 'A',
    started_at: '2026-01-01T12:00:00Z', finished_at: '2026-01-01T12:10:00Z', session_exercises: [
      { exercise_id: 'private-b', substituted_for: 'private-a', notes: 'private', session_sets: [
        { position: 2, logged_at: '2026-01-01T12:12:00Z' }, { position: 1, logged_at: null },
        { position: 0, logged_at: '2026-01-01T12:03:00Z', rest_target_s: 150, rest_extra_s: 30 },
      ] },
    ] }];
  const result = workoutEvidence(input, versions, catalog);
  const row = result.sessions[0];
  if (row.version !== 1 || result.programs[0].workouts[0].exercises[0].rest_max_s !== 90 ||
      row.exercises[0].replaced !== 'press' || row.exercises[0].slug !== 'row' ||
      JSON.stringify(row.exercises[0].sets) !== '[{"logged_offset_s":180,"rest_target_s":150,"rest_extra_s":30},{},{}]' ||
      /private|12:03/.test(JSON.stringify(result))) throw Error('wrong evidence');
  for (const run of [() => workoutEvidence(input, [], catalog), () => workoutEvidence(input, versions, [])]) {
    let rejected = false;
    try { run(); } catch { rejected = true; }
    if (!rejected) throw Error('Missing reference was guessed');
  }
});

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
