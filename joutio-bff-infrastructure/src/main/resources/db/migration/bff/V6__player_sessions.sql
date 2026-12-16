-- Agrégat PlayerSessions par joueur : racine versionnée, sessions et canaux typés, propriété technique des sessions
-- par instance (session_owner) et bail de vivacité (pod_lease). L'ancien schéma (V4/V5) est remplacé : avant
-- l'ouverture publique, aucune compatibilité n'est due.
drop table if exists session_channel;
drop table if exists player_session;

create table player_sessions
(
    player_id  varchar(64) primary key,
    version    bigint      not null default 0,
    updated_at timestamptz not null
);

create table player_session
(
    session_id varchar(128) primary key,
    player_id  varchar(64) not null
        constraint player_session_player_fk references player_sessions (player_id) on delete cascade
);

create index player_session_player_idx on player_session (player_id);

create table session_channel
(
    session_id   varchar(128) not null references player_session (session_id) on delete cascade,
    channel_type varchar(32)  not null,
    resource_id  varchar(255) not null,
    primary key (session_id, channel_type, resource_id)
);

create index session_channel_channel_idx on session_channel (channel_type, resource_id);

create table session_owner
(
    session_id varchar(128) primary key references player_session (session_id) on delete cascade,
    player_id  varchar(64)  not null,
    pod        varchar(255) not null
);

create index session_owner_pod_idx on session_owner (pod);

create table pod_lease
(
    pod          varchar(255) primary key,
    last_seen_at timestamptz  not null
);
