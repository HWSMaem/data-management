-- Artificial geography in EPSG:4326. Only installed in an isolated migrated database.
INSERT INTO organizationalunits (organizationalunitid, name, contact, keycloakid, ismandant, mandant, parent) VALUES
('kreis', 'kreis', 'synthetic', '00000000-0000-0000-0000-000000000001', true, null, null),
('kommune_a', 'kommune_a', 'synthetic', '00000000-0000-0000-0000-000000000002', false, 'kreis', null),
('kommune_b', 'kommune_b', 'synthetic', '00000000-0000-0000-0000-000000000003', false, 'kreis', null),
('untergruppe', 'untergruppe', 'synthetic', '00000000-0000-0000-0000-000000000004', false, 'kreis', 'kreis'),
('weitere', 'weitere', 'synthetic', '00000000-0000-0000-0000-000000000005', false, 'kreis', null);

INSERT INTO metadataspatialunits (datasetid, datasetname, dbtablename, isoutlinelayer, ispublic, sridepsg,
 owner_organizationalunitid, mandant_organizationalunitid) VALUES
('b3-circle', 'Synthetic circle', 'b3_circle_features', false, false, 4326, 'kreis', 'kreis');

CREATE TABLE b3_circle_features (
 fid bigserial PRIMARY KEY, "ID" varchar(255) NOT NULL, "NAME" varchar(255) NOT NULL,
 "validStartDate" date NOT NULL, "validEndDate" date, "arisenFrom" varchar(255),
 geometry geometry(Polygon,4326) NOT NULL, UNIQUE ("ID", "validStartDate")
);
INSERT INTO b3_circle_features ("ID", "NAME", "validStartDate", "validEndDate", geometry) VALUES
('SR1', 'SR1', '2020-01-01', null, ST_MakeEnvelope(7.0,51.0,7.1,51.1,4326)),
('SR2', 'SR2', '2020-01-01', null, ST_MakeEnvelope(7.1,51.0,7.2,51.1,4326)),
('SR3', 'SR3', '2020-01-01', null, ST_MakeEnvelope(7.0,51.1,7.1,51.2,4326)),
('SR4', 'SR4 old', '2020-01-01', '2022-12-31', ST_MakeEnvelope(7.1,51.1,7.2,51.2,4326)),
('SR4', 'SR4 current', '2023-01-01', null, ST_MakeEnvelope(7.12,51.1,7.22,51.2,4326));

INSERT INTO metadataindicators (datasetid, datasetname, displayorder, isheadlineindicator, classificationtype,
 ispublic, owner_organizationalunitid) VALUES
('b3-population', 'Synthetic population', 0, false, 0, false, 'kreis'),
('b3-different-rights', 'Different metadata and join readers', 1, false, 0, false, 'kreis'),
('b3-public-metadata', 'Public metadata and private join', 2, false, 0, true, 'kreis');
INSERT INTO indicator_timestamps VALUES ('b3-population','2021-01-01'), ('b3-population','2024-01-01'),
('b3-different-rights','2021-01-01'), ('b3-different-rights','2024-01-01'),
('b3-public-metadata','2021-01-01'), ('b3-public-metadata','2024-01-01');

CREATE TABLE "b3_population_VALUES" (fid bigserial PRIMARY KEY, "ID" varchar(255) NOT NULL,
 "DATE_2021-01-01" real, "DATE_2024-01-01" real);
INSERT INTO "b3_population_VALUES" ("ID", "DATE_2021-01-01", "DATE_2024-01-01") VALUES
('SR1',10,11), ('SR2',20,22), ('SR3',30,33), ('SR4',40,44);
CREATE TABLE "b3_rights_VALUES" (LIKE "b3_population_VALUES" INCLUDING ALL);
INSERT INTO "b3_rights_VALUES" SELECT * FROM "b3_population_VALUES";
CREATE TABLE "b3_public_VALUES" (LIKE "b3_population_VALUES" INCLUDING ALL);
INSERT INTO "b3_public_VALUES" SELECT * FROM "b3_population_VALUES";
CREATE VIEW "b3_population_VIEW" AS SELECT i.*, s."NAME", s."validStartDate", s."validEndDate", s.geometry
 FROM "b3_population_VALUES" i JOIN b3_circle_features s USING ("ID");
CREATE VIEW "b3_rights_VIEW" AS SELECT i.*, s."NAME", s."validStartDate", s."validEndDate", s.geometry
 FROM "b3_rights_VALUES" i JOIN b3_circle_features s USING ("ID");
CREATE VIEW "b3_public_VIEW" AS SELECT i.*, s."NAME", s."validStartDate", s."validEndDate", s.geometry
 FROM "b3_public_VALUES" i JOIN b3_circle_features s USING ("ID");
INSERT INTO indicatorspatialunits (entryid, indicatormetadataid, indicatorname, indicatorvaluetablename,
 spatialunitid, spatialunitname, owner_organizationalunitid, ispublic) VALUES
