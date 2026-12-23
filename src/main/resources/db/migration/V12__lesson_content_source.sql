alter table lesson_content add column edited_by_admin boolean not null default false;
alter table lesson_content add column source_hash varchar(64);
update lesson_content set edited_by_admin = true where status = 'EDITED';
