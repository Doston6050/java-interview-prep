create table study_plan (
    id              bigserial primary key,
    user_id         bigint      not null unique references app_user (id) on delete cascade,
    interview_date  date        not null,
    daily_minutes   integer     not null check (daily_minutes in (30, 60, 90)),
    skip_days       varchar(80) not null default '',
    start_date      date        not null,
    day_date        date,
    day_lessons     text        not null default '',
    carried         integer     not null default 0,
    created_at      timestamptz not null default now(),
    updated_at      timestamptz not null default now()
);
