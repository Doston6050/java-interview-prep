create table ai_usage (
    id            bigserial primary key,
    user_id       bigint      not null references app_user (id) on delete cascade,
    usage_date    date        not null,
    request_count integer     not null default 0,
    unique (user_id, usage_date)
);

create table answer_attempt (
    id                 bigserial primary key,
    user_id            bigint      not null references app_user (id) on delete cascade,
    question_id        bigint      not null references question (id) on delete cascade,
    parent_attempt_id  bigint references answer_attempt (id) on delete cascade,
    asked_question     text        not null,
    answer             text        not null,
    score              integer     not null check (score between 0 and 10),
    verdict            text        not null,
    result             jsonb       not null,
    follow_up          text,
    provider           varchar(50),
    created_at         timestamptz not null default now(),
    updated_at         timestamptz not null default now()
);

create index idx_attempt_user_question on answer_attempt (user_id, question_id);
create index idx_attempt_user_created on answer_attempt (user_id, created_at);
