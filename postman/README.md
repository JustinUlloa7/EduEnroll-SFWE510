# EduEnroll Phase 1 Postman Collection

For the current secured stack, use the [Phase 2 demo instructions](../README.md#postman-demo).
The instructions below describe the original direct-port Phase 1 stack.

## Import

In Postman, choose **Import**, then select
[`EduEnroll-Phase1.postman_collection.json`](EduEnroll-Phase1.postman_collection.json). Import
[`EduEnroll-Local.postman_environment.json`](EduEnroll-Local.postman_environment.json) the same way
if you want the local URLs as a selectable environment. The collection variables already contain
`http://localhost:8081` and `http://localhost:8082`; the environment provides the same base URLs.
No account, workspace, or Postman-hosted feature is needed just to import and run the files.

## Start the services and run requests

From the repository root, copy `.env.example` to `.env`, fill in the local database credentials,
then start the whole Phase 1 stack:

```sh
cp .env.example .env
docker compose up --build
```

The Config Server is included in `docker-compose.yml` and serves the mounted native `config-repo/`.
Wait for Course Service and Enrollment Service to become healthy before sending requests.
The [Phase 1 release README](https://github.com/JustinUlloa7/EduEnroll-SFWE510/blob/95f5683/README.md#running-locally-with-the-config-server)
also documents the original host-process startup.

To run the automated end-to-end scenario, open the collection's **Business Rule Tests** folder and
choose **Run**. The folder creates unique courses and emails on each run, checks the service
responses, then deletes the test enrollments before deleting their courses. A green run means all
request and response assertions in that folder passed. The collection can also be run as a whole:
the manual resilience request is skipped unless explicitly enabled.

For individual CRUD demonstrations, run the requests in this order:

1. **Course Service**: Create Course, Get All Courses, Get Course By ID, Update Course.
2. **Enrollment Service**: Create Enrollment, Get All Enrollments, Get Enrollment By ID, Update
   Enrollment (cancels it), Delete Enrollment.
3. **CRUD Cleanup**: Delete Course.

The create requests save their returned IDs to collection variables. Do not delete the course before
deleting its enrollment; behavior for deleting a course that still has enrollments is undefined.
The business-rule tests have their own setup and do not depend on CRUD data or old database IDs.

## Manual Course Service outage demo

The **Manual / Resilience Demo** request is intentionally skipped by default. To demo the 503
mapping, set the collection variable `runManual503` to `true`, stop Course Service, send
**MANUAL: Course Service unavailable (503)**, and then restart the service:

```sh
docker compose stop course-service
# Send the MANUAL: Course Service unavailable (503) request; it expects HTTP 503.
docker compose start course-service
```

Set `runManual503` back to `false` after the demo. The request is kept outside the automated
business-rule flow so normal tests remain green.

## Create and share a Postman workspace

In Postman, go to **Workspaces → Create Workspace** (for example, name it **EduEnroll Phase 1**),
then import or add the collection to that workspace. Use **Share** or invite the instructor or TA
to the workspace. Depending on course requirements, share with the team or make the workspace
public. Follow the course's own submission instructions if they differ.

## Export for the Phase 1 submission

For the collection, open **Collections → `...`** next to **EduEnroll - Phase 1**, choose **Export**,
then select **Collection v2.1** and save the JSON. Export the environment separately from
**Environments → `...` → Export**. The exported collection and environment JSONs in this repository's
`postman/` folder are the corresponding files; re-export after editing in Postman so the repository
copies match your submission.

Postman keeps a collection/environment variable's initial value separate from its current value.
Exports include the initial values; values set while the collection runs (such as generated IDs) are
current values and may not be included in an export.

## Suggested presentation demo

1. Create an OPEN course with capacity 2.
2. Enroll students #1 and #2 (201 for both).
3. Try student #3 (409, course full).
4. Repeat student #1's enrollment (409, duplicate ACTIVE enrollment).
5. Create a CLOSED course and try to enroll (409, course not open).
6. Try an unknown course ID (404).
7. Stop Course Service and send the manual resilience request (503), then restart Course Service.
