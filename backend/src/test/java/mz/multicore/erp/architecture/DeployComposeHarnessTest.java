package mz.multicore.erp.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** docker-compose.yml must be valid YAML: a syntax error only showed up on the VPS. */
class DeployComposeHarnessTest {

    @Test
    @DisplayName("DC-01: docker-compose.yml é YAML válido e só o Caddy publica portas")
    @SuppressWarnings("unchecked")
    void composeParsesAndOnlyCaddyIsPublic() throws Exception {
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("../docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");

        assertThat(services).containsOnlyKeys("db", "backend", "web", "caddy");
        assertThat(services.get("db")).doesNotContainKey("ports");
        assertThat(services.get("web")).doesNotContainKey("ports");
        assertThat(services.get("backend")).doesNotContainKey("ports");
        assertThat(services.get("caddy")).containsKey("ports");
    }

    @Test
    @DisplayName("DC-02: versão mínima do desktop chega ao backend e o instalador é servido em /downloads")
    @SuppressWarnings("unchecked")
    void clientUpdatesAreWired() throws Exception {
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("../docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");

        assertThat((Map<String, Object>) services.get("backend").get("environment")).containsKey("APP_CLIENT_MIN_VERSION");
        assertThat((java.util.List<String>) services.get("caddy").get("volumes"))
                .contains("./data/downloads:/srv/downloads:ro");
        assertThat(Files.readString(Path.of("../deployment/Caddyfile"))).contains("handle /downloads/*", "file_server");
        assertThat(Files.readString(Path.of("../scripts/publicar-instalador.sh"))).contains("Multicore-instalador.exe");
    }

    @Test
    @DisplayName("DC-04: o portal do gestor e a loja online passam pelo Caddy e o deploy aplica o Caddyfile novo")
    void webPagesAreRoutedAndCaddyfileIsApplied() throws Exception {
        String caddy = Files.readString(Path.of("../deployment/Caddyfile"));
        assertThat(caddy).contains("@webPages path /portal /portal/* /loja /loja/*", "handle @webPages");
        // No loose prefix: /portalx and /lojax never reach the backend.
        assertThat(caddy).doesNotContain("/portal*", "/loja*");

        String deploy = Files.readString(Path.of("../scripts/vps-auto-deploy.sh"));
        assertThat(deploy).contains("cmp -s - deployment/Caddyfile", "caddy validate --config /etc/caddy/Caddyfile",
                "--force-recreate caddy");
        assertThat(deploy.indexOf("caddy validate")).isLessThan(deploy.indexOf("--force-recreate caddy"));

        String smoke = Files.readString(Path.of("../scripts/deploy-smoke.sh"));
        assertThat(smoke).contains("$BASE/portal/", "$BASE/loja/loja.js");
    }

    @Test
    @DisplayName("DC-05: página pública na raiz, aplicação web em /app/ (endereços antigos redireccionados), Actuator fechado e o smoke verifica tudo")
    @SuppressWarnings("unchecked")
    void webAppIsServedAtTheRoot() throws Exception {
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("../docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");
        assertThat((Map<String, Object>) services.get("web").get("build")).containsEntry("context", "./web");
        assertThat((List<String>) services.get("caddy").get("depends_on")).contains("backend", "web");

        String caddy = Files.readString(Path.of("../deployment/Caddyfile"));
        assertThat(caddy).contains("reverse_proxy web:80", "header_up -Origin",
                "@privateActuator path /actuator /actuator/*");
        // Private actuator must be matched before the web catch-all, otherwise /actuator/env would answer 200.
        assertThat(caddy.indexOf("handle @privateActuator")).isLessThan(caddy.indexOf("reverse_proxy web:80"));

        String dockerfile = Files.readString(Path.of("../web/Dockerfile"));
        assertThat(dockerfile).contains("npm ci", "npm run build", "COPY --from=build /build/dist")
                .doesNotContain("WORKDIR /app");
        // The root serves the public page, /app/ the application; old application addresses move to /app/.
        assertThat(Files.readString(Path.of("../web/deploy/nginx.conf")))
                .contains("try_files /index.html =404", "try_files $uri /app/index.html", "return 301 /app$request_uri")
                .doesNotContain("proxy_pass");

        String smoke = Files.readString(Path.of("../scripts/deploy-smoke.sh"));
        assertThat(smoke).contains("$BASE/app/", "$BASE/app/comercial", "$BASE/comercial", "$BASE/actuator/env",
                "id=\"root\"", "Peça uma demonstração");
    }

