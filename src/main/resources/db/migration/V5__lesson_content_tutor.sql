create table lesson_content (
    id           bigserial primary key,
    lesson_id    bigint      not null unique references lesson (id) on delete cascade,
    blocks       jsonb       not null,
    status       varchar(20) not null,
    provider     varchar(50),
    content_hash varchar(64) not null,
    version      integer     not null default 1,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);

create table tutor_message (
    id          bigserial primary key,
    user_id     bigint      not null references app_user (id) on delete cascade,
    lesson_id   bigint      not null references lesson (id) on delete cascade,
    question_id bigint references question (id) on delete set null,
    role        varchar(20) not null,
    content     text        not null,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

create index idx_tutor_user_lesson on tutor_message (user_id, lesson_id, created_at);
