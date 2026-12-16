-- Les sessions STOMP appartiennent au contexte session : presence_session devient player_session, mêmes colonnes.
-- Les sessions d'un joueur changent sous un verrou sur le joueur (pg_advisory_xact_lock) ; la règle de la première
-- et de la dernière session vit dans PlayerSessionsAggregate.
alter table presence_session rename to player_session;
alter index presence_session_scope_uk rename to player_session_scope_uk;
alter index presence_session_player_idx rename to player_session_player_idx;
alter index presence_session_instance_idx rename to player_session_instance_idx;
alter index presence_session_renewed_idx rename to player_session_renewed_idx;
alter sequence presence_session_id_seq rename to player_session_id_seq;
alter index presence_session_pkey rename to player_session_pkey;
