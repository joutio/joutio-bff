-- Schéma de joutio-bff : migrations compressées à la remise à zéro de la prod (2026-12-23).
-- Tables Axon (V0) fournies par le SDK. Une évolution ajoute une migration V2, V3…

CREATE TABLE content_notice (
    id uuid NOT NULL,
    status character varying(16) NOT NULL,
    notifier_name character varying(160) NOT NULL,
    notifier_email character varying(254) NOT NULL,
    notifier_quality character varying(16) NOT NULL,
    content_url character varying(1024) NOT NULL,
    category character varying(32) NOT NULL,
    description character varying(4000) NOT NULL,
    rights_evidence character varying(2000),
    good_faith boolean NOT NULL,
    reporter_user_id character varying(64),
    received_at timestamp without time zone NOT NULL,
    decided_at timestamp without time zone,
    decided_by character varying(64),
    decision character varying(32),
    decision_reason character varying(1000),
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE media_asset (
    id uuid NOT NULL,
    object_key character varying(512) NOT NULL,
    url character varying(1024) NOT NULL,
    content_type character varying(64) NOT NULL,
    size_bytes bigint NOT NULL,
    width integer NOT NULL,
    height integer NOT NULL,
    sha256 character varying(64) NOT NULL,
    uploaded_by character varying(64) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    rights_declared_at timestamp without time zone,
    terms_version character varying(32),
    source_note character varying(255),
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE player_session (
    session_id character varying(128) NOT NULL,
    player_id character varying(64) NOT NULL,
    host character varying(255) NOT NULL,
    disconnected_at timestamp with time zone
);

CREATE TABLE player_sessions (
    player_id character varying(64) NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    updated_at timestamp with time zone NOT NULL
);

CREATE TABLE pod_lease (
    pod character varying(255) NOT NULL,
    last_seen_at timestamp with time zone NOT NULL
);

CREATE TABLE session_subscription (
    session_id character varying(128) NOT NULL,
    subscription_id character varying(128) NOT NULL,
    channel character varying(255) NOT NULL
);

ALTER TABLE content_notice
    ADD CONSTRAINT content_notice_pkey PRIMARY KEY (id);

ALTER TABLE media_asset
    ADD CONSTRAINT media_asset_pkey PRIMARY KEY (id);

ALTER TABLE player_session
    ADD CONSTRAINT player_session_pkey PRIMARY KEY (session_id);

ALTER TABLE player_sessions
    ADD CONSTRAINT player_sessions_pkey PRIMARY KEY (player_id);

ALTER TABLE pod_lease
    ADD CONSTRAINT pod_lease_pkey PRIMARY KEY (pod);

ALTER TABLE session_subscription
    ADD CONSTRAINT session_subscription_pkey PRIMARY KEY (session_id, subscription_id);

CREATE INDEX idx_content_notice_status ON content_notice USING btree (status, received_at DESC);

CREATE INDEX idx_media_asset_object_key ON media_asset USING btree (object_key);

CREATE INDEX idx_media_asset_sha256 ON media_asset USING btree (sha256);

CREATE INDEX idx_media_asset_uploaded_by ON media_asset USING btree (uploaded_by);

CREATE INDEX player_session_host_idx ON player_session USING btree (host);

CREATE INDEX player_session_player_idx ON player_session USING btree (player_id);

ALTER TABLE player_session
    ADD CONSTRAINT player_session_player_fk FOREIGN KEY (player_id) REFERENCES player_sessions(player_id) ON DELETE CASCADE;

ALTER TABLE session_subscription
    ADD CONSTRAINT session_subscription_session_id_fkey FOREIGN KEY (session_id) REFERENCES player_session(session_id) ON DELETE CASCADE;
