create table review_item (
    id            bigserial primary key,
    user_id       bigint           not null references app_user (id) on delete cascade,
    question_id   bigint           not null references question (id) on delete cascade,
    repetitions   integer          not null default 0,
    interval_days integer          not null default 0,
    ease          double precision not null default 2.5,
    due_at        timestamptz      not null,
    last_score    integer          not null,
    best_score    integer          not null,
    attempts      integer          not null default 0,
    created_at    timestamptz      not null default now(),
    updated_at    timestamptz      not null default now(),
    unique (user_id, question_id)
);

create index idx_review_user_due on review_item (user_id, due_at);

create table mock_interview (
    id             bigserial primary key,
    user_id        bigint      not null references app_user (id) on delete cascade,
    module_id      bigint references course_module (id) on delete set null,
    status         varchar(20) not null,
    question_count integer     not null,
    total_score    integer,
    finished_at    timestamptz,
    created_at     timestamptz not null default now(),
    updated_at     timestamptz not null default now()
);

create index idx_mock_user on mock_interview (user_id, created_at);

create table mock_interview_question (
    id           bigserial primary key,
    interview_id bigint  not null references mock_interview (id) on delete cascade,
    question_id  bigint  not null references question (id) on delete cascade,
    order_no     integer not null,
    attempt_id   bigint references answer_attempt (id) on delete set null,
    score        integer,
    unique (interview_id, order_no)
);
