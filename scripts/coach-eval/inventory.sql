-- Independent of the nested data read. One statement, one PostgreSQL snapshot.
select jsonb_build_object('owner', auth.uid(), 'sessions', coalesce(jsonb_agg(jsonb_build_object(
  'id', s.id, 'revision', s.revision, 'exercises', coalesce((
    select jsonb_agg(jsonb_build_object('id', e.id, 'sets', (
      select count(*) from session_sets t where t.session_exercise_id = e.id
    ))) from session_exercises e where e.session_id = s.id
  ), '[]'::jsonb)
)), '[]'::jsonb)) from workout_sessions s;
