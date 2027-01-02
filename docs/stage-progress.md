# Stage progress

Where each stage of the [expansion plan](expansion-plan.md) stands. The plan says what each stage
contains; this page says how far it has got.

_Last updated: 2 January 2027. Work is paused, and will be picked up later._

| Stage | Status |
|---|---|
| **1. Lock it down** | Built and tested locally, not merged |
| **2. The org chart** | Not started |
| **3. Put it online** | Not started |
| **4. Who may do what** | Not started |
| **5. The planner** | Not started |

## Stage 1: lock it down

**Already on `main`**

- [x] Employee endpoints need a login
- [x] Signing key and database password come from the environment
- [x] Errors return clear messages with the right status
- [x] Each email can be registered only once

**Built, waiting to be merged** (branch `stage-1-lock-down` in this repo and in the client repo; not
pushed yet)

- [ ] A missing, expired or invalid token gets a `401` as JSON
- [ ] Add, edit and register requests are validated, and "add" ignores any `id` it is sent
- [ ] New accounts are stored as enabled
- [ ] Flyway manages the database tables
- [ ] Integration tests run against a real MySQL in Docker
- [ ] Client: log out only on `401`, and show a message on `403`
- [ ] Client: production builds no longer call `localhost`
- [ ] Both repos: a GitHub Actions build on every push

**When picking this up again**

1. Push both branches, open the pull requests and check that the builds pass.
2. Try the client and API together in a browser.
3. Merge both together. The new client expects the API's new `401` answers.
4. Prepare any existing local database, or the app will not start. Either start the app once with
   `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`, which keeps the data, or drop and recreate the
   database, which deletes it.

## Stages 2 to 5

- [ ] **2. The org chart:** a chart you can explore, search and rearrange
- [ ] **3. Put it online:** a live link anyone can try
- [ ] **4. Who may do what:** managers see their own team, and every change is recorded
- [ ] **5. The planner:** time travel, draft reorganisations and approvals

Each stage starts once the one before it is merged, tested and written up here.
