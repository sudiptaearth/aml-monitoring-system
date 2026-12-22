# MySQL with the schema/account script baked in, so Compose needs no bind mount from the computer's disk
# (Docker Desktop file sharing was one suspect for MySQL hanging at "Starting").
FROM mysql:8.4
COPY init/ /docker-entrypoint-initdb.d/
