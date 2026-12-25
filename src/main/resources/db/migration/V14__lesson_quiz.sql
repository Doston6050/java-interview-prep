create table quiz_result (
    id          bigserial primary key,
    user_id     bigint      not null references app_user (id) on delete cascade,
    lesson_id   bigint      not null references lesson (id) on delete cascade,
    total       integer     not null,
    last_score  integer     not null,
    best_score  integer     not null,
    attempts    integer     not null default 0,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now(),
    unique (user_id, lesson_id)
);

create index idx_quiz_result_user on quiz_result (user_id, updated_at);
