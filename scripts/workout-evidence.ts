import { byPosition, compact, type Row } from './coach-sessions.ts';

// Keep auxiliary evidence out of the compact session digest used for review and follow-up identity.
export function workoutEvidence(sessions: Row[], versions: Row[], catalog: Row[]) {
  const exercises = new Map(catalog.map(e => [e.id, e.slug]));
  const slug = (id: string) => {
    const value = exercises.get(id);
    if (!value) throw Error('Unknown exercise in workout history');
    return value;
  };
  const programs = new Map(versions.map(p => [p.id, p]));
  return {
    programs: versions.map(p => ({
      key: p.key, version: p.version, starts_on: p.starts_on,
      workouts: p.program_workouts.toSorted((a: Row, b: Row) => a.sequence_position - b.sequence_position)
        .map((w: Row) => ({ key: w.key, exercises: w.program_exercises.toSorted(byPosition).map((e: Row) => compact({
          slug: slug(e.exercise_id), sets: e.sets, rep_min: e.rep_min, rep_max: e.rep_max,
          rir_min: e.rir_min, rir_max: e.rir_max, load: e.load, unit: e.unit,
          rest_min_s: e.rest_s_min, rest_max_s: e.rest_s_max,
        })) })),
    })),
    sessions: sessions.map(s => {
      const p = programs.get(s.program_id);
      if (s.program_id && !p) throw Error('Missing workout program version');
      const start = Date.parse(s.started_at);
      const end = Date.parse(s.finished_at);
      return compact({
        number: s.number, program: p?.key, version: p?.version, workout: s.program_workout_key,
        exercises: s.session_exercises.toSorted(byPosition).map((e: Row) => compact({
          slug: slug(e.exercise_id), replaced: e.substituted_for ? slug(e.substituted_for) : undefined,
          sets: e.session_sets.toSorted(byPosition).map((t: Row) => {
            const logged = Date.parse(t.logged_at);
            // Relative log times preserve intervals without exporting time of day. Never infer starts.
            return compact({
              logged_offset_s: logged >= start && logged <= end ? Math.round((logged - start) / 1000) : undefined,
              rest_target_s: t.rest_target_s, rest_extra_s: t.rest_extra_s,
            });
          }),
        })),
      });
    }),
  };
}
