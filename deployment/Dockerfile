# syntax=docker/dockerfile:1
#
# Imagem do BACKEND Multicore (mz.multicore.erp.MulticoreApplication, headless).
# Multi-stage: compila com Maven, corre num JRE 21 magro.
#
# O runtime inclui o postgresql-client porque o backup físico (ScheduledBackupService)
# corre pg_dump/pg_restore DENTRO do processo. A versão do cliente tem de ser >= à do
# servidor — ajustar PG_MAJOR para coincidir com o teu PostgreSQL (ex.: 18).

# ---- Build ----
FROM maven:3.9-eclipse-temurin-21 AS build
# O build corre no VPS ao lado do backend em produção: heap do Maven limitado.
ENV MAVEN_OPTS="-Xmx768m"
WORKDIR /app
COPY pom.xml .
COPY contracts/pom.xml contracts/pom.xml
COPY backend/pom.xml backend/pom.xml
COPY desktop/pom.xml desktop/pom.xml
RUN mvn -q -B -e -pl backend -am dependency:go-offline
COPY contracts/src contracts/src
COPY backend/src backend/src
RUN mvn -q -B -e -pl backend -am -DskipTests clean package

# ---- Runtime ----
FROM eclipse-temurin:21-jre-jammy AS runtime
ARG PG_MAJOR=16
ARG GIT_COMMIT=unknown
LABEL org.opencontainers.image.revision=$GIT_COMMIT

# postgresql-client-${PG_MAJOR} a partir do repositório oficial PGDG (para pg_dump/pg_restore).
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl ca-certificates gnupg \
 && install -d /usr/share/postgresql-common/pgdg \
 && curl -fsSL https://www.postgresql.org/media/keys/ACCC4CF8.asc \
      -o /usr/share/postgresql-common/pgdg/apt.postgresql.org.asc \
 && echo "deb [signed-by=/usr/share/postgresql-common/pgdg/apt.postgresql.org.asc] http://apt.postgresql.org/pub/repos/apt jammy-pgdg main" \
      > /etc/apt/sources.list.d/pgdg.list \
 && apt-get update \
 && apt-get install -y --no-install-recommends "postgresql-client-${PG_MAJOR}" \
 && apt-get purge -y gnupg && apt-get autoremove -y \
 && rm -rf /var/lib/apt/lists/*

# Utilizador não-root.
RUN useradd -r -u 1001 -m -d /app appuser
WORKDIR /app
COPY --from=build /app/backend/target/multicore-backend-*.jar app.jar
RUN mkdir -p /app/backups && chown -R appuser:appuser /app
USER appuser

EXPOSE 8080
# Heap = 70% do tecto do contentor (mem_limit do docker-compose.yml); o resto fica para metaspace,
# threads e o pg_dump do backup. Sem tecto no compose isto seria 70% da RAM do VPS inteiro.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -Djava.security.egd=file:/dev/./urandom"

# Health check via Actuator (só o endpoint /actuator/health está exposto).
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar app.jar"]
