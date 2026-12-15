# EduEnroll — Cloud-Native Course Enrollment Platform

EduEnroll is an SFWE 510 course enrollment platform. Phase 1 introduced Course CRUD,
Enrollment CRUD and its rules, separate PostgreSQL stores, Spring Cloud Config,
Actuator, and Docker Compose. Phase 2 adds account registration and authentication,
role checks, password reset, bearer propagation, service discovery, an API Gateway,
and an authenticated load test.

## Architecture

```mermaid
flowchart LR
    Client["Postman / Gatling"] --> Gateway["API Gateway :8080"]
    Gateway -->|lb://auth-service| Auth["Auth Service"]
    Gateway -->|lb://course-service| Course["Course Service × N"]
    Gateway -->|lb://enrollment-service| Enrollment["Enrollment Service"]
    Enrollment -->|Discovered REST + original JWT| Course
    Auth --> AuthDB[("Auth PostgreSQL")]
    Course --> CourseDB[("Course PostgreSQL")]
    Enrollment --> EnrollmentDB[("Enrollment PostgreSQL")]
    Eureka["Eureka :8761"] -. Service registry .-> Gateway
    Eureka -. Service registry .-> Enrollment
    Config["Config Server :8888"] -. Native profile configuration .-> Gateway
```

`api-gateway/` routes normal API traffic. `discovery-server/` runs Eureka.
`auth-service/` owns accounts, password resets, and JWT signing. The three original
Spring modules remain in `course-service/`, `enrollment-service/`, and
`config-server/`. `config-repo/` contains their externally served configuration.
`gatling-tests/` contains the Java load simulation. The Spring services use Java 25,
Spring Boot 4.1.1, and Spring Cloud 2025.1.3. All databases use PostgreSQL 18.

## Start the Docker stack

Use Docker Compose from the repository root. The images supply Maven and Java.
The setup script uses OpenSSL and a POSIX shell (macOS, Linux, Git Bash, or WSL).

1. Start Docker and copy the example environment on the first run.

   ```bash
   cp .env.example .env
   ./scripts/generate-jwt-keys.sh
   ```

2. Edit `.env`. Set the three database passwords and set both `AUTH_ADMIN_EMAIL`
   and `AUTH_ADMIN_PASSWORD` for the demo administrator. Use a unique password of
   at least 12 characters and at most 72 UTF-8 bytes. Keep `SPRING_PROFILES_ACTIVE=dev`
   for the password reset demo. Bootstrap creates the account on first use. Changing
   this environment password later does not overwrite the existing account.
3. Start all nine containers and wait for health checks.

   ```bash
   docker compose up --build -d --wait --wait-timeout 240
   docker compose ps
   ```

4. Verify the endpoints and service registrations.

   ```bash
   curl -fsS http://localhost:8080/actuator/health
   curl -fsS http://localhost:8761/actuator/health
   curl -fsS http://localhost:8888/actuator/health
   curl -fsS -H 'Accept: application/json' http://localhost:8761/eureka/apps
   ```

   The Eureka dashboard at `http://localhost:8761` should list `API-GATEWAY`,
   `AUTH-SERVICE`, `COURSE-SERVICE`, and `ENROLLMENT-SERVICE`. Registration may take
   a few seconds after container health succeeds.

Gateway, Eureka, and Config Server publish host ports 8080, 8761, and 8888
on loopback. The app and database containers communicate on the Compose network.
If a host port is occupied, free the port or use a local Compose override and use
its host port in the corresponding URL. For startup failures, inspect
`docker compose ps -a` and `docker compose logs --tail=100 <service>`.

Use `docker compose down` to stop the stack and preserve the database volumes.
PostgreSQL applies initialization SQL and initial database credentials only on a
fresh volume. Keep the same credentials when reusing volumes. `down -v` deletes
the volumes and their data.

## Gateway API and security

| Public route | Destination | Access |
|---|---|---|
| `POST /api/auth/register` | Auth Service | Public. Creates a USER account. |
| `POST /api/auth/login` | Auth Service | Public. Exchanges credentials for a bearer JWT. |
| `POST /api/auth/forgot-password` | Auth Service | Public. Begins a reset. |
| `POST /api/auth/reset-password` | Auth Service | Public. Requires a valid one-time reset token. |
| `GET /api/courses`, `GET /api/courses/{id}` | Course Service | USER or ADMIN |
| `POST /api/courses`, `PUT /api/courses/{id}`, `DELETE /api/courses/{id}` | Course Service | ADMIN |
| `GET /api/enrollments`, `GET /api/enrollments/{id}`, `POST /api/enrollments` | Enrollment Service | USER for their own email, ADMIN for any student |
| `PUT /api/enrollments/{id}`, `DELETE /api/enrollments/{id}` | Enrollment Service | ADMIN |

Register and log in with `{"email":"student@example.com","password":"a-unique-demo-password"}`.
Registration validates the email and password, rejects duplicates regardless of email
case, and stores a BCrypt hash. Login returns `accessToken`, `tokenType` and `expiresIn`.
Set `Authorization: Bearer <accessToken>` on protected requests. Missing or invalid
tokens return `401`; valid tokens with insufficient permissions return `403`.

