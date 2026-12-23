create table lesson_audio (
    id           bigserial primary key,
    lesson_id    bigint       not null references lesson (id) on delete cascade,
    voice        varchar(30)  not null,
    content_hash varchar(64)  not null,
    file_name    varchar(255) not null,
    size_bytes   bigint       not null,
    provider     varchar(50)  not null,
    created_at   timestamptz  not null default now(),
    updated_at   timestamptz  not null default now(),
    unique (lesson_id, voice)
);
