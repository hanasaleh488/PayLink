-- Business values from section 2.6 of the brief. An admin can edit them at runtime.
insert into system_settings (setting_key, setting_value) values
    ('limit.daily.basic', '5000.00'),
    ('limit.daily.verified', '30000.00'),
    ('limit.payment.min', '5.00'),
    ('limit.payment.max', '10000.00'),
    ('fraud.velocity.max-payments', '5'),
    ('fraud.velocity.window-seconds', '60'),
    ('fraud.velocity.block-minutes', '10'),
    ('commission.agent-percent', '40'),
    ('biller.timeout-ms', '10000'),
    ('biller.callback-wait-seconds', '600'),
    ('payment.retry-delays-minutes', '1,5,15'),
    ('notification.max-retries', '3'),
    ('notification.retry-delay-seconds', '30'),
    ('reconciliation.midnight-grace-minutes', '30');

-- PayLink's own accounts. Every money movement is balanced against one of these.
insert into wallets (system_code) values ('CASH_IN'), ('BILLER_CLEARING'), ('FEE_INCOME');

insert into billers (code, name, status) values
    ('ELECTROCO', 'ElectroCo', 'ACTIVE'),
    ('AQUACO',    'AquaCo',    'ACTIVE'),
    ('TOPUPNET',  'TopUpNet',  'ACTIVE'),
    ('NETCO',     'NetCo',     'DISABLED');   -- optional in the brief: no adapter yet

insert into services (biller_id, name, service_type, input_label, input_pattern, min_amount, max_amount, status)
select b.biller_id, s.name, s.service_type, s.label, s.pattern, s.min_amount, s.max_amount, 'ACTIVE'
from (values
    ('ELECTROCO', 'Electricity bill', 'ELECTRICITY', 'Meter number',      '[0-9]{6,14}',        5.00, 10000.00),
    ('AQUACO',    'Water bill',       'WATER',       'Consumer number',   '[0-9]{6,14}',        5.00, 10000.00),
    ('TOPUPNET',  'Mobile top-up',    'MOBILE',      'Phone number',      '01[0125][0-9]{8}',   5.00,  1000.00),
    ('NETCO',     'Internet bill',    'INTERNET',    'Landline number',   '0[0-9]{8,9}',        5.00, 10000.00)
) as s (code, name, service_type, label, pattern, min_amount, max_amount)
join billers b on b.code = s.code;

insert into fee_rules (service_id, fee_type, fee_value, min_fee, max_amount)
select s.service_id, f.fee_type, f.fee_value, f.min_fee, f.max_amount
from (values
    ('ELECTRICITY', 'FIXED',      2.50, null::numeric, null::numeric),
    ('WATER',       'FIXED',      2.50, null, null),
    ('MOBILE',      'PERCENTAGE', 1.50, 1.00, null),
    ('INTERNET',    'TIERED',     2.00, null, 200.00),
    ('INTERNET',    'TIERED',     4.00, null, null)
) as f (service_type, fee_type, fee_value, min_fee, max_amount)
join services s on s.service_type = f.service_type;
