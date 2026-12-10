begin;
select plan(20);

insert into auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    created_at, updated_at, raw_app_meta_data, raw_user_meta_data
)
values
    (
        '00000000-0000-4000-8000-000000000001', 'authenticated', 'authenticated',
        'owner-a@example.test', '', now(), now(), now(),
        '{"provider":"email","providers":["email"]}'::jsonb, '{}'::jsonb
    ),
    (
        '00000000-0000-4000-8000-000000000002', 'authenticated', 'authenticated',
        'owner-b@example.test', '', now(), now(), now(),
        '{"provider":"email","providers":["email"]}'::jsonb, '{}'::jsonb
    ),
    (
        '00000000-0000-4000-8000-000000000003', 'authenticated', 'authenticated',
        'tenant-a@example.test', '', now(), now(), now(),
        '{"provider":"email","providers":["email"]}'::jsonb, '{}'::jsonb
    );

insert into public.properties (id, owner_id, name, address, client_mutation_id)
values
    (
        '00000000-0000-4000-8000-000000000101',
        '00000000-0000-4000-8000-000000000001',
        'Owner A home', 'A address',
        '00000000-0000-4000-8000-000000000501'
    ),
    (
        '00000000-0000-4000-8000-000000000102',
        '00000000-0000-4000-8000-000000000002',
        'Owner B home', 'B address',
        '00000000-0000-4000-8000-000000000502'
    );

insert into public.tenants (id, owner_id, property_id, name, email, client_mutation_id)
values
    (
        '00000000-0000-4000-8000-000000000201',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000101',
        'Tenant A', 'tenant-a@example.test',
        '00000000-0000-4000-8000-000000000511'
    ),
    (
        '00000000-0000-4000-8000-000000000202',
        '00000000-0000-4000-8000-000000000002',
        '00000000-0000-4000-8000-000000000102',
        'Tenant B', 'tenant-b@example.test',
        '00000000-0000-4000-8000-000000000512'
    );

insert into public.account_memberships (owner_id, user_id, role, tenant_id)
values (
    '00000000-0000-4000-8000-000000000001',
    '00000000-0000-4000-8000-000000000003',
    'tenant',
    '00000000-0000-4000-8000-000000000201'
);

insert into public.leases (
    id, owner_id, property_id, tenant_id, rent_amount, starts_on, due_day, client_mutation_id
)
values
    (
        '00000000-0000-4000-8000-000000000301',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000101',
        '00000000-0000-4000-8000-000000000201',
        12500.00, current_date - 90, 5,
        '00000000-0000-4000-8000-000000000521'
    ),
    (
        '00000000-0000-4000-8000-000000000302',
        '00000000-0000-4000-8000-000000000002',
        '00000000-0000-4000-8000-000000000102',
        '00000000-0000-4000-8000-000000000202',
        9000.00, current_date - 90, 5,
        '00000000-0000-4000-8000-000000000522'
    );

insert into public.charges (
    id, owner_id, tenant_id, lease_id, description, amount, due_date, client_mutation_id
)
values
    (
        '00000000-0000-4000-8000-000000000401',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000201',
        '00000000-0000-4000-8000-000000000301',
        'Older charge', 500.00, current_date - 45,
        '00000000-0000-4000-8000-000000000531'
    ),
    (
        '00000000-0000-4000-8000-000000000402',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000201',
        '00000000-0000-4000-8000-000000000301',
        'Recent charge', 600.00, current_date - 10,
        '00000000-0000-4000-8000-000000000532'
    ),
    (
        '00000000-0000-4000-8000-000000000403',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000201',
        '00000000-0000-4000-8000-000000000301',
        'Future charge', 100.00, current_date + 5,
        '00000000-0000-4000-8000-000000000533'
    );

insert into public.tenant_invites (owner_id, tenant_id, invited_email, token_hash, expires_at)
values (
    '00000000-0000-4000-8000-000000000002',
    '00000000-0000-4000-8000-000000000202',
    'tenant-b@example.test',
    pg_catalog.encode(extensions.digest(repeat('x', 32), 'sha256'), 'hex'),
    now() + interval '1 day'
);

select ok(
    (
        select bool_and(c.relrowsecurity)
        from pg_catalog.pg_class c
        join pg_catalog.pg_namespace n on n.oid = c.relnamespace
        where n.nspname = 'public'
          and c.relkind = 'r'
          and c.relname in (
              'profiles', 'account_memberships', 'properties', 'tenants', 'leases',
              'charges', 'invoices', 'payments', 'payment_allocations', 'proofs',
              'reports', 'notifications', 'tenant_invites', 'client_mutations'
          )
    ),
    'RLS is enabled on every public application table'
);

