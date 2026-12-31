# Employee Manager Application

A Spring Boot REST API with JWT authentication for managing employee records. It is the backend half
of a two-repo project; the Angular client lives in
[`EmployeeManager-Application-Frontend`](https://github.com/Robotbino/EmployeeManager-Application-Frontend).
Together they are an exercise in stateless auth: register or log in to get a signed token, then send
it as a Bearer header on every call.

This project demonstrates a Spring Security 6 filter chain assembled by hand (a `OncePerRequestFilter`,
a `DaoAuthenticationProvider`, BCrypt), JPA entities on MySQL, and plain CRUD over one resource. It is
a learning project and says so: [Known Limitations](#known-limitations) lists what is still open, and
[`docs/architecture-mvp.html`](docs/architecture-mvp.html) scopes the four changes that would take it
to an MVP. The first two, requiring a token and returning clear errors, are done.

[![Java](https://img.shields.io/badge/Java-17-ED8B00)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-6DB33F)](https://spring.io/projects/spring-boot)
[![Spring Security](https://img.shields.io/badge/Spring%20Security-6.3.3-6DB33F)](https://spring.io/projects/spring-security)
[![JJWT](https://img.shields.io/badge/JJWT-0.11.5-000000)](https://github.com/jwtk/jjwt)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1)](https://www.mysql.com/)
[![Lombok](https://img.shields.io/badge/Lombok-1.18.34-BC4521)](https://projectlombok.org/)
[![Maven](https://img.shields.io/badge/Maven-3.9.9%20%28wrapper%29-C71A36)](https://maven.apache.org/)
[![Client](https://img.shields.io/badge/Client-Angular-DD0031)](https://github.com/Robotbino/EmployeeManager-Application-Frontend)

> **Live demo:** _none_ (runs locally) · **Angular client:** [`Robotbino/EmployeeManager-Application-Frontend`](https://github.com/Robotbino/EmployeeManager-Application-Frontend) · **Docs:** [Architecture & MVP roadmap](docs/architecture-mvp.html) (GitHub shows the HTML as source; clone the repo to read it)

---

## Contents

- [Features](#features)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Database Setup](#database-setup)
- [Installation & Running](#installation--running)
- [API Endpoints](#api-endpoints)
- [Security Features](#security-features)
- [Configuration](#configuration)
- [Key Dependencies](#key-dependencies)
- [Testing](#testing)
- [Common Issues & Solutions](#common-issues--solutions)
- [Known Limitations](#known-limitations)
- [Future Enhancements](#future-enhancements)
- [Related](#related)

---

## Features

- **JWT Authentication**: register or log in and receive a signed HS256 token (`access_token`) that is
  valid for 24 hours
- **User Registration & Login**: `POST /api/v1/auth/register` and `POST /api/v1/auth/authenticate`,
  with passwords hashed by BCrypt before they are stored
- **Stateless Security**: no HTTP session. `JwtAuthenticationFilter` reads the `Authorization: Bearer`
  header on every request, checks the token's subject and expiry against the user loaded from the
  database, and puts that user into the `SecurityContext`
- **Employee Management**: full CRUD over employee records, with a random UUID `employeeCode` assigned
  by the server when a record is created
- **Roles**: a `Role` enum with `USER` and `ADMIN`, stored on each account. Every registration is a
  `USER`, nothing grants `ADMIN`, and no endpoint checks a role yet, so any
  registered user can change employees (see [Known Limitations](#known-limitations))
- **RESTful API**: two controllers, seven endpoints, JSON in and out
- **MySQL Database**: persistent storage through Spring Data JPA and Hibernate
- **CORS for the Angular client**: `CorsConfig` allows any `http://localhost` port, with credentials

## Technology Stack

- **Java 17** (`java.version` in `pom.xml`)
- **Spring Boot 3.3.4**: the Web, Security and Data JPA starters
- **Spring Security 6.3.3** (version managed by the Boot parent): one `SecurityFilterChain`, stateless
  sessions, CSRF off
- **Spring Data JPA** on **Hibernate 6.5.3**: entities, repositories and derived queries
- **MySQL** through Connector/J 8.3.0 (managed by Boot). The setup below assumes MySQL 8
- **JJWT 0.11.5** (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`): building, signing and parsing tokens
- **Lombok 1.18.34**: constructors, builders, getters and setters
- **Maven**: the wrapper (`mvnw`, Maven 3.9.9) is committed, so no local Maven install is needed

## Project Structure

```
.
├── .env.example                              # Copy to .env and add your JWT key and DB password
├── docs/
│   ├── architecture-mvp.html                 # Architecture and the four scoped MVP changes
│   └── expansion-plan.md
├── mvnw · mvnw.cmd · .mvn/wrapper/           # Maven wrapper (Maven 3.9.9)
├── pom.xml
└── src/
    ├── main/
    │   ├── java/io/github/robotbino/employeemanager/
    │   │   ├── EmployeeManagerApplication.java   # Entry point
    │   │   ├── employee/
    │   │   │   ├── Employee.java                 # Employee entity (table employee)
    │   │   │   ├── EmployeeController.java       # /employee/**
    │   │   │   ├── EmployeeNotFoundException.java # Thrown for an unknown employee id
    │   │   │   ├── EmployeeRepository.java       # findEmployeeById, deleteEmployeeById
    │   │   │   └── EmployeeService.java          # CRUD; assigns the UUID employeeCode
    │   │   ├── auth/
    │   │   │   ├── AuthenticationController.java # /api/v1/auth/**
    │   │   │   ├── AuthenticationService.java    # register / authenticate
    │   │   │   ├── AuthRepository.java           # findByEmail
    │   │   │   ├── EmailAlreadyRegisteredException.java # Thrown for a repeat registration
    │   │   │   ├── AuthUser.java                 # Account entity (table auth_user); implements UserDetails
    │   │   │   ├── Role.java                     # USER, ADMIN
    │   │   │   └── dto/
    │   │   │       ├── AuthenticationRequest.java    # Login request
    │   │   │       ├── AuthenticationResponse.java   # { "access_token": ... }
    │   │   │       └── RegisterRequest.java          # Registration request
    │   │   ├── common/
    │   │   │   ├── ApiError.java                 # The JSON body of an error
    │   │   │   └── GlobalExceptionHandler.java   # Maps exceptions to ApiError and a status
    │   │   └── security/
    │   │       ├── ApplicationConfig.java        # UserDetailsService, DaoAuthenticationProvider, BCrypt
    │   │       ├── CorsConfig.java               # Allowed origins and methods
    │   │       ├── JwtAuthenticationFilter.java  # OncePerRequestFilter that reads the Bearer header
    │   │       ├── JwtService.java               # Build, sign, parse and validate tokens
    │   │       └── SecurityConfiguration.java    # The SecurityFilterChain
    │   └── resources/
    │       └── application.yml                   # Port, datasource, JPA, JWT and logging settings
    └── test/java/io/github/robotbino/employeemanager/
        ├── EmployeeManagerApplicationTests.java  # contextLoads (needs MySQL)
        ├── auth/AuthenticationServiceTest.java          # Repeat registrations (no database)
        ├── common/GlobalExceptionHandlerTest.java        # Error statuses and messages (no database)
        ├── employee/EmployeeControllerSecurityTest.java  # Token rules for /employee/** (no database)
        └── employee/EmployeeServiceTest.java             # Unknown ids on update and delete (no database)
```

Code is packaged by feature: a change to employees stays inside `employee/`.

## Prerequisites

Before running this application, make sure you have:

- **Java 17** or newer (a JDK). `java.version` in `pom.xml` is 17
- **MySQL 8** running locally on port 3306
- **Maven** is optional. The repo ships the Maven wrapper (`./mvnw` on macOS/Linux, `mvnw.cmd` on
  Windows), which downloads Maven 3.9.9 on first use
- An IDE (IntelliJ IDEA, Eclipse or VS Code) if you want one; none is required

## Database Setup

1. Create the database the app expects (note: no underscore in the name):
```sql
CREATE DATABASE employeemanager;
```

2. The connection settings live in `src/main/resources/application.yml` (there is no
   `application.properties`). As committed:
```yaml
server:
  port: 8181

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/employeemanager
    username: root
    password: ${DB_PASSWORD}      # read from .env or the environment
    driver-class-name: com.mysql.cj.jdbc.Driver

  jpa:
    hibernate:
      ddl-auto: update            # Hibernate creates and alters the tables at startup
    show-sql: true
```

Put your MySQL password in `.env` (see [Installation & Running](#installation--running)), never in this
file. If you don't use `root`, override the user with the environment variable
`SPRING_DATASOURCE_USERNAME`. With `ddl-auto: update`, the `auth_user` and `employee` tables are
created on the first run; there are no migration scripts.

## Installation & Running

1. **Clone the repository**
```bash
git clone https://github.com/Robotbino/EmployeeManager-Application.git
cd EmployeeManager-Application
```

2. **Create your `.env`**: copy `.env.example` to `.env` in the project root. Set `DB_PASSWORD` to your
   MySQL password, and `JWT_SECRET` to the output of:
```bash
openssl rand -base64 32
```
`.env` is ignored by git. The application does not start without both values.

3. **Build the project**
```bash
./mvnw clean install -DskipTests      # Windows: mvnw.cmd clean install -DskipTests
```
`-DskipTests` is deliberate. The `contextLoads` test boots the whole application context against the MySQL
in `application.yml`, so a plain `clean install` fails when the database is not up (see
[Testing](#testing)).

4. **Run the application**
```bash
./mvnw spring-boot:run                # Windows: mvnw.cmd spring-boot:run
```

The application starts on `http://localhost:8181` (`server.port` in `application.yml`). The Angular
client is expected on `http://localhost:4200`, and any other `http://localhost` port is allowed too.

## API Endpoints

### Errors

Errors raised while handling a request share one shape:
```json
{
  "timestamp": "2026-12-31T12:00:00Z",
  "status": 404,
  "message": "Employee 7 was not found.",
  "path": "/employee/find/7"
}
```

| Status | When |
|---|---|
| `400` | The body is malformed, or a value is missing or too long |
| `401` | The email or password is wrong at login |
| `403` | The token is missing, expired or invalid. Spring writes this body, so it has no `message` |
| `404` | The employee or the URL does not exist |
| `409` | The email is already registered |
| `500` | Anything unexpected. The details go to the log, not to the client |

### Authentication Endpoints

Both endpoints are public (`permitAll`) and both return `200 OK` with the same body: a signed JWT under
the key `access_token`.

#### Register a New User
```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "firstName": "John",
  "lastName": "Doe",
  "email": "john.doe@example.com",
  "password": "password123"
}
```

Creates an account with role `USER` and the BCrypt hash of the password, then returns a token
straight away. Each email can be registered once; a second attempt is a `409`.

**Response:**
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

#### Login
```http
POST /api/v1/auth/authenticate
Content-Type: application/json

{
  "email": "john.doe@example.com",
  "password": "password123"
}
```

Checks the credentials through Spring's `AuthenticationManager` and returns a fresh token.

**Response:**
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

### Employee Endpoints

> **Note:** every employee endpoint requires a valid token. A missing, expired or invalid token gets a
> `403`. Send the header with each request:
> ```
> Authorization: Bearer your_jwt_token_here
> ```

An employee looks like this in every response:
```json
{
  "id": 1,
  "name": "Jane Smith",
  "email": "jane.smith@example.com",
  "jobTitle": "Software Engineer",
  "imageUrl": "https://example.com/image.jpg",
  "phone": "+1234567890",
  "employeeCode": "3f1c2e7a-9b4d-4c1e-8a2f-5d6e7f8a9b0c"
}
```

`employeeCode` is a random UUID set by the server when the employee is created. The column is
`updatable = false`, so it never changes afterwards.

#### Get All Employees
```http
GET /employee/all
Authorization: Bearer {token}
```
`200 OK` with a JSON array of every employee. There is no pagination.

#### Get Employee by ID
```http
GET /employee/find/{id}
Authorization: Bearer {token}
```
`200 OK` with the employee. An unknown id is a `404`.

#### Add New Employee
```http
POST /employee/add
Authorization: Bearer {token}
Content-Type: application/json

{
  "name": "Jane Smith",
  "email": "jane.smith@example.com",
  "jobTitle": "Software Engineer",
  "phone": "+1234567890",
  "imageUrl": "https://example.com/image.jpg"
}
```
`201 Created` with the saved employee, including its new `id` and `employeeCode`. Any
`employeeCode` in the request is overwritten.

#### Update Employee
```http
PUT /employee/update
Authorization: Bearer {token}
Content-Type: application/json

{
  "id": 1,
  "name": "Jane Smith",
  "email": "jane.smith@example.com",
  "jobTitle": "Senior Software Engineer",
  "phone": "+1234567890",
  "imageUrl": "https://example.com/image.jpg"
}
```
`200 OK` with the updated employee. Send the whole record; an unknown `id` is a `404`.

#### Delete Employee
```http
DELETE /employee/delete/{id}
Authorization: Bearer {token}
```
`200 OK` with an empty body. An unknown id is a `404`.

## Security Features

### JWT Token
- Tokens are generated on successful registration or login (`JwtService.generateToken`)
- Signed with HS256 using a 256-bit key. The subject is the user's email, `iat` is set, and the
  token expires **24 hours** after it is issued (`1000 * 60 * 60 * 24` in `JwtService.java`)
- `isTokenValid` checks two things: the subject equals the username of the user loaded from the
  database, and the token has not expired
- `JwtAuthenticationFilter` skips `/api/v1/auth/**`, lets requests with no `Bearer` header through
  unauthenticated, and otherwise loads the user and sets the `SecurityContext`. An invalid token is
  treated like no token, so the security rules reject the request
- Sessions are `STATELESS` and CSRF is disabled; there are no cookies to protect

### Password Hashing
- Passwords are hashed with `BCryptPasswordEncoder` (declared in `ApplicationConfig.java`) before
  they are stored in `auth_user.password`
- No plain-text passwords are stored. Login compares the hash through `DaoAuthenticationProvider`

### Authentication Flow
1. User registers or logs in with credentials
2. Server validates the credentials and generates a JWT
3. Client stores the token and sends it as `Authorization: Bearer <token>`. The Angular client does
   this with an HTTP interceptor (see the request map in `docs/architecture-mvp.html`)
4. On each request that carries a token, the filter validates it and the request runs as that user.
   Anything else outside `/api/v1/auth/**` is rejected with a `403`

## Configuration

### JWT Secret Key
The signing key is a Base64 string read from `JWT_SECRET`, either an environment variable or a line in
a `.env` file in the project root (see [Installation & Running](#installation--running)). `.env` is
ignored by git. Changing the key logs everyone out. The key in the repo's older history is retired.

### Token Expiration
To change the token lifetime, modify this line in `JwtService.java`:
```java
.setExpiration(new Date(System.currentTimeMillis() + 1000 * 60 * 60 * 24))
// Current: 24 hours (1000 ms * 60 s * 60 min * 24 h)
```

### Port and Logging
`server.port` is `8181`. The `logging.level` block in `application.yml` sets the application package,
`org.hibernate.SQL`, `org.springframework.transaction`, `org.springframework.jdbc.datasource` and
`org.springframework.security` to `DEBUG`, and `org.hibernate.type.descriptor.sql.BasicBinder` to
`TRACE`, with `show-sql` and `format_sql` on as well. That is useful while learning and far too
chatty for anything else; turn it down before deploying.

## Key Dependencies

| Artifact | Version | Scope | Why it is here |
|---|---|---|---|
| `spring-boot-starter-web` | 3.3.4 (parent) | compile | REST controllers, Jackson |
| `spring-boot-starter-security` | 3.3.4 (parent) | compile | The filter chain, `AuthenticationManager`, BCrypt |
| `spring-boot-starter-data-jpa` | 3.3.4 (parent) | compile | `JpaRepository`, Hibernate |
| `mysql-connector-j` | 8.3.0 (managed) | runtime | JDBC driver |
| `io.jsonwebtoken:jjwt-api` | 0.11.5 | compile | JWT API |
| `io.jsonwebtoken:jjwt-impl` | 0.11.5 | runtime | JWT implementation |
| `io.jsonwebtoken:jjwt-jackson` | 0.11.5 | runtime | JSON (de)serialisation of claims |
| `org.projectlombok:lombok` | 1.18.34 | provided | Boilerplate |
| `spring-boot-starter-test` | 3.3.4 (parent) | test | JUnit 5, Spring test support |
| `spring-security-test` | 6.3.3 (managed) | test | Security support for MockMvc tests |

## Testing

### Automated tests
- `EmployeeControllerSecurityTest` checks that every employee endpoint rejects a request without a
  token, that a valid token works, and that expired, malformed, wrongly signed and unknown-user tokens
  are rejected. It needs no database.
- `GlobalExceptionHandlerTest` checks the status and message of each kind of error, and
  `EmployeeServiceTest` checks unknown ids. `AuthenticationServiceTest` checks repeat registrations.
  None of them needs a database.
- `EmployeeManagerApplicationTests` is the Spring Initializr `contextLoads()` test. It boots the full
  context against the MySQL in `application.yml`, so it fails when that database is not running, and
  it needs `JWT_SECRET` and `DB_PASSWORD`.

```bash
./mvnw test        # needs MySQL up and .env filled in
./mvnw test -Dtest=EmployeeControllerSecurityTest   # no database needed
```

There is no CI; nothing runs on push.

### Testing with Postman

1. **Register a user**: send a POST request to `/api/v1/auth/register`
2. **Copy the token** from the `access_token` field in the response
3. **Set up authorisation**: in Postman, go to the Authorization tab
   - Type: Bearer Token
   - Token: paste your JWT
4. **Call the employee endpoints**: a missing or expired token is rejected with a `403`

## Common Issues & Solutions

### Issue: Database Connection Failed
**Solution**: verify MySQL is running on `localhost:3306`, that the `employeemanager` database exists,
that `DB_PASSWORD` in `.env` is right, and that the username in `application.yml` matches your MySQL user.

### Issue: `mvnw clean install` fails in the test phase
**Solution**: the `contextLoads` test needs the database. Start MySQL first, or build with
`-DskipTests`.

### Issue: 403 on a request
**Solution**: check the header reads `Authorization: Bearer <token>` and the token is under 24 hours
old. Tokens issued before the signing key changed no longer work.

### Issue: `Could not resolve placeholder 'JWT_SECRET'` (or `'DB_PASSWORD'`)
**Solution**: create `.env` from `.env.example`, and run the app with the project root as its working
directory.

### Issue: Token Expired
**Solution**: log in again to get a new token. Tokens expire after 24 hours.

### Issue: `Error executing DDL` mentioning `uk_auth_user_email` at startup
**Solution**: a "can't drop" warning on the first start is harmless. A "duplicate entry" warning means
`auth_user` already holds the same email twice, so the unique rule was not added and those accounts
cannot log in. Remove the extra rows and restart.

### Issue: CORS Errors
**Solution**: CORS is configured in `CorsConfig.java`, which allows any `http://localhost` port with
`GET`, `POST`, `PUT`, `DELETE` and `OPTIONS`. Add your origin there if your client runs elsewhere.

## Known Limitations

These are stated plainly rather than hidden. The first two are the subject of
[`docs/architecture-mvp.html`](docs/architecture-mvp.html).

- **No pagination or search.** `GET /employee/all` returns every row. CO-02 replaces it with a paged,
  searchable endpoint.
- **No export.** CO-03 adds a CSV export endpoint.
- **Roles exist but nothing uses them.** Every registration is `USER`, nothing assigns `ADMIN`, and
  no endpoint checks a role, so anyone who registers can add, edit and delete employees.
- **Schema by `ddl-auto: update`.** Hibernate creates and alters the tables at startup. There is no
  Flyway or Liquibase, so there is no record of schema changes and no way to roll one back.
- **Logging is wide open.** `application.yml` runs the application package, Hibernate SQL, Spring
  transactions, JDBC and Spring Security at `DEBUG`, with `show-sql` on and
  `org.hibernate.type.descriptor.sql.BasicBinder` at `TRACE`, which is meant to print every bound
  SQL parameter. Fine on a laptop, not anywhere else.
- **Few tests.** Only the token rules, error handling, unknown ids and repeat registrations are covered. `contextLoads` still needs a live MySQL.
- **No CI.** Nothing runs on push.
- **No deployed instance.** Everything runs locally.

## Future Enhancements

The four MVP change orders come first, in the order the architecture doc gives them:

- [x] **CO-00**: require a token on `/employee/**` (`permitAll` → `authenticated()`)
- [x] **CO-01**: a global error contract (`@RestControllerAdvice`, `EmployeeNotFoundException` → 404)
- [ ] **CO-02**: server-side pagination and search on the employee list
- [ ] **CO-03**: CSV export of the employee list

Then, in no particular order:

- [x] Move the JWT secret and the database password out of the source and into the environment
- [ ] Role-based endpoint restrictions on top of CO-00, and a way to grant `ADMIN`
- [x] A unique constraint on `auth_user.email`, with a clean error for a duplicate registration
- [ ] Refresh token implementation
- [ ] Email verification for registration
- [ ] Password reset functionality
- [ ] User profile management
- [ ] Flyway migrations in place of `ddl-auto: update`
- [ ] Integration tests against H2 so `mvnw test` does not need MySQL, and CI to run them on push
- [ ] API documentation with Swagger/OpenAPI
- [ ] Docker containerisation

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## Related

- [`Robotbino/EmployeeManager-Application-Frontend`](https://github.com/Robotbino/EmployeeManager-Application-Frontend):
  the Angular client for this API
- [`Robotbino/gameStore-backend`](https://github.com/Robotbino/gameStore-backend) and
  [`Robotbino/gameStore`](https://github.com/Robotbino/gameStore): the larger Spring Boot + React
  project, also behind a JWT API
- [github.com/Robotbino](https://github.com/Robotbino): everything else

## Contact

Bino Hlongwana - email: HlongwanaBino@gmail.com

Project Link: [https://github.com/Robotbino/EmployeeManager-Application](https://github.com/Robotbino/EmployeeManager-Application)

## Acknowledgements

- Spring Boot Documentation
- JWT.io for JWT resources
- Stack Overflow community

---

**Note**: This is a learning project. The gaps are listed in [Known Limitations](#known-limitations)
rather than hidden. Before any real use it would also need HTTPS, rate limiting, input validation on
the request bodies, and structured logging and monitoring.
