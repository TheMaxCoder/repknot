-- Only the owner can join this private channel. Never replicate workout rows.
create policy "receive own workout signal" on realtime.messages
  for select to authenticated
  using (extension = 'broadcast'
    and (select realtime.topic()) = 'workout:' || (select auth.uid())::text
    and topic = (select realtime.topic()));

create function public.signal_workout_change() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  recipient uuid := case when tg_op = 'DELETE' then old.user_id else new.user_id end;
  channel text := 'workout:' || recipient::text;
begin
  -- The exercise and set triggers can touch a session repeatedly in one upload.
  if current_setting('repknot.signalled', true) is distinct from channel then
    perform realtime.send('{}'::jsonb, 'changed', channel, true);
    perform set_config('repknot.signalled', channel, true);
  end if;
  return null;
exception when others then
  -- A subscription outage must not reject a workout. Reconcile on reconnect.
  raise warning 'Workout notification unavailable';
  return null;
end
$$;
revoke all on function public.signal_workout_change() from public, anon, authenticated;

create trigger signal_workout_change after insert or update or delete
on public.workout_sessions for each row execute function public.signal_workout_change();
