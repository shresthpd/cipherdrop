-- Uploader's email, used to notify them when their file is downloaded.
alter table files add column notify_email varchar(320) null;
