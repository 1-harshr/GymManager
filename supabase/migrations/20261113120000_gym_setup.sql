-- First-time setup for a new gym: the owner adds plans and brings in members before Home opens,
-- and imported members can come with the membership they already have.

-- When the owner finished (or skipped) first-time setup; null until then. Gyms set up before this
-- existed count as set up.
alter table public.gyms add column set_up_at timestamptz;
update public.gyms set set_up_at = created_at;

-- Marks the caller's gym as set up. Owners only; calling it again keeps the first time.
create function public.finish_gym_setup() returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  if not private.is_owner() then
    raise exception 'not_owner';
  end if;
  update public.gyms set set_up_at = coalesce(set_up_at, now()) where id = private.current_gym_id();
end;
$$;

-- Adds members from an import file, each with the membership they already have and what has been
-- paid towards it, all or nothing. Each item is a member's fields plus an optional "membership"
-- object shaped like an add_memberships item (without member_id). Returns how many were added.
create function public.import_members(items jsonb)
returns int
language plpgsql
set search_path = ''
as $$
declare
  item jsonb;
  ms jsonb;
  gym uuid := private.current_gym_id();
  new_member_id uuid;
  new_membership_id uuid;
  added int := 0;
begin
  if gym is null then
    raise exception 'not_in_gym';
  end if;
  for item in select * from jsonb_array_elements(items) loop
    insert into public.members (gym_id, name, phone, gender, date_of_birth, notes, joined_on)
    values (
      gym,
      trim(item ->> 'name'),
      nullif(trim(item ->> 'phone'), ''),
      (item ->> 'gender')::public.gender,
      (item ->> 'date_of_birth')::date,
      nullif(trim(item ->> 'notes'), ''),
      (item ->> 'joined_on')::date
    )
    returning id into new_member_id;

    ms := item -> 'membership';
    if ms is not null and jsonb_typeof(ms) = 'object' then
      insert into public.memberships (gym_id, member_id, plan_id, plan_name, start_date, end_date, price, discount)
      values (
        gym,
        new_member_id,
        nullif(ms ->> 'plan_id', '')::uuid,
        ms ->> 'plan_name',
        (ms ->> 'start_date')::date,
        (ms ->> 'end_date')::date,
        (ms ->> 'price')::bigint,
        coalesce((ms ->> 'discount')::bigint, 0)
      )
      returning id into new_membership_id;

      if ms ? 'payment' and jsonb_typeof(ms -> 'payment') = 'object' then
        insert into public.payments (gym_id, membership_id, amount, mode, paid_on)
        values (
          gym,
          new_membership_id,
          (ms -> 'payment' ->> 'amount')::bigint,
          (ms -> 'payment' ->> 'mode')::public.payment_mode,
          (ms -> 'payment' ->> 'paid_on')::date
        );
      end if;
    end if;

    added := added + 1;
  end loop;
  return added;
end;
$$;

revoke execute on function public.finish_gym_setup() from public, anon;
revoke execute on function public.import_members(jsonb) from public, anon;
grant execute on function public.finish_gym_setup() to authenticated;
grant execute on function public.import_members(jsonb) to authenticated;