Auth Service signs tokens with an RSA private key mounted only in that container.
Gateway and both backends validate the signature, issuer, audience, and expiry using
Auth Service's public JWK endpoint on the Docker network. The Gateway leaves the
Authorization header intact. Enrollment Service then forwards the same JWT with
its load-balanced `GET http://course-service/courses/{id}` lookup. Course Service
validates the token before serving that request. The existing enrollment rules
for open courses, capacity, duplicates, cancellation, and re-enrollment still apply.

For a password reset, send `{"email":"student@example.com"}` to forgot-password.
In **dev**, the response includes a demo `resetToken` for an existing USER. Send
`{"resetToken":"…","newPassword":"a-different-demo-password"}` to reset-password.
Tokens are random, stored by hash, expire after 15 minutes, and are consumed on
use. A successful reset returns `204`. The old password then returns `401` at login
and the new password returns a JWT. ADMIN reset tokens are never revealed. Existing
JWTs retain their one-hour validity after a password reset.

## Dev and prod profiles

Set `SPRING_PROFILES_ACTIVE=prod` in `.env`, then run `docker compose up -d --wait`.
If your shell exports the same variable, use the matching value there too. Config
Server serves the local `config-repo/` files without joining Eureka. Switch back to
`dev` and run the same command to return to the demo.

| Profile | Course DB | Enrollment DB | Auth DB | DEV reset response |
|---|---|---|---|---|
| dev | `course_dev` | `enrollment_dev` | `auth_dev` | Token for existing USER |
| prod | `course_prod` | `enrollment_prod` | `auth_db` | Generic response |

The default JWT issuer is profile-specific. The demo supplies no mail delivery
provider, so completing a self-service password reset via token delivery is a
dev-only demo. The stack uses Hibernate schema update for classroom setup.

## Postman demo

1. Import the [Phase 2 collection](postman/EduEnroll-Phase2.postman_collection.json).
2. Create a local Postman environment with `gatewayBaseUrl=http://localhost:8080`
   and set `adminEmail` and `adminPassword` to the local bootstrap credentials.
3. Run the collection top to bottom in **dev**. It generates a fresh USER email,
   captures bearer and reset tokens, checks security and enrollment rules, and
   removes its course and enrollment records. The registered demo account remains.
4. For a live walkthrough, show registration and login, then the `401` without
   a token, the USER `403` for course creation, successful ADMIN course creation,
   USER enrollment through the secured Course lookup, and the password reset.

The original [Phase 1 collection](postman/EduEnroll-Phase1.postman_collection.json)
and [Phase 1 run guide](postman/README.md) document the earlier direct-port demo.
Use the Phase 2 collection with the current secured Gateway.

## Scaling, resilience, and Gatling

Install JDK 25 for the host load runner. Register a regular demo USER through
Postman or `POST /api/auth/register` and make that account's credentials available
as `GATLING_EMAIL` and `GATLING_PASSWORD` in your shell. Login happens once per
virtual user. The simulation then repeatedly lists courses through the Gateway.

**Baseline with one Course instance**

```bash
docker compose up -d --wait --scale course-service=1
./gatling-tests/mvnw -f gatling-tests/pom.xml gatling:test \
  -Dgatling.simulationClass=com.eduenroll.load.AuthenticatedCoursesSimulation -Dgatling.runDescription=baseline
```

**Scaled with three Course instances**

```bash
docker compose up -d --wait --scale course-service=3
./gatling-tests/mvnw -f gatling-tests/pom.xml gatling:test \
  -Dgatling.simulationClass=com.eduenroll.load.AuthenticatedCoursesSimulation -Dgatling.runDescription=scaled
```

Confirm three `UP` Course instances in Eureka, then allow the Gateway's registry
cache to refresh before starting the run. Repeated authenticated GET requests
should show different `X-Course-Instance` headers.

**Stop one instance under load**

With three Course instances registered, start a longer run in terminal 1:

```bash
./gatling-tests/mvnw -f gatling-tests/pom.xml gatling:test \
  -Dgatling.simulationClass=com.eduenroll.load.AuthenticatedCoursesSimulation \
  -Dgatling.runDescription=resilience -Deduenroll.holdSeconds=45 -Deduenroll.maxFailurePercent=5
```

Once Gatling shows active requests, stop just one replica in terminal 2:

```bash
instance=$(docker compose ps -q course-service | head -n 1)
docker stop "$instance"
curl -fsS -H 'Accept: application/json' http://localhost:8761/eureka/apps/COURSE-SERVICE
```

Repeat the Eureka query until the stopped instance disappears. Traffic should
continue through the other replicas. A small error window is allowed while clients
refresh their registry. Restore the third replica with
`docker compose up -d --wait --scale course-service=3`.

Open the generated `gatling-tests/target/gatling/*/index.html` reports. The default
load ramps 30 users over 10 seconds. It checks that every login succeeds and that
protected reads succeed within the configured failure budget and a 1.5-second
95th-percentile response-time threshold. Treat these reports as local demo results.

## Maven verification

Run each module's Maven wrapper from the repository root using JDK 25:

```bash
for module in config-server discovery-server api-gateway auth-service course-service enrollment-service gatling-tests; do
  (cd "$module" && ./mvnw clean verify) || exit 1
done
```

`verify` compiles the Gatling simulation. The separate `gatling:test` commands run
it against the live stack. The Spring test suites run without Docker.
