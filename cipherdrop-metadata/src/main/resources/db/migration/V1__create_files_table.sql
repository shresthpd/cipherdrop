-- Authoritative record of every stored (encrypted) file. (MySQL)
create table files (
    id           char(36)     not null,
    storage_path varchar(512) not null,
    envelope_key varchar(128) null,          -- NULL once crypto-shredded
    state        varchar(32)  not null,
    size_bucket  bigint       null,
    created_at   datetime(6)  not null,
    expires_at   datetime(6)  not null,
    version      bigint       not null default 0,
    primary key (id)
);

-- Supports the TTL sweep and expiry-aware claim.
create index idx_files_state_expires on files (state, expires_at);
