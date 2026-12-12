// Pure projections only. Importing this module must never sign in or write the Health workspace.
// deno-lint-ignore no-explicit-any
export type Row = Record<string, any>;
export const byPosition = (a: Row, b: Row) => a.position - b.position;
/** Drops null/empty fields so the files stay short for a model to read. */
export const compact = (o: Row): Row => Object.fromEntries(Object.entries(o).filter(([, v]) =>
  v !== null && v !== undefined && v !== "" && !(Array.isArray(v) && v.length === 0)));
function minutes(start?: string, end?: string): number | undefined {
  if (!start || !end) return undefined;
  const m = Math.round((Date.parse(end) - Date.parse(start)) / 60000);
  return m >= 0 ? m : undefined;
}

export function healthSessions(rows: Row[]): Row[] {
  return rows.map((s) => compact({
    number: s.number, date: s.performed_on, title: s.title, source: s.source,
    workout: s.program_workout_key, light: s.light || undefined,
    minutes: minutes(s.started_at, s.finished_at), notes: s.notes,
    exercises: s.session_exercises.toSorted(byPosition).map((e: Row) => compact({
      name: e.exercise_name, substituted: e.substituted_for ? true : undefined,
      plan: e.planned_sets ? compact({ sets: e.planned_sets, reps: e.planned_rep_min ? `${e.planned_rep_min}-${e.planned_rep_max}` : undefined,
        rir: e.planned_rir_min != null ? `${e.planned_rir_min}-${e.planned_rir_max}` : undefined,
        load: e.planned_load, unit: e.planned_unit }) : undefined,
      notes: e.notes,
      sets: e.session_sets.toSorted(byPosition).map((t: Row) => compact({
        load: t.load, unit: t.unit, reps: t.reps, seconds: t.duration_s, rir: t.rir, notes: t.notes })),
    })),
  }));
}