    @Test
    @DisplayName("DC-03: SMTP chega ao backend, o sync-vps-env escreve-o no .env e o Gmail não mexe no health")
    @SuppressWarnings("unchecked")
    void smtpIsWired() throws Exception {
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("../docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");

        assertThat((Map<String, Object>) services.get("backend").get("environment"))
                .containsKeys("SPRING_MAIL_HOST", "SPRING_MAIL_PORT", "SPRING_MAIL_USERNAME", "SPRING_MAIL_PASSWORD",
                        "APP_MONITORING_ADMIN_EMAIL");
        assertThat(Files.readString(Path.of("../.github/workflows/sync-vps-env.yml")))
                .contains("secrets.SMTP_HOST", "secrets.SMTP_PASSWORD", "secrets.ALERT_EMAIL", ".env.smtp");
        assertThat(Files.readString(Path.of("src/main/resources/application-prod.properties")))
                .contains("management.health.mail.enabled=false", "mail.smtp.starttls.enable=true");
    }

    @Test
    @DisplayName("DC-05: comandos dentro de scripts enviados por stdin ao VPS não lêem o resto do script")
    void remoteHeredocCommandsDoNotConsumeStdin() throws Exception {
        // "ssh ... bash -s <<'REMOTE'": a "docker compose exec -T" without </dev/null swallowed the rest of
        // the script, so the deploy ended green without waiting for the backend or running the smoke test.
        for (String workflow : List.of(".github/workflows/validate-production.yml", "scripts/vps-auto-deploy.sh")) {
            Files.readAllLines(Path.of("../" + workflow)).stream()
                    .filter(line -> line.contains("compose exec -T"))
                    .forEach(line -> assertThat(line).as(workflow).contains("</dev/null"));
        }
    }

    @Test
    @DisplayName("DC-06: todo o workflow que liga ao VPS espera pelo SSH e o build tem uma cache Maven por job")
    void ciSurvivesNetworkBlips() throws Exception {
        // Port 22 on the VPS drops for minutes at a time, and Maven Central answers 429: one blip used to fail
        // a deploy or the daily validation with nothing wrong in the code.
        for (String workflow : List.of("sync-vps-env.yml", "validate-production.yml", "offsite-backup.yml",
                "publish-installer.yml", "load-test.yml")) {
            assertThat(Files.readString(Path.of("../.github/workflows/" + workflow))).as(workflow)
                    .contains("ConnectTimeout 20", "ServerAliveInterval 15", "for attempt in $(seq 1 20)",
                            "SSH ao VPS indisponível", "firewall ou fail2ban");
        }
        String build = Files.readString(Path.of("../.github/workflows/build.yml"));
        assertThat(build).doesNotContain("key: maven-${{ runner.os }}-${{ hashFiles");
        assertThat(build.split("key: maven-\\$\\{\\{ runner.os }}-\\$\\{\\{ github.job }}", -1)).hasSize(4);
    }

