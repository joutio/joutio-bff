-- Version optimiste des agrégats enregistrés du BFF : la notification de contenu et l'image déposée sont rechargées,
-- décidées puis enregistrées en contrôlant la version lue.
alter table content_notice add column version bigint not null default 0;
alter table media_asset add column version bigint not null default 0;
