-- Une ligne par connexion STOMP (contexte session : agrégat Session) et une par canal de présence qu'elle a ouvert.
-- Le joueur est en ligne tant qu'il a une session ; le premier et le dernier abonnement d'un joueur à un canal se
-- comptent sur session_channel. Chaque pod renouvelle ses sessions ; celles d'un pod mort expirent.
drop table player_session;

create table player_session
(
    session_id varchar(128) primary key,
    player_id  varchar(64)  not null,
    pod        varchar(255) not null,
    renewed_at timestamptz  not null
);

create index player_session_player_idx on player_session (player_id);
create index player_session_pod_idx on player_session (pod);
create index player_session_renewed_idx on player_session (renewed_at);

create table session_channel
(
    session_id      varchar(128) not null references player_session (session_id) on delete cascade,
    subscription_id varchar(128) not null,
    channel         varchar(255) not null,
    primary key (session_id, subscription_id)
);

create index session_channel_channel_idx on session_channel (channel);
