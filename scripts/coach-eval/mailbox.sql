-- Local replay only, not a migration. A verified subject is still not proof of coaching authority.
-- No foreign key back to workouts: mailbox failures must never block logging or deletion.
create table coach_requests (
  user_id uuid not null default auth.uid() references auth.users(id),
  request_id uuid not null,
  body jsonb not null,
  primary key (user_id, request_id),
  check (octet_length(body::text) <= 2048 and body @> jsonb_build_object(
    'version', 1, 'account', user_id, 'requestId', request_id)),
  check (coalesce(body->>'revision','') ~ '^[0-9a-f]{64}$'),
  check (coalesce((body->>'issued')::bigint >= 0 and
    (body->>'expires')::bigint - (body->>'issued')::bigint between 1 and 604800, false))
);
create table coach_results (
  user_id uuid not null default auth.uid(), request_id uuid not null,
  frame text not null check (octet_length(frame) between 1 and 8192),
  primary key (user_id, request_id),
  foreign key (user_id, request_id) references coach_requests
);
create table coach_withdrawals (
  user_id uuid not null default auth.uid(), request_id uuid not null,
  primary key (user_id, request_id),
  foreign key (user_id, request_id) references coach_requests
);

do $$
declare t text;
begin
  foreach t in array array['coach_requests','coach_results','coach_withdrawals'] loop
    execute format('alter table %I enable row level security', t);
    execute format('revoke all on %I from public, anon, authenticated', t);
    execute format('grant select, insert on %I to authenticated', t);
    execute format('create policy own_read on %I for select to authenticated using (user_id = auth.uid())', t);
  end loop;
end $$;
create policy own_request on coach_requests for insert to authenticated with check (
  user_id = auth.uid() and exists (
    select 1 from workout_sessions s where s.id = (body->>'workout')::uuid and s.user_id = auth.uid()
  )
);
create policy own_result on coach_results for insert to authenticated with check (
  user_id = auth.uid() and exists (
    select 1 from coach_requests q where q.user_id = auth.uid() and q.request_id = coach_results.request_id
      and q.body = (coach_results.frame::jsonb -> 'request')
  )
);
create policy own_withdrawal on coach_withdrawals for insert to authenticated with check (
  user_id = auth.uid() and exists (
    select 1 from coach_requests q where q.user_id = auth.uid() and q.request_id = coach_withdrawals.request_id
  )
);

-- One snapshot per fetch. A terminal marker wins even if the result committed later.
-- Preserve exact text for the receiver, which also rechecks time, scope, evidence and canonical JSON.
create view coach_inbox with (security_invoker = true) as
  select q.request_id, q.body, w.request_id is not null as withdrawn,
         case when w.request_id is null then r.frame end as frame
    from coach_requests q
    left join coach_results r using (user_id, request_id)
    left join coach_withdrawals w using (user_id, request_id);
revoke all on coach_inbox from public, anon, authenticated;
grant select on coach_inbox to authenticated;
