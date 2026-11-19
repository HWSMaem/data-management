# Spatial access tests

The fixture owns one disposable PostGIS container using the digest pinned in PostgisFixture. Set `TESTCONTAINERS_RYUK_DISABLED=true`, `TESTCONTAINERS_CHECKS_DISABLE=true` and `DOCKER_AUTH_CONFIG={}` with the image already available locally. SyntheticCircle installs artificial groups, dated feature revisions and independent metadata and join permissions.