    @Test
    @DisplayName("DC-07: o deploy é puxado pelo VPS; o GitHub só aprova o commit e espera pelo resultado")
    void deployIsPulledByTheVps() throws Exception {
        // 2026-12-20: the network between GitHub and the VPS dropped for 16 min with the VPS healthy and
        // idle, and the SSH deploy failed. The VPS now fetches approved commits itself.
        String build = Files.readString(Path.of("../.github/workflows/build.yml"));
        assertThat(build).doesNotContain("VPS_SSH_KEY", "ssh -i")
                .contains("contents: write", "git merge-base --is-ancestor", "refs/heads/production",
                        "/downloads/deploy-status.json", "./scripts/deploy-smoke.sh");

        String deploy = Files.readString(Path.of("../scripts/vps-auto-deploy.sh"));
        assertThat(deploy).contains("flock -n 9", "refs/heads/production", "MULTICORE_DEPLOY_COPY",
                "(set -e; deploy)", "data/downloads/deploy-status.json", "./scripts/deploy-smoke.sh");
        // A failed step must stop the deploy: "if (deploy)" would silently ignore set -e.
        assertThat(deploy).doesNotContain("if (deploy)");
        // A deploy that already swapped the containers and then fails goes back to the previous images,
        // except when it brought database migrations; the CI still has to see "failed" for the new commit.
        assertThat(deploy).contains("docker tag \"$image:latest\" \"$image:previous\"", "(set -e; rollback)",
                "git diff --name-only \"$current\" \"$target\" -- \"$MIGRATIONS\"", "docker compose up -d --no-build");
        assertThat(deploy.indexOf("(set -e; rollback)")).isLessThan(deploy.lastIndexOf("publish_status \"$target\" failed"));

        String installer = Files.readString(Path.of("../scripts/instalar-deploy-automatico.sh"));
        assertThat(installer).contains("multicore-deploy.timer", "OnUnitInactiveSec=2min", "scripts/vps-auto-deploy.sh");
    }

    @Test
    @DisplayName("DC-10: a aplicação web tem CSP sem scripts de fora e o site tem Referrer-Policy e Permissions-Policy")
    void webAppHasSecurityHeaders() throws Exception {
        String caddy = Files.readString(Path.of("../deployment/Caddyfile"));
        String webHandle = caddy.substring(caddy.indexOf("\thandle {"), caddy.indexOf("reverse_proxy web:80"));
        assertThat(webHandle).contains("header Content-Security-Policy", "script-src 'self';", "frame-ancestors 'none'",
                "object-src 'self' blob:", "base-uri 'self'");
        // No inline or remote scripts: that is what the CSP protects against.
        assertThat(webHandle).doesNotContain("'unsafe-eval'", "script-src 'self' 'unsafe-inline'", "http:", "https:");
        // Site-wide, but only when absent: the portal and the shop keep the stricter headers the backend writes.
        assertThat(caddy).contains("?Referrer-Policy \"strict-origin-when-cross-origin\"", "?Permissions-Policy \"camera=()");
    }

    @Test
    @DisplayName("DC-09: o www do domínio reencaminha para o domínio principal")
    void wwwRedirectsToTheMainDomain() throws Exception {
        String caddy = Files.readString(Path.of("../deployment/Caddyfile"));
        assertThat(caddy).contains("www.{$DOMAIN} {", "redir https://{$DOMAIN}{uri} permanent");
        // The redirect block must not proxy anything: one origin only.
        String www = caddy.substring(caddy.indexOf("www.{$DOMAIN} {"));
        assertThat(www.substring(0, www.indexOf('}', www.indexOf("permanent")) + 1)).doesNotContain("reverse_proxy");
    }

    @Test
    @DisplayName("DC-08: cada serviço tem tecto de memória, o heap do Java é relativo a ele e os builds não correm em paralelo")
    @SuppressWarnings("unchecked")
    void everyServiceHasAMemoryCeiling() throws Exception {
        // 2026-12-20: production stopped answering HTTP and SSH right after a deploy. Without a ceiling the
        // JVM took 75% of the whole VPS and a build or a spike starved the machine.
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("../docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");
        services.forEach((name, service) -> assertThat(service).as(name).containsKey("mem_limit"));

        String backend = Files.readString(Path.of("../deployment/Dockerfile"));
        assertThat(backend).contains("MaxRAMPercentage=70", "MAVEN_OPTS=\"-Xmx");
        assertThat(Files.readString(Path.of("../web/Dockerfile"))).contains("--max-old-space-size=");

        String deploy = Files.readString(Path.of("../scripts/vps-auto-deploy.sh"));
        assertThat(deploy).contains("COMPOSE_PARALLEL_LIMIT=1 docker compose build").doesNotContain("up -d --build");
    }
}
