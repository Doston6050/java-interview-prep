alter table refresh_token add column session_id varchar(36);
alter table refresh_token add column last_activity_at timestamptz not null default now();
update refresh_token set session_id = gen_random_uuid()::text where session_id is null;
alter table refresh_token alter column session_id set not null;
create index idx_refresh_token_session on refresh_token (session_id);
