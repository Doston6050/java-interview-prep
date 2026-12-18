create table course_module (
    id          bigserial primary key,
    code        varchar(100) not null unique,
    order_no    integer      not null,
    title       varchar(255) not null,
    source_file varchar(255) not null,
    created_at  timestamptz  not null default now(),
    updated_at  timestamptz  not null default now()
);

create table lesson (
    id         bigserial primary key,
    module_id  bigint       not null references course_module (id) on delete cascade,
    order_no   integer      not null,
    title      varchar(500) not null,
    created_at timestamptz  not null default now(),
    updated_at timestamptz  not null default now(),
    unique (module_id, order_no)
);

create table question (
    id         bigserial primary key,
    lesson_id  bigint      not null references lesson (id) on delete cascade,
    order_no   integer     not null,
    text       text        not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (lesson_id, order_no)
);

create index idx_lesson_module on lesson (module_id);
create index idx_question_lesson on question (lesson_id);