('b3-join-population','b3-population','Synthetic population','b3_population_VIEW','b3-circle','Synthetic circle','kreis',false),
('b3-join-rights','b3-different-rights','Different metadata and join readers','b3_rights_VIEW','b3-circle','Synthetic circle','kreis',false),
('b3-join-public','b3-public-metadata','Public metadata and private join','b3_public_VIEW','b3-circle','Synthetic circle','kreis',false);
INSERT INTO regionalreferencevaluetype (mappingid, referencedate, regionalsum, regionalaverage, spatiallyunassignable)
 VALUES ('b3-sum-2021','2021-01-01',100,25,0), ('b3-sum-2024','2024-01-01',110,27.5,0);
INSERT INTO metadataindicators_regionalreferencevalues VALUES ('b3-population','b3-sum-2021'), ('b3-population','b3-sum-2024');

INSERT INTO metadatageoresources (datasetid, datasetname, dbtablename, ispublic, isaoi, isloi, ispoi,
 sridepsg, owner_organizationalunitid) VALUES
('b3-geo-a','Linked A','b3_geo_a',false,false,false,true,4326,'kreis'),
('b3-geo-unlinked','Unlinked','b3_geo_unlinked',false,false,false,true,4326,'kreis'),
('b3-geo-b','Linked B','b3_geo_b',false,false,false,true,4326,'kreis');
CREATE TABLE b3_geo_a (fid bigserial PRIMARY KEY, "ID" varchar(255) NOT NULL,
 "validStartDate" date NOT NULL, "validEndDate" date, geometry geometry(Point,4326) NOT NULL);
INSERT INTO b3_geo_a ("ID", "validStartDate", geometry) VALUES
('inside-sr1','2020-01-01',ST_SetSRID(ST_Point(7.05,51.05),4326)),
('inside-sr3','2020-01-01',ST_SetSRID(ST_Point(7.05,51.15),4326)),
('border-sr1-sr2','2020-01-01',ST_SetSRID(ST_Point(7.1,51.05),4326)),
('sr4-old-only','2020-01-01',ST_SetSRID(ST_Point(7.11,51.15),4326));
CREATE TABLE b3_geo_unlinked (LIKE b3_geo_a INCLUDING ALL);
INSERT INTO b3_geo_unlinked SELECT * FROM b3_geo_a;
CREATE TABLE b3_geo_b (LIKE b3_geo_a INCLUDING ALL);
INSERT INTO b3_geo_b SELECT * FROM b3_geo_a;

-- PermissionLevelType.VIEWER ordinal 2, resource type as in the existing provider.
INSERT INTO permissions (permissionid, organizationalunit, permissionlevel, permissiontype) VALUES
('b3-read-a','kommune_a',2,'resources'), ('b3-read-b','kommune_b',2,'resources'),
('b3-read-more','weitere',2,'resources'), ('b3-spatial-a','kommune_a',2,'resources'),
('b3-spatial-b','kommune_b',2,'resources'), ('b3-geo-read-a','kommune_a',2,'resources'),
('b3-geo-read-b','kommune_b',2,'resources');
INSERT INTO metadataindicators_permissions VALUES
('b3-population','b3-read-a'), ('b3-population','b3-read-b'), ('b3-population','b3-read-more'),
('b3-different-rights','b3-read-a');
INSERT INTO indicatorspatialunits_permissions VALUES
('b3-join-population','b3-read-a'), ('b3-join-population','b3-read-b'), ('b3-join-population','b3-read-more'),
('b3-join-rights','b3-read-b'), ('b3-join-public','b3-read-a');
INSERT INTO metadataspatialunits_permissions VALUES ('b3-circle','b3-spatial-a'), ('b3-circle','b3-spatial-b');
INSERT INTO metadatageoresources_permissions SELECT datasetid, permissionid FROM metadatageoresources
 CROSS JOIN permissions WHERE permissionid IN ('b3-geo-read-a','b3-geo-read-b');
INSERT INTO gt_pk_metadata (table_schema, table_name, pk_column, pk_column_idx, pk_policy)
 SELECT 'public', n, 'fid', 1, 'autogenerated' FROM unnest(ARRAY[
 'b3_circle_features','b3_population_VIEW','b3_rights_VIEW','b3_public_VIEW','b3_geo_a','b3_geo_unlinked','b3_geo_b']) AS n;

-- Product metadata mappers require the last-update date, as on real imported data.
-- Fixed synthetic time keeps the baseline independent of the execution date.
UPDATE metadataindicators SET lastupdate='2026-01-01 00:00:00+00'
 WHERE datasetid IN ('b3-population','b3-different-rights','b3-public-metadata');
UPDATE metadataspatialunits SET lastupdate='2026-01-01 00:00:00+00'
 WHERE datasetid='b3-circle';
UPDATE metadatageoresources SET lastupdate='2026-01-01 00:00:00+00'
 WHERE datasetid IN ('b3-geo-a','b3-geo-unlinked','b3-geo-b');
UPDATE metadatageoresources SET loiwidth=1
 WHERE datasetid IN ('b3-geo-a','b3-geo-unlinked','b3-geo-b');
