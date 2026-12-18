create table app_setting (
    setting_key   varchar(100) primary key,
    setting_value text         not null,
    updated_at    timestamptz  not null default now()
);
