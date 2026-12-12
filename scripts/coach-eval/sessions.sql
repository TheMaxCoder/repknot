-- Synthetic replay only. Keep parent and child identity until the two projections split.
select coalesce(jsonb_agg(to_jsonb(workout) order by performed_on, number), '[]'::jsonb)
from (
  select id, user_id, revision, number, performed_on, title, notes, source, light,
         program_workout_key, started_at, finished_at, coalesce((
    select jsonb_agg(to_jsonb(exercise)) from (
      select id, session_id, user_id, exercise_id, position, exercise_name, substituted_for,
             planned_sets, planned_rep_min, planned_rep_max, planned_rir_min, planned_rir_max,
             planned_load, planned_unit, notes, coalesce((
        select jsonb_agg(to_jsonb(work_set)) from (
          select id, session_id, user_id, session_exercise_id, position, load, unit, reps, duration_s, rir, notes
          from session_sets t where t.session_exercise_id = e.id
        ) work_set
      ), '[]'::jsonb) as session_sets
      from session_exercises e where e.session_id = s.id
    ) exercise
  ), '[]'::jsonb) as session_exercises
  from workout_sessions s
) workout;
