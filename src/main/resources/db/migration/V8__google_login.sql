alter table app_user alter column password_hash drop not null;
alter table app_user add column google_sub varchar(255);
alter table app_user add constraint uk_app_user_google_sub unique (google_sub);
