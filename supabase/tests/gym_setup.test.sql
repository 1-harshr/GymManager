-- First-time setup, and importing members with the memberships they already have.
-- Run with `supabase test db`. Everything is rolled back afterwards.

begin;
create extension if not exists pgtap with schema extensions;
select plan(10);

insert into auth.users (id, email) values
  ('e1000000-0000-4000-8000-000000000001', 'owner-a@test'),
  ('e1000000-0000-4000-8000-000000000002', 'staff-a@test'),
  ('e2000000-0000-4000-8000-000000000001', 'owner-b@test');

create function pg_temp.sign_in(user_id uuid) returns void language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id, 'role', 'authenticated')::text, true);
$$;
grant execute on all functions in schema pg_temp to authenticated;

select pg_temp.sign_in('e1000000-0000-4000-8000-000000000001');
set local role authenticated;
select public.create_gym('Gym A', null, 'Asha');
select is((select set_up_at from gyms), null, 'a new gym starts not set up');

select public.finish_gym_setup();
select isnt((select set_up_at from gyms), null, 'the owner finishes setup');
reset role;

insert into gym_staff (gym_id, user_id, role)
select id, 'e1000000-0000-4000-8000-000000000002', 'staff' from gyms where name = 'Gym A';
insert into plans (id, gym_id, name, duration_value, duration_unit, default_price)
select 'ea300000-0000-4000-8000-000000000001', id, 'Monthly', 1, 'MONTHS', 1000 from gyms where name = 'Gym A';

select pg_temp.sign_in('e1000000-0000-4000-8000-000000000002');
set local role authenticated;
select throws_ok($$select public.finish_gym_setup()$$, 'P0001', 'not_owner', 'staff cannot mark the gym set up');

select is(
  public.import_members($$[
    {"name": " Ravi ", "phone": "9876543210", "gender": "MALE", "joined_on": "2026-01-10",
     "membership": {"plan_id": "ea300000-0000-4000-8000-000000000001", "plan_name": "Monthly",
       "start_date": "2026-11-01", "end_date": "2026-11-30", "price": 1000,
       "payment": {"amount": 600, "mode": "CASH", "paid_on": "2026-11-01"}}},
    {"name": "Sita", "joined_on": "2026-02-01",
     "membership": {"plan_name": "Gold", "start_date": "2026-10-01", "end_date": "2026-12-31", "price": 3000}},
    {"name": "Kabir", "joined_on": "2026-03-01"}
  ]$$::jsonb),
  3,
  'staff import members, and get back how many were added'
);
select results_eq(
  'select name, phone, gender::text from members order by name',
  $$values ('Kabir', null, null), ('Ravi', '9876543210', 'MALE'), ('Sita', null, null)$$,
  'members are saved with their details, names trimmed'
);
select results_eq(
  'select m.name, ms.plan_name, ms.plan_id is not null, ms.end_date, ms.price from memberships ms join members m on m.id = ms.member_id order by m.name',
  $$values ('Ravi', 'Monthly', true, '2026-11-30'::date, 1000::bigint), ('Sita', 'Gold', false, '2026-12-31'::date, 3000::bigint)$$,
  'each membership is saved against its member, with or without a plan'
);
select results_eq(
  'select amount, paid_on from payments',
  $$values (600::bigint, '2026-11-01'::date)$$,
  'what was already paid is saved as a payment'
);
select throws_ok(
  $$select public.import_members('[{"name": "Tara", "joined_on": "2026-01-01"},
    {"name": "Uma", "joined_on": "2026-01-01", "membership": {"plan_name": "Monthly", "start_date": "2026-11-01",
      "end_date": "2026-11-30", "price": 500, "payment": {"amount": 600, "mode": "CASH", "paid_on": "2026-11-01"}}}]')$$,
  'P0001', 'overpayment', 'a payment above the price is rejected'
);
select is((select count(*) from members)::int, 3, 'a rejected import adds no one');
reset role;

select pg_temp.sign_in('e2000000-0000-4000-8000-000000000001');
set local role authenticated;
select throws_ok(
  $$select public.import_members('[{"name": "Zed", "joined_on": "2026-01-01"}]')$$,
  'P0001', 'not_in_gym', 'someone without a gym cannot import'
);
reset role;

select * from finish();
rollback;
