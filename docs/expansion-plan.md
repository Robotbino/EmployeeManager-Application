# Employee Manager: expansion plan

_Written 30 December 2026, after reading the code in this repo and in the
[Angular client](https://github.com/Robotbino/EmployeeManager-Application-Frontend)._

## The idea in one paragraph

Today the app is a table of people. The plan is to turn it into an **organisation planner**: a live
org chart that shows the company **as it was, as it is, and as it could be**. You can look at any
date in the past, draft a reorganisation without touching the real data, see what it would change,
and send it for approval. The org chart is the heart of the app, and every new feature hangs off it.

This is a good direction because it needs real back-end work: a tree in SQL, rules that must hold
when two people edit at once, permissions that depend on who reports to whom, and data that
remembers its own history. A longer list of CRUD screens would show none of that.

| Stage | What you can show at the end | Rough size* |
|---|---|---|
| **1. Lock it down** | A secure API with clear errors, tests and a green build | 5 to 7 evenings |
| **2. The org chart** | A chart you can explore, search and rearrange | 8 to 10 evenings |
| **3. Put it online** | A live link anyone can try | 4 to 6 evenings |
| **4. Who may do what** | Managers see their own team, and every change is recorded | 6 to 8 evenings |
| **5. The planner** | Time travel, draft reorganisations and approvals | 10 to 14 evenings |

*Guesses, at about two focused hours an evening. Every stage ends with a working app, so it is fine
to stop after any of them. **Stages 1 to 3 already make a strong portfolio project. Stage 5 is what
makes it memorable.**

---

## 1. Where the app is today

**Already good, and worth keeping**

- Login with a signed token, BCrypt passwords and a hand-built Spring Security filter chain.
- An Angular client with a clean app shell, light and dark themes, a table that adapts to small
  screens, and proper loading, empty and error states.
- Written decisions (three ADRs) and a glossary (`CONTEXT.md`) in the client repo.

**What makes it feel bare**

- There is one kind of record, `Employee`, with seven plain fields. Nothing is connected to
  anything else: no manager, no department.
- The job title is free text, and the sidebar has one link.
- There is one real screen, no deployed copy, no CI, and one test per repo, both generated.
- There is no org chart code in either repo, on any branch. If an experiment exists on a laptop,
  push it to a branch before starting stage 2, so the good parts can be reused.

### Fix these before adding features

The README already lists some of these. The ones marked **new** came out of this read. They come from
reading the code, not from running it, so prove each one with a failing test first.

| # | Problem | Where | Why it matters |
|---|---|---|---|
| 1 | Anyone can read, change or delete employees without logging in | `SecurityConfiguration`: `/employee/**` is `permitAll()` | The login protects nothing |
| 2 | **New.** Server errors probably reach the client as `403`, not `500` | Spring forwards errors to `/error`, and the security rules block that path | The client logs the user out on any `403`, so one bad save can throw someone back to the login page |
| 3 | **New.** Registering with someone else's email can lock them out | `AuthUser.email` is not unique, and `findByEmail` fails when it finds two rows | One request can block another person's login |
| 4 | **New.** `POST /employee/add` can overwrite an existing person | `EmployeeController` accepts the whole `Employee` entity, `id` included | "Add" can silently become "replace" |
| 5 | **New.** Every new account is stored as disabled | In `AuthUser`, Lombok's `@Builder` ignores `enabled = true` unless it has `@Builder.Default` | Hidden today because `isEnabled()` ignores the field. Fixing one without the other locks everyone out |
| 6 | The token signing key is in the source code | `JwtService` | Anyone who reads the repo can create a valid token |
| 7 | An expired or broken token throws an error inside the filter | `JwtAuthenticationFilter` | It should be a clean `401` |
| 8 | A production build of the client still calls `localhost:8181` | Both client services import `environment.development.ts` | The client cannot be deployed |

**One trap to know about before the org chart.** `PUT /employee/update` saves whatever the form
sends, and fills missing fields with nothing. Add a `manager` field to `Employee` without changing
that, and **editing someone's phone number will wipe their manager**. Request classes (DTOs) have to
come before the org chart.

---

## 2. Stage 1: lock it down (start here)

**Goal:** the API is safe, its errors make sense, and a robot checks both on every push.

Do these in order. Each line is one small commit.

**Back end**

1. Move the signing key and database login into environment variables. Generate a new key. Treat
   every key or password that was ever committed as public, and never use it again anywhere.
2. Add Testcontainers, so tests start their own MySQL in Docker. Write the first failing test:
   `GET /employee/all` without a token must return `401`.
3. Change `/employee/**` to `authenticated()`, and add an entry point that returns `401` as JSON.
4. In `JwtAuthenticationFilter`, catch bad and expired tokens and return `401`. Move
   `filterChain.doFilter` out of the inner `if`, so a request can never stop halfway.
5. Add one `@RestControllerAdvice` that returns Spring's `ProblemDetail`: `404` for an unknown
   employee, `400` for bad input, `409` for a duplicate, and `500` for the rest. Permit the `ERROR`
   dispatch, so real errors keep their real status.
6. Add a unique constraint on `auth_user.email`, and `@Builder.Default` on `enabled`.
7. Replace `ddl-auto: update` with Flyway. `V1__baseline.sql` creates the tables.
   Drop your local database once, so Flyway starts from empty.
8. Add request classes with validation for add and edit, so "add" ignores any `id` it is sent and
   nobody can set an `employeeCode`.

**Front end**

9. In `auth.interceptor.ts`, log out only on `401`. A `403` means "you are logged in, but not
   allowed", and should show a message. This must be in place before roles arrive in stage 4.
10. Give `environment.ts` a real API address, and import that file in both services.

**Both repos**

11. A GitHub Actions build on every push: `./mvnw verify` here; lint and build in the client.
    `mvnw` is not marked as runnable in Git, so run `git update-index --chmod=+x mvnw` first, or the
    build will fail on Linux.

**Done when** these tests pass in CI: no token gives `401`, an expired token gives `401`, an unknown
employee gives `404`, a duplicate email gives `409`, and adding with an existing `id` creates a new
person instead of replacing one.

> **If you only have one evening:** do steps 1 to 3. They close the biggest hole and leave
> you with your first real test.

**Why it matters to an employer:** the security configuration is one of the first files a reviewer
opens. It should be the best file in the project, not the first problem they find.

---

## 3. Stage 2: the org chart

**Goal:** see the whole company as a chart, find anyone in it, and move people safely.

### Data

```mermaid
erDiagram
    DEPARTMENT ||--o{ EMPLOYEE : "has"
    EMPLOYEE ||--o{ EMPLOYEE : "manages"
    DEPARTMENT {
        bigint id PK
        varchar name UK
    }
    EMPLOYEE {
        bigint id PK
        varchar employee_code UK
        varchar name
        varchar job_title
        bigint department_id FK
        bigint manager_id FK "empty = top of the chart"
        varchar status "ACTIVE, ON_LEAVE, LEFT"
        int version "stops lost edits"
    }
```

One new column, `manager_id`, turns the table into a tree. Someone with no manager is at the top.

### Rules the server must enforce

- Nobody can manage themselves.
- **No loops.** If Thandi reports to Sipho, Sipho cannot be moved under Thandi, or under anyone
  below Thandi.
- Someone who manages people cannot leave until their team has a new manager. Offer "move the team up
  one level" as the default.
- "Delete" becomes "mark as left". The record stays, because stage 5 needs the history.

**The interesting problem.** Two admins press Save at the same moment. One moves Thandi under Sipho,
the other moves Sipho under Thandi. Each move is valid alone, and together they make a loop. The
`version` column does not catch it, because the two saves touch different rows. The fix is to take
one shared database lock before reading or checking anything, so moves happen one at a time. Moves
are rare, so the wait costs almost nothing. Write a test that runs both moves at once and proves
that one is refused.

### API

| Call | What it does |
|---|---|
| `GET /api/v1/org-chart` | Everyone as a flat list: id, name, title, department, manager id, team size |
| `GET /api/v1/employees/{id}/chain` | The managers above one person, up to the top |
| `PATCH /api/v1/employees/{id}/manager` | Moves one person. Returns `409` with a clear reason if a rule blocks it |
| `GET /api/v1/departments` | Departments, with a headcount for each |

Send the chart as a **flat list**, and let the client build the tree. Returning nested `Employee`
objects would run a query per person, and can loop for ever when turned into JSON. For questions
about one branch, use a recursive query (`WITH RECURSIVE`), which MySQL 8 supports.

### Screen

A new route, `/org`, and a second link in the sidebar.

- **Cards joined by lines**, using the avatar component and colour tokens that already exist.
  Branches open and close, and each closed one shows how many people are inside.
- **Search flies to the person** and opens the path above them. Reuse the search box in the top bar.
- **Click a card** to open a side panel: details, manager, team, and Edit.
- **Drag a card onto a new manager.** Show the effect first ("Sipho and the 6 people below will
  move to Naledi"), then Confirm. Offer an Undo afterwards.
- **"Move to…" in the panel** does the same with a keyboard, for people who can't drag.
- **On a phone, show an indented list**, not a tiny chart.

Use `d3-hierarchy` to work out where the cards go, and draw them with Angular. A ready-made chart
widget would hide the part worth showing. That library expects one person at the top, so add an
invisible "company" node above everyone.

Before starting, move the add and edit forms out of `HomeComponent` into one shared component. The
chart needs the same form.

**Sample data:** an invented company of about 120 people in 8 departments, loaded only in a `demo`
profile. A chart of five people proves nothing.

**Done when** you can find a person, move their team, be refused when you try to make a loop, and see
the change after a refresh.

**Why it matters to an employer:** it shows a tree in SQL, a rule that holds under pressure, and a
screen that is more than a form.

---

## 4. Stage 3: put it online

**Goal:** a link that works on a stranger's phone in under a minute.

1. **Upgrade first.** Free support for Spring Boot 3.3 ended in
   [June 2025](https://www.danvega.dev/blog/spring-boot-end-of-life), and Angular 19's ended in
   [May 2026](https://v20.angular.dev/reference/releases). Move up one major version at a time. The
   tests from stages 1 and 2 will tell you what broke.
2. A Dockerfile for each repo, and one `compose.yaml` that starts MySQL, the API and the client with
   one command.
3. Deploy with HTTPS. Allow only the real client address in CORS, and turn the `DEBUG` and `TRACE`
   logging off. As it stands, it can print personal details into the logs.
4. A **Try the demo** button on the login page. Reset the demo data every night.
5. A health check, and API docs generated by springdoc.
6. A short README at the top of each repo: a screenshot, the live link, and three decisions you made.
   Move the long reference sections into `docs/`.

**Done when** someone who has never seen the app can open the link, move a person on the chart, and
understand what it does without help.

**Why it matters to an employer:** most reviewers will click a link before they clone a repo.

---

## 5. Stage 4: who may do what

**Goal:** what you can see and do depends on your place in the chart.

Today an account and an employee are separate on purpose, and the client's `CONTEXT.md` says an
employee "never signs in". This stage changes that. Add an optional `employee_id` to `auth_user`,
update the glossary, and write an ADR that explains why.

| | Employee | Manager | Admin |
|---|:-:|:-:|:-:|
| See the chart, names and titles | ✓ | ✓ | ✓ |
| See phone numbers and emails | own | own branch | all |
| Edit contact details | own | own | all |
| Move people, manage accounts | | | ✓ |
| Draft a reorganisation (stage 5) | | own branch | all |
| Approve a reorganisation (stage 5) | | | ✓ |

- **"Manager" is not a stored role.** You are a manager if people report to you, so the server works
  it out from the chart. Move someone, and their access changes with them.
- **Check it on the server.** Hiding a button is not security. Test that a manager gets `403` for
  someone outside their branch.
- **Create the first admin at startup** from an environment variable, never through the public
  register page.
- **A change log.** Every change stores who, what, when, the old value and the new one. The app can
  only add to it. Show it as a timeline on the person's panel.
- **My team:** a page for managers with their branch, headcount and recent changes.

**Why it matters to an employer:** almost every business system has "it depends who you are" rules,
and few portfolio projects do.

---

## 6. Stage 5: the planner

**Goal:** the part people remember.

### Time travel

Move the reporting line out of `employee` into its own table, with dates.

```mermaid
erDiagram
    EMPLOYEE ||--o{ ASSIGNMENT : "has over time"
    ASSIGNMENT {
        bigint id PK
        bigint employee_id FK
        bigint manager_id FK
        bigint department_id FK
        varchar job_title
        date valid_from
        date valid_to "empty = still true"
    }
    REORG_PLAN ||--o{ PLANNED_MOVE : "contains"
    REORG_PLAN {
        bigint id PK
        varchar name
        varchar status
        date effective_from
        bigint created_by FK
        bigint decided_by FK
        int version
    }
    PLANNED_MOVE {
        bigint id PK
        bigint plan_id FK
        bigint employee_id FK
        bigint expected_manager_id FK "who it was when drafted"
        bigint new_manager_id FK
    }
```

A move no longer overwrites anything. It closes one row and opens another. Then
`GET /api/v1/org-chart?on=2026-06-01` shows the company on that day, and a **date slider** on the
chart animates people to where they were.

This also makes future changes simple. A move approved for 1 March is a row that starts on 1 March,
so no scheduled job is needed.

### Draft reorganisations

1. A manager or admin opens **New plan**. The chart turns into a draft, and nothing real changes.
2. They drag people around. A side panel keeps score: who moves, whose team grows or shrinks, any
   manager with more than ten direct reports, and how many levels deep the company gets.
3. **Before and after**, side by side, with every moved person highlighted.
4. They submit it. An admin who did not write the plan approves or rejects it, with a comment.
5. Approving applies **all of the moves or none of them**, in one transaction.

```mermaid
stateDiagram-v2
    [*] --> Draft
    Draft --> Submitted: submit
    Submitted --> Draft: ask for changes
    Submitted --> Rejected: reject
    Submitted --> Applied: approve
    Applied --> [*]
    Rejected --> [*]
```

**The interesting problem.** The real chart can change while a plan waits. Each planned move
remembers who the manager was when it was drafted. If that is no longer true, the plan shows a
conflict to settle, like a merge conflict in Git.

Three more rules worth a test each:

- Two admins cannot both decide the same plan. The `version` column catches this one.
- One person can never have two managers on the same day.
- The loop check must pass on the start date, and on every later date that already has a change.

A few lines of Java can run these four states. A workflow engine earns its place when flows are long
or change often, and an ADR saying why you left it out is a good thing to be asked about.

**Why it matters to an employer:** history, approvals, conflicts and all-or-nothing changes are
everyday problems in banks, insurers and government systems.

### Optional last step: draft a plan by asking

"Move the support team under Naledi from March." A language model turns the sentence into a **draft
plan**, and the normal rules and approval still apply. It can never change the real chart by itself.
Do this only once stage 5 works without it.

---

## 7. What to leave out

| Leave out | Why |
|---|---|
| Payroll and salaries | Tax rules and very private data, for little extra to show |
| Leave, recruitment, performance reviews | Each is an app of its own, and most would be more CRUD |
| Microservices, Kafka, Kubernetes | One app and one database suit this size. Being able to say why is worth more than using them |
| Rewriting the client in React | It works, and Angular with Spring Boot is a common pairing in large companies |
| Photo uploads, chat, a mobile app | Extra work that does not make the main idea stronger |

**Small extras, only if a stage finishes early:** import people from a CSV file with a preview that
shows bad rows, and export the current view to CSV.

The earlier [MVP roadmap](architecture-mvp.html) fits inside this plan. CO-00 and CO-01 are in stage
1, and CO-03 is a small extra. CO-02 (paging) can wait, because the chart needs everyone at once and
120 people load quickly. Move the table's search and paging to the server if the data ever grows into
the thousands.

---

## 8. How to work through it

- **One stage at a time.** Don't start the next one until the current one is merged, tested and
  written up in a few lines.
- **Write the test for each rule first**, above all for loops, permissions and conflicts.
- **One ADR per big choice.** Good ones: flat list or nested tree, how loops are prevented, why
  "manager" is not a stored role, and why there is no workflow engine.
- **Use AI as a pair, not a ghostwriter.** If you can't explain a file without looking at it, it isn't
  finished.
- **Use invented people and rules only.** Nothing from any employer's systems belongs in this repo.

### Three stories this gives you in an interview

1. **"Two people saved at once and made a loop."** How you found it, proved it with a test and fixed
   it with one lock.
2. **"Editing a phone number would have deleted someone's manager."** Why the API stopped accepting
   database entities.
3. **"The company changed while the plan waited."** How you detect a conflict instead of overwriting
   someone's work.