set local role authenticated;
select set_config('request.jwt.claim.sub', '00000000-0000-4000-8000-000000000001', true);
select set_config('request.jwt.claims', '{"sub":"00000000-0000-4000-8000-000000000001","role":"authenticated","email":"owner-a@example.test"}', true);
select is((select count(*)::integer from public.properties), 1, 'owner sees only own property');
select is(
    (select count(*)::integer from public.properties where id = '00000000-0000-4000-8000-000000000102'),
    0,
    'owner cannot read another owner property'
);
select is((select count(*)::integer from public.tenant_invites), 0, 'owner cannot read another owner invite');

select set_config('request.jwt.claim.sub', '00000000-0000-4000-8000-000000000003', true);
select set_config('request.jwt.claims', '{"sub":"00000000-0000-4000-8000-000000000003","role":"authenticated","email":"tenant-a@example.test"}', true);
select is((select count(*)::integer from public.properties), 1, 'tenant sees assigned property');
select is(
    (select count(*)::integer from public.properties where id = '00000000-0000-4000-8000-000000000102'),
    0,
    'tenant cannot read unrelated property'
);
select is((select count(*)::integer from public.tenant_invites), 0, 'tenant cannot list invitation tokens');
select lives_ok(
    $test$insert into public.proofs (owner_id, tenant_id, object_path, mime_type, size_bytes)
          values (
              '00000000-0000-4000-8000-000000000001',
              '00000000-0000-4000-8000-000000000201',
              '00000000-0000-4000-8000-000000000001/00000000-0000-4000-8000-000000000201/proof.png',
              'image/png',
              32
          )$test$,
    'tenant can submit own pending proof'
);
select is((select count(*)::integer from public.proofs), 1, 'tenant can read own submitted proof');
select throws_ok(
    $test$insert into public.proofs (owner_id, tenant_id, object_path, mime_type, size_bytes)
          values (
              '00000000-0000-4000-8000-000000000002',
              '00000000-0000-4000-8000-000000000202',
              '00000000-0000-4000-8000-000000000002/00000000-0000-4000-8000-000000000202/forbidden.png',
              'image/png',
              32
          )$test$,
    '42501',
    null,
    'tenant cannot submit proof for another account'
);
select throws_ok(
    $$select public.accept_tenant_invite(repeat('x', 32))$$,
    '42501',
    null,
    'invite acceptance fails for a different authenticated email'
);
select throws_ok(
    $test$insert into public.tenant_invites (owner_id, tenant_id, invited_email, token_hash, expires_at)
          values (
              '00000000-0000-4000-8000-000000000001',
              '00000000-0000-4000-8000-000000000201',
              'tenant-a@example.test',
              'tenant-must-not-create-invite',
              now() + interval '1 day'
          )$test$,
    '42501',
    null,
    'tenant cannot create invitations'
);

select set_config('request.jwt.claim.sub', '00000000-0000-4000-8000-000000000001', true);
select set_config('request.jwt.claims', '{"sub":"00000000-0000-4000-8000-000000000001","role":"authenticated","email":"owner-a@example.test"}', true);
select lives_ok(
    $$select public.record_payment(
        '00000000-0000-4000-8000-000000000701',
        '00000000-0000-4000-8000-000000000001',
        '00000000-0000-4000-8000-000000000201',
        '00000000-0000-4000-8000-000000000301',
        200.00,
        'cash',
        now(),
        '00000000-0000-4000-8000-000000000601'
    )$$,
    'payment posting is transactional'
);
select is(
    (select sum(a.amount) from public.payment_allocations a
     join public.payments p on p.id = a.payment_id
     where p.client_mutation_id = '00000000-0000-4000-8000-000000000601'),
    200.00::numeric,
    'payment allocation total is exact'
);
select is(
    (select outstanding from public.charge_balances where charge_id = '00000000-0000-4000-8000-000000000401'),
    300.00::numeric,
    'payment is allocated to oldest charge first'
);
select is(
    (select days_31_60 from public.tenant_aging where owner_id = '00000000-0000-4000-8000-000000000001'),
    300.00::numeric,
    'aging reports remaining 31-60 day balance'
);
select is(
    (select days_1_30 from public.tenant_aging where owner_id = '00000000-0000-4000-8000-000000000001'),
    600.00::numeric,
    'aging reports 1-30 day balance'
);
select is(
    (select current_amount from public.tenant_aging where owner_id = '00000000-0000-4000-8000-000000000001'),
    100.00::numeric,
    'aging reports not-yet-due balance'
);
select is(
    (select total_outstanding from public.tenant_aging where owner_id = '00000000-0000-4000-8000-000000000001'),
    1000.00::numeric,
    'statement aging total reconciles to open balances'
);
select throws_ok(
    $test$insert into public.properties (owner_id, name, address, client_mutation_id)
          values (
              '00000000-0000-4000-8000-000000000001',
              'Duplicate mutation',
              'Duplicate address',
              '00000000-0000-4000-8000-000000000501'
          )$test$,
    '23505',
    null,
    'duplicate client mutation is rejected idempotently'
);

select * from finish();
rollback;
