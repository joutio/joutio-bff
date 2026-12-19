-- Sessions portées par une instance (host) et déconnectées en grâce (disconnected_at), abonnements STOMP par
-- identifiant (session_subscription) ; la propriété technique (session_owner) devient la colonne host. Les sessions
-- en cours sont abandonnées : avant l'ouverture publique, aucune compatibilité n'est due, et les connexions STOMP ne
-- survivent pas au redémarrage des instances.
drop table session_owner;
drop table session_channel;
delete from player_session;

alter table player_session
    add column host            varchar(255) not null,
    add column disconnected_at timestamptz;

create index player_session_host_idx on player_session (host);

create table session_subscription
(
    session_id      varchar(128) not null references player_session (session_id) on delete cascade,
    subscription_id varchar(128) not null,
    channel         varchar(255) not null,
    primary key (session_id, subscription_id)
);
