-- Sessions STOMP de présence : une ligne par session et par portée (connexion seule, ou salon).
-- La première ligne d'un joueur (ou d'un joueur dans un salon) le met en ligne (ou le fait entrer),
-- la dernière supprimée le met hors ligne (ou le fait sortir). Chaque pod renouvelle ses lignes ;
-- celles d'un pod mort expirent et sont balayées par les autres.
create table presence_session
(
    id          bigserial primary key,
    session_id  varchar(128) not null,
    player_id   varchar(64)  not null,
    room_id     varchar(64),
    instance_id varchar(255) not null,
    renewed_at  timestamptz  not null
);

create unique index presence_session_scope_uk on presence_session (session_id, (coalesce(room_id, '')));
create index presence_session_player_idx on presence_session (player_id, room_id);
create index presence_session_instance_idx on presence_session (instance_id);
create index presence_session_renewed_idx on presence_session (renewed_at);
