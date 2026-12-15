# Config Server

Spring Cloud Config Server for EduEnroll Phase 1, package `com.eduenroll.config`, port `8888`.

- Backed by the **native filesystem** (`config-repo/` at the repository root, one level up from
  this module) — see `src/main/resources/application.yml`.
- Exposes configuration at `GET /{application}/{profile}` (for example `/course-service/dev`).
- Actuator `health` and `info` are exposed.
- Structured so that switching to a **Git backend** later only requires changing this service's
  own properties (a commented example is in `application.yml`) — client services
  (`course-service`, `enrollment-service`) are unaffected because they only ever talk to this
  service's HTTP API.

See the repository root `README.md` — sections **Configuration** and
**Running locally with the Config Server** — for full details and exact run commands.

## Build and test

```bash
./mvnw clean verify
```

## Run locally

```bash
./mvnw spring-boot:run
```

Defaults to `spring.cloud.config.server.native.search-locations=file:../config-repo`, i.e. it
expects to be run from within `config-server/` with a sibling `config-repo/` directory (this
repository's layout). Override with the `CONFIG_REPO_PATH` environment variable, e.g.
`CONFIG_REPO_PATH=file:/config-repo` inside a container.
