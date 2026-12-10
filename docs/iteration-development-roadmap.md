# AmiLingo Platform · Iteration 1 Development Doc

> Version: Iteration 1 · 2026-09-12 (continuously extended through 2026-12-10)
> Readers: all backend developers
> Purpose: align the team's understanding of the project architecture, business chains and shared infrastructure — including JwtUtil, PetUtil, SecurityUtil and architecture chains; make explicit **which capabilities are already encapsulated and must be reused, and which must not be re-implemented**, so that everyone doesn't write their own version.

---

## Table of contents

| Part | Chapters | Topics |
|---|---|---|
| Iteration 1 main doc | 1 ~ 8 | Architecture / business chains / module responsibilities / shared utils / dev conventions / Anti-Patterns / risks / integration checklist |
| Supplement (1) · lang module & AI gateway | 9 ~ 13 | lang module structure and responsibilities, AiGateway, alignment with Iteration 1 conventions, risks, task board |
| Supplement (2) · Python AI service landing | 14 ~ 21 | Process topology, writing/image/Java-bridge chains, Python module list, unified response contract, IELTS frontend conventions, Java-side revisions, risks, task board |
| Career job discovery | 22 | job matching / job-hunt profile / application progress / offer compare / deadline center |
| Campus exploration | 23 | recommendation boundaries / task status |
| Academic onboarding | 24 | research time management, module boundaries, integration entry points |
| Contest module | 25 | competitions / registration / teams / submissions / judging / certificates / notifications |
| Interest module | 26 | interest tags / user interests / recommendation |

**lang / AI quick links**: structure and startup of the twin frontend apps in [src/main/react/latest/lang/README.md](../src/main/react/latest/lang/README.md); writing/speaking/practice endpoint field contracts in [writing-frontend-api.md](writing-frontend-api.md).

---

## 0. Three-sprint delivery map

> The full product is delivered across three two-week sprints. Each sprint's user stories are tracked in Leangoo (Chinese + English) and map to the chapters below. Status icons follow [scrum.md](util/scrum.md).

| Sprint | Milestone | Scope | Related chapters |
|---|---|---|---|
| **Sprint 1** | Core Loop（核心闭环） | account & auth, pet companion, AI essay grading | 1–8, 9–13, 14–21 |
| **Sprint 2** | Business Modules（业务板块） | research, paper, patent, career, contest | 22 (career), 25 (contest), Kickoff ledgers |
| **Sprint 3** | Refinement（完善加固） | paper/patent/research permissions & progress linkage, academic onboarding, interest | 24 (academic), 26 (interest) |

| Module | Sprint | Status |
|---|---|---|
| user (auth) | Sprint 1 | ✅ done |
| pet | Sprint 1 | ✅ done |
| lang (AI writing grading) | Sprint 1 | ✅ done |
| research (project ledger) | Sprint 2 | ✅ done |
| paper (ledger) | Sprint 2 | ✅ done |
| patent (ledger) | Sprint 2 | ✅ done |
| career | Sprint 2 | ✅ done |
| contest | Sprint 2 | ✅ done |
| paper/patent/research hardening | Sprint 3 | ✅ done |
| academic onboarding & time management | Sprint 3 | ✅ done |
| interest | Sprint 3 | ✅ done |

---

## 1. Overall architecture

### 1.1 Tech stack

| Layer | Choice |
|---|---|
| Framework | Spring Boot 4.1.1 / Spring Security / Spring Data JPA / Spring Data Redis |
| Database | MySQL (Hibernate `ddl-auto: update`) |
| Cache | Redis (Lettuce connection pool) |
| Auth | JJWT 0.12.6 (`jjwt-api` + `jjwt-impl` + `jjwt-jackson`) |
| Utilities | Lombok, Jackson 3 (`tools.jackson`) |
| JDK | 21 |

### 1.2 Layered architecture

```
┌──────────────────────────────────────────────────────────────┐
│  api/          Interface layer (Controllers) — parameter     │
│                handling and response wrapping only           │
├──────────────────────────────────────────────────────────────┤
│  component/    Business component layer (Service / Strategy  │
│                / Cache / Repo)                                │
├──────────────────────────────────────────────────────────────┤
│  common/       Shared layer (DTO / exceptions / Util /       │
│                Config / annotations incl. rate-limit         │
│                @RateLimit and auth check @RequireAuth)        │
│                — shared by everyone                           │
├──────────────────────────────────────────────────────────────┤
│  entity/       Data entities (JPA @Entity)                   │
└──────────────────────────────────────────────────────────────┘
```

**Layering rules (mandatory)**:
- The `api` layer **only**: receives HTTP requests, calls the `component` layer, wraps the response. **No** business logic, direct Repository/Redis access in Controllers.
- The `component` layer carries all business logic, accesses `entity`/`repository` downward, and is called by `api` upward.
- `common` is a **cross-cutting** layer every layer may depend on; but `common` **must not** depend back on `api`/`component`/`entity` (`JwtUtil` referencing `User` is a historical leftover; new code must never make `common` depend on `entity`).

### 1.3 Package structure overview

```
com.amilingo.platform
├── api/                 # HTTP endpoints
│   ├── pet/             # Pet controller
│   └── user/            # AuthController, UserController
├── common/              # shared by everyone (key! no re-implementation elsewhere)
│   ├── annotation/      # Java meta-annotations incl. rate limit @RateLimit, auth check @RequireAuth
│   ├── aspect/          # custom meta-annotation injectors / executors
│   ├── config/          # SecurityConfig, RedisConfig, JwtAuthenticationFilter, login/*
│   ├── dto/             # ApiResponse, UserDTO, request/*
│   ├── exceptions/      # exception hierarchy
│   └── util/            # JwtUtil, Snowflake
├── component/           # business components
│   ├── abstracts/       # business interfaces: IUserService, IPetService etc.
│   ├── caching/         # UserCache, EmailCodeCache
│   ├── login/           # EmailPasswordStrategy
│   ├── redis/           # AbstractCacheEngine, ICacheable, RedisService, RedisDistributedLock
│   ├── services/user/   # UserService, MailService
│   ├── BaseLoginStrategy, ILoginStrategy, LoginStrategyFactory, LoginAttemptService
├── module/              # business domains
│   ├── user/            # user module
│   │   ├── entity/
│   │   │   ├── user/             # user DB entities
│   │   │   └── achievement/      # achievement DB entities
│   │   ├── repository/           # UserRepository
│   │   └── service/              # user services
│   ├── pet/                      # pet module
│   │   ├── entity/pet/           # pet DB entities
│   │   ├── repository/           # PetRepository
│   │   └── service/              # pet services
│   └── career contest interest lang/ # business domains (landed in Sprint 2 / Sprint 3)
├── infra/                        # ai gateway (landed in Sprint 1); audit placeholder
└── GlobalExceptionHandler, PlatformApplication
```

---

## 2. Core business chains

Iteration 1 landed three integration-ready chains. Described below in **request-flow order**; the classes involved explain their roles within each chain.

### 2.1 Chain 1: user authentication (login / register / request auth)

The most important chain of Iteration 1, crossing `api → component → common`.

#### 2.1.1 Login

```
POST /api/v1/auth/portal/login
        │
        ▼
AuthController.login()
        │  ① extract loginType + credential
        ▼
LoginStrategyFactory.getStrategy(loginType)
        │  ② route to the concrete strategy by type (currently: EMAIL_PWD)
        ▼
BaseLoginStrategy.authenticate()          ← template method, shared by all login methods
        │  ③ LoginAttemptService.checkLockedOrThrow()  (Redis lock check)
        │  ④ call subclass doAuthenticate()
        ▼
EmailPasswordStrategy.doAuthenticate()
        │  ⑤ UserService.loginViaEmailPwd(email, password)
        │     → UserRepository.findUserByEmail → BCrypt comparison
        ▼
        │  ⑥ success: LoginAttemptService.clearAttempts()
        │     failure: LoginAttemptService.recordFailedAttempt()
        │           · RedisDistributedLock keeps the counter atomic
        │           · at the limit, write the lock key and throw LoginFailedException(locked)
        ▼
AuthController.login()
        │  ⑦ JwtUtil.generateToken(user) issues the JWT
        │  ⑧ write HttpOnly Cookie: access_token (7 days)
        ▼
returns { success, access_token, data: UserDTO }
```

**Key design points**:
- **Strategy pattern**: adding a login method (SMS, WeChat, email code) only requires: ① a new class extending `BaseLoginStrategy`; ② implement `getType()`, `doAuthenticate()`, `extractIdentityKey()`; ③ register it as `@Bean("TYPE_NAME")` in `LoginStrategyConfig`. **No changes** to `AuthController` or `LoginStrategyFactory`.
- **Failure lockout**: `BaseLoginStrategy` already has built-in 5 failures → 30-minute lockout; subclasses opt out via `needAttemptTracking()` (code-login can override to `false`). **Do not** write your own counting logic in strategies.

#### 2.1.2 Registration

```
POST /api/v1/auth/portal/register
        │
        ▼
AuthController.register()
        │
        ▼
UserService.register()
        │  ① Snowflake.nextId() generates the distributed ID
        │  ② PasswordEncoder.encode() hashes the password
        │  ③ UserRepository.save()
        ▼
returns 201 + token (registration logs you in)
```

#### 2.1.3 Request auth (every protected request)

```
Any Request → JwtAuthenticationFilter (in the Spring Security chain, before UsernamePasswordAuthenticationFilter)
        │
        │  ① extractToken(): Authorization: Bearer xxx first, then the access_token cookie
        │
        ▼
JwtUtil.validateToken(token)     ← signature verification + expiry check
        │  passes
        ▼
JwtUtil.extractUserId(token)     ← user ID from the payload's userId claim
        │
        ▼
UserRepository.findUserById(userId)
        │
        ▼
build AuthenticatedUser (implements UserDetails)
        │
        ▼
SecurityContextHolder.setAuthentication(...)
        │
        ▼
later Controllers get the current user via SecurityUtil
```

**Important**: `JwtAuthenticationFilter` catches every exception and only logs — it **never breaks the filter chain**. That means unauthenticated requests still reach Controllers, so **protected endpoints must actively call `SecurityUtil.requireAuthentication()` or `SecurityUtil.getCurrentUserId()`** in the Controller / Service (the latter throws `UserNotFoundException`).

### 2.2 Chain 2: user data read/write (cache-first)

```
Controller → UserService
        │
        ├─ read (getUserById / getUserByEmail)
        │     ① check UserCache (Redis) first
        │     ② CacheMissedException → query UserRepository (MySQL)
        │     ③ on hit, backfill Redis, then return
        │
        └─ write (saveUser)
              ① try UserCache.cache() to write Redis
              ② on CacheException, degrade to writing MySQL
```

**Key design points**:
- The **Cache-Aside** pattern is already encapsulated in `AbstractCacheEngine`; `UserCache` only implements `getKeyPrefix()`, `getId()`, `deserializeCachedObject()`.
- `UserCache` additionally maintains the `email → userId` secondary mapping (`getUserByEmail` / `setUserEmailKey`) to avoid DB queries by email every time.

### 2.3 Chain 3: email verification code

```
POST /api/v1/users/send  (login required)
        │
        ▼
UserController.sendEmailValidationCode()
        │  ① SecurityUtil.getCurrentUserId() gets the current user
        │  ② UserService.getUserById() gets the user's email
        ▼
MailService.sendEmailBindingCode(email, userId)
        │  ① EmailCodeCache.cache(code) stores it in Redis (key = email + userId)
        │  ② JavaMailSender sends the mail
        ▼
returns "验证码已发送"
```

Validation calls `MailService.validateEmailCode(user, code)`, which internally `getAndDelete`s the cached code (one-time).

---

## 3. Module responsibilities & integration checklist

### 3.1 `api/` — interface layer

| Controller | Path prefix | Responsibility |
|---|---|---|
| `AuthController` | `/api/v1/auth/portal` | login, register, logout. **Login goes through the strategy factory; registration calls UserService directly** |
| `UserController` | `/api/v1/users` | user list, sending email codes. **Login-required endpoints must call `SecurityUtil.requireAuthentication()`** |

### 3.2 `component/` — business component layer

| Sub-package/class | Responsibility | Convention when adding similar features |
|---|---|---|
| `services/MailService` | mail sending + verification-code cache read/write | everything mail-related goes through here; do not use JavaMailSender directly elsewhere |
| `caching/UserCache` / `EmailCodeCache` | concrete caches extending `AbstractCacheEngine` | new caches extend `AbstractCacheEngine<T, ID>` and implement the three abstract methods |
| `BaseLoginStrategy` / `ILoginStrategy` / `LoginStrategyFactory` | login strategy template | new login methods extend `BaseLoginStrategy` and register a Bean in `LoginStrategyConfig` |
| `LoginAttemptService` | login-failure counting + distributed lock | **do not write your own failure counter** — reuse this service |
| `redis/RedisService` | Redis basic-operation wrapper | all Redis operations go through it; do not inject `RedisTemplate` in business code |
| `redis/RedisDistributedLock` | Lua-based distributed lock | inject this Bean when you need distributed mutual exclusion; do not `setIfAbsent` yourself |
| `redis/AbstractCacheEngine` | cache template (serialization/deserialization/backfill) | new caches extend it |

### 3.2.1 `module/` — business component layer
| Sub-package/class | Responsibility | Convention when adding similar features |
|---|---|---|
| `module/<domain>/repository/UserRepository` | JPA data access | repositories for new entities go in `module/<domain>/repository/`, extending `JpaRepository` |
| `module/user/service/UserService` | user CRUD + login validation, implements `IUserService` | new business services go in `module/<domain>/service/`, with the interface defined in `component/abstracts/` |


### 3.3 `common/` — shared layer (**shared by everyone, re-implementation forbidden**)

See chapter 4.

### 3.4 `module/<domain>/entity/` — entity layer

| Entity | Table | Key fields |
|---|---|---|
| `User` | `users` | `id`(Long, Snowflake), `username`, `passwordHash`, `email`, `createdAt` |
| `LearningRecord` | `learning_records` | id(Long, Snowflake), user_id(Long, Snowflake), zone (lang/contest/career/interest), task_name, score (0-100), duration_minutes, created_at |
| `Pet` | `pets` | user_id (primary key (Long, Snowflake)), name, exp, level, evolution_stage (egg/baby/adult/legend), last_fed_at, mood (happy/sad/neutral) |
| `UserStat` | `user_stats` | user_id (primary key (Long, Snowflake)), total_exp, total_days, current_streak, badges (one-to-many FK to Badges entities) |
| `Badge` | `badages` | `id`(Long, Snowflake), `name`, `discription`, `value` |

---

## 4. Key shared utils & meta-annotations & infrastructure (anti-reinvention · key chapter)

The capabilities below **are already encapsulated; all developers must inject and use them directly — implementing similar logic yourself is strictly forbidden**.

### 4.0.1 Shared meta-annotation `@RateLimit` — per-IP rate limiting

**Location**: `common/annotation/RateLimit.java`
**Parameters**:
* timeWindow — counter reset window (default 60, **unit: seconds**)
* maxRequests — max requests within the window (default 5, **unit: requests**)

**Where it can go**: on controller methods
**Usage**:
```java
@RateLimit(timeWindow = 60, maxRequests = 5)
@GetMapping("/info")
public ApiResponse<String> info() {
    return ApiResponse.ok("信息");
}
```

Over the limit returns HTTP 429 with `{"success":false,"message":"请求过于频繁，请稍后再试","data":null}`.

### 4.0.2 Shared meta-annotation `@RequireAuth` — login check

**Location**: `common/annotation/RequireAuth.java`
**Parameters**: none
**Where it can go**: on controller methods

**Usage**:
Put `@RequireAuth` on a controller method — equivalent to calling `SecurityUtil.requireAuthentication()` on the first line:
```java
@RequireAuth
@GetMapping("/send")
public ApiResponse<Void> sendEmailValidationCode() {
  // guaranteed logged-in here; SecurityUtil.getCurrentUserId() is safe
  Long userId = SecurityUtil.getCurrentUserId();
    ...
}
```
- Automatically calls `SecurityUtil.requireAuthentication()`; throws SecurityException when not logged in
- GlobalExceptionHandler already maps SecurityException → 401; no extra config needed

### 4.1 `JwtUtil` — JWT issuing & parsing

**Location**: `common/util/JwtUtil.java`

| Method | Purpose | Notes |
|---|---|---|
| `generateToken(User)` | issues a token containing the `userId` claim | **single entry point** — do not call `Jwts.builder()` yourself |
| `extractUserId(token)` | extracts userId from the token (String) | handles Bearer prefix and type compatibility internally |
| `validateToken(token)` | signature + expiry check | returns Boolean, never throws |

**Config**: `jwt.secret`, `jwt.expiration` (**milliseconds**; `application.yml` default 86400000 = 1 day).

**Forbidden**: writing `Jwts.builder()...compact()` or `Jwts.parser()...` anywhere else.

### 4.2 `SecurityUtil` — current logged-in user

**Location**: `common/config/security/SecurityUtil.java` (static utility class)

| Method | Purpose |
|---|---|
| `getCurrentUserId()` | get current user ID; throws `UserNotFoundException` when not logged in |
| `getCurrentAuthenticatedUser()` | get `AuthenticatedUser` (userId/username/role); null when not logged in |
| `isAuthenticated()` | login check |
| `requireAuthentication()` | throws `SecurityException` when not logged in (mapped to 401 by the global handler) |
| `requireAdmin()` / `isAdmin()` | admin authorization |

**Mandatory**: every Controller/Service needing the "current user" calls `SecurityUtil.getCurrentUserId()` — **never** read from `SecurityContextHolder` yourself.

### 4.3 `Snowflake` — distributed ID generation

**Location**: `common/util/Snowflake.java`

| Method | Purpose |
|---|---|
| `Snowflake.nextId()` | generates a globally unique Long ID |

**Config**: `microservice.workerid`, `microservice.dadacenterid` (note: the config key is misspelled as `dadacenterid` — do not "fix" it).

**Mandatory**: every new entity needing a primary key uses `Snowflake.nextId()` — **not** DB auto-increment or UUID.

### 4.4 `PetUtil`
| Method | Purpose |
|---|---|
| `PetUtil.calcExp(score, duration)` | computes a Long XP value |

**Notes**
score (0-100)
duration in minutes

The pet XP formula is centrally provided by A as a utility: `PetUtil.calcExp(score, duration)` — everyone calls the same one.

Input constraints

- score clamped to [0, 100], duration clamped to ≥ 0, guarding against abnormal input
  Base XP

- score * 10, so a perfect 100 → 1000 base points
  Duration bonus (diminishing returns)

- sqrt(duration/60 + 1) gives diminishing growth, preventing XP blow-up from long idle sessions
- Reference values: 0 min → 1.0x, 60 min → 1.41x, 240 min → 2.0x, 1440 min (24h) → 5.0x
  Hard cap

- Final result is capped at 10000 to prevent overflow / absurd values

### 4.5 `RedisService` — Redis operations wrapper

**Location**: `component/redis/RedisService.java`

| Method | Purpose |
|---|---|
| `setValue(key, value[, timeout])` | write a string value |
| `getValue(key)` | read a value |
| `setIfAbsent(key, value, timeout)` | SETNX |
| `getExpireSeconds(key)` | query TTL |
| `deleteValue(key)` | delete |
| `deleteIfValueMatches(key, expected)` | Lua atomic compare-and-delete |

**Mandatory**: business code **never injects `RedisTemplate` directly** — always go through `RedisService`. If a method is missing, add it there; do not bypass.

### 4.6 `RedisDistributedLock` — distributed lock

**Location**: `component/redis/RedisDistributedLock.java`

| Method | Purpose |
|---|---|
| `tryLock(key, lockTtl)` | single lock attempt; returns the token or null immediately |
| `lock(key, lockTtl, waitTime)` | spin-wait lock; null on timeout |
| `unlock(key, token)` | Lua atomic release (delete only when the token matches) |

**Mandatory**: for distributed mutual exclusion (login counting, stock deduction), inject this Bean — **never** roll your own `setIfAbsent` + `delete` (risk of deleting someone else's lock).

### 4.7 `AbstractCacheEngine` + `ICacheable` — cache template

**Location**: `component/redis/AbstractCacheEngine.java`

| Method | Description |
|---|---|
| `cache(T object)` | serialize and write to Redis |
| `getCachedById(ID id)` | read cache; throws `CacheMissedException` on miss |
| `getAndDeleteCacheById(id)` | read and delete (one-time code scenarios) |
| `getKeyPrefix()` | **subclass implements**: key prefix |
| `getId(T object)` | **subclass implements**: extract ID from object |
| `deserializeCachedObject(json)` | **subclass implements**: deserialization |

**Mandatory**: new caches always extend `AbstractCacheEngine`; the Cache-Aside "check cache → miss → query DB → backfill" flow lives in the Service layer (see `UserService.getUserById`).

### 4.8 `ApiResponse` — unified response body

**Location**: `common/dto/ApiResponse.java`

```java
ApiResponse.ok(data)                    // { success:true, message:"OK", data }
ApiResponse.ok("custom message", data)
ApiResponse.error("error description")  // { success:false, message, data:null }
```

**Mandatory**: all endpoint responses use `ApiResponse` (except special cases like file upload). `AuthController` currently mixes in `Map.of(...)`; new code must standardize on `ApiResponse`.

### 4.9 Exception hierarchy + `GlobalExceptionHandler`

**Location**: `common/exceptions/` + `GlobalExceptionHandler.java`

| Exception | Parent | HTTP status | Purpose |
|---|---|---|---|
| `ApiException` | RuntimeException | custom (passed in the constructor) | generic business exception |
| `LoginFailedException` | ApiException | 400 / 423 | login failure (with remaining attempts / lock duration) |
| `UnauthorizedException` | ApiException | — | unauthorized |
| `UserNotFoundException` | RuntimeException | 400 | user not found |
| `EmailNotFoundException` | RuntimeException | 400 | email not found |
| `PasswordIncorrectException` | RuntimeException | — | wrong password |
| `EmailBindingDeliveryException` | RuntimeException | — | mail delivery failure |
| `CacheException` | RuntimeException | — | cache write failure |
| `CacheMissedException` | RuntimeException | — | cache miss (control flow, not an error) |

**Mandatory**:
- Business errors throw `ApiException` or subclasses; **do not** `try-catch` in Controllers and manually `return ResponseEntity.status(...)`.
- `GlobalExceptionHandler` already handles `SecurityException`→401, `ApiException`→its status code, `IllegalArgumentException`→400, validation exceptions→400. **Do not** write your own `@ExceptionHandler`.

### 4.10 `PasswordEncoder` — password hashing

**Location**: `common/config/security/SecurityConfig.java` (`BCryptPasswordEncoder` Bean)

**Mandatory**: password hashing/comparison always injects `PasswordEncoder` — **never** `MessageDigest` or plaintext.

---

## 5. Mandatory development conventions

### 5.1 Packages & naming

| Rule | Notes |
|---|---|
| Controllers in `api/<domain>/` | e.g. `api/user/`, future `api/career/` |
| Services in `module/<domain>/service/` | interfaces in `component/abstracts/` |
| Repositories in `module/<domain>/repository/` | centrally managed |
| Cache classes in `component/caching/` | extend `AbstractCacheEngine` |
| Entities in `module/<domain>/entity/<domain>/` | |
| DTOs in `common/dto/`, request DTOs in `common/dto/request/` | |
| Exceptions in `common/exceptions/` | extend `ApiException` or `RuntimeException` |
| Config classes in `common/config/` | |

### 5.2 Adding a login method (mandatory flow)

1. Create `component/login/XxxStrategy.java` extending `BaseLoginStrategy`
2. Implement `getType()` (e.g. returning `"SMS_CODE"`), `doAuthenticate()`, `extractIdentityKey()`
3. To disable failure counting, override `needAttemptTracking()` to return `false`
4. Register `@Bean("SMS_CODE")` in `common/config/login/LoginStrategyConfig.java`
5. **Do not modify** `AuthController.login()`, `LoginStrategyFactory`, `BaseLoginStrategy`

### 5.3 Adding a cache (mandatory flow)

1. Create `component/caching/XxxCache.java` extending `AbstractCacheEngine<Entity, IDType>`
2. Implement `getKeyPrefix()`, `getId()`, `deserializeCachedObject()`
3. Use the Cache-Aside pattern in the Service (`getCachedById` first, catch `CacheMissedException`, query the DB, then `cache`)

### 5.4 Adding a protected endpoint (mandatory)

1. First line of the controller method calls `SecurityUtil.requireAuthentication()` or `SecurityUtil.getCurrentUserId()`
2. Current-user info comes from `SecurityUtil` — **never** from request params/cookies

### 5.5 Responses & exceptions

- Success: `return ResponseEntity.ok(ApiResponse.ok(data))`
- Business error: `throw new ApiException(HttpStatus.XXX, "message")`
- **Never** return `null`, empty `Map` or bare strings as error responses in Controllers

### 5.6 Dependency injection

- Always **constructor injection** (see existing Controllers/Services); no field injection (`@Autowired` on fields)
- Field injection inside `BaseLoginStrategy` is a historical leftover — do not copy it

### 5.7 Logging

- Always Lombok `@Slf4j`, **never** `System.out.println`
- Exception logs use `log.error("...", e)` (with stack trace), not `log.error(e.getMessage())`

---

## 6. Prohibitions (Anti-Pattern list)

> The following will be rejected in code review.

1. **No reinventing the wheel**: never hand-write JWT issuing/parsing, Redis operations, distributed locks, ID generation, password hashing or cache templates. Use the components from chapter 4.
2. **No bypassing layers**: Controllers never touch Repository / RedisTemplate directly; Services never return `HttpServletResponse` or touch HTTP headers.
3. **No business logic in Controllers**: Controllers only do "receive params → call Service → wrap response".
4. **No hardcoded config**: secrets, timeouts, URLs go through `application.yml` + `@Value`.
5. **No swallowed exceptions**: on catch, either re-throw a business exception or `log.error` and degrade — **never** an empty catch.
6. **No bare Map responses**: use `ApiResponse` or a proper DTO.
7. **`common` must not depend on `entity`/`component`**: `common` is the bottom layer — depended on, never depending.
8. **No direct `SecurityContextHolder` access**: use `SecurityUtil`.

---

## 7. Iteration 1 known TODOs / risks

> Non-blocking, but watch out during development.

| Item | Description |
|---|---|
| `anyRequest().permitAll()` in `SecurityConfig` | all endpoints currently pass; auth relies on Controllers calling `SecurityUtil.requireAuthentication()`. Needs tightening to per-path auth later. |
| `JwtUtil` depends on the `User` entity | `common` reversely depends on `entity` — historical leftover. Can be decoupled later by passing `userId + username` instead. |
| `Snowflake`'s `@Value` on static fields | Spring cannot inject static fields; `datacenterId`/`workerId` are effectively the default 0. Must be fixed before multi-instance deployment (make them non-static or use `@PostConstruct`). |
| Argument order of `passwordEncoder.matches` in `UserService.loginViaEmailPwd` | currently `matches(hash, rawPassword)`; the standard BCrypt signature is `matches(rawPassword, hash)` — verify whether it is reversed. |
| `UserCache.setUserEmailKey` hardcodes the `emailPrefix` field in the key | inconsistent with `getKeyPrefix() + email` in `getUserByEmail`, which can break email cache lookups. |
| `AuthController` response format is inconsistent | login/register return `Map.of(...)` instead of `ApiResponse`. |
---

## 8. Quick integration checklist

Before developing a new feature, confirm:

- [ ] Does chapter 4 already provide the capability I need? If yes, inject and reuse.
- [ ] Does my code respect the layering (Controller → Service → Repository)?
- [ ] Do protected endpoints call `SecurityUtil.requireAuthentication()`?
- [ ] Do responses use `ApiResponse`? Do errors throw `ApiException` subclasses?
- [ ] Did I avoid injecting `RedisTemplate` directly / touching `SecurityContextHolder` / hand-writing JWT?
- [ ] Do new entity IDs use `Snowflake.nextId()`?

---
---
# AmiLingo Platform · Iteration 1 Supplement (1) (lang module & AI gateway)

> Version: Iteration 1 · 2026-09-13 supplement
> Owner: QianLi071
> Readers: all backend developers (especially future owners of the lang / AI tracks)
> Purpose: as an addendum to Iteration 1, define the unified abstraction and usage of the **AI capability gateway `infra/ai`**; land the **lang language-learning module skeleton** and the first integration-ready **AI writing-grading chain**; clarify each layer's responsibilities in the lang module, how it reuses Iteration 1's shared infrastructure, and known deviations/TODOs.
> Note: the "business domain placeholders (iteration 2+)" status of `lang/` and `infra/ai` in §1.3 above is superseded by this supplement — both started landing within Iteration 1.

---

## 9. Iteration 1 supplement scope & business chains (lang / AI)

### 9.1 Deliverables

| Deliverable | Status |
|---|---|
| `infra/ai/AiGateway`: unified AI capability interface (chat / forced JSON / embedding / similarity) | ✅ done |
| `infra/ai/NoopAiGateway`: stub implementation keeping the Spring context bootable | ✅ done |
| `module/lang` layered skeleton: controller / service / repository / entity / dto / enums / planner / ai / job | ✅ done (mostly placeholders) |
| AI writing-grading chain: `WritingScorer` + `WritingPrompt` + `WritingGradeRequest/Response` | ✅ done (not callable until a real model is wired in) |
| `planner/PlanGenerator`: AI scheduling engine design draft (Javadoc five steps) | 🔄 in progress (design only, no implementation) |
| REST endpoints, JPA materialization, speaking grading, weakness analysis | 📋 to do |

### 9.2 Business chain: AI writing grading (the only chain with real logic this iteration)

```
client
  │  POST (writing submission endpoint, PracticeController — 📋 not yet implemented)
  ▼
module/lang/controller/PracticeController        ← placeholder: only receives params, no business logic
  │
  ▼
module/lang/service/WritingService               ← placeholder: future orchestration (read target score/history trend, write records, grant pet XP)
  │
  ▼
module/lang/ai/WritingScorer.score(WritingGradeRequest)
  │  ① read WritingPrompt.SYSTEM (examiner role setup)
  │  ② WritingPrompt.USER_TEMPLATE.formatted(
  │        targetTotal, targetParts, "N/A"(history trend hard-coded for now), prompt, essay)
  ▼
infra/ai/AiGateway.chatJson(system, user, WritingGradeResponse.class)
  │  ③ force the model to output the JSON schema, deserialize directly into WritingGradeResponse
  ▼
current implementation: NoopAiGateway → throws UnsupportedOperationException (no real model yet)
target implementation: returns WritingGradeResponse(overall, breakDown, feedback, nextActions)
```

**Integration notes**:
- The entry Controller and Service are currently empty classes; the chain can only be invoked directly from `WritingScorer.score()` (unit test / temporary main), and it will throw at `NoopAiGateway` at runtime — that is expected.
- Wiring in a real model: **add one new `AiGateway` implementation class**; `WritingScorer` needs no changes (see 11.3 on the dual-Bean caveat).
- Later, `WritingService` must also: write `learning_records` after grading (zone=lang), call `PetUtil.calcExp(score, duration)` to grant pet XP — **never do this inside the Scorer**.

### 9.3 Planned chain: AI scheduling engine (planner)

`PlanGenerator`'s Javadoc has frozen a five-step design that future implementers must follow exactly — no parallel design:

```
PlanResult generate(PlanInput input)
  Step 1  quotaCalculator.calc(input)                      total task quota from stage model + gap tier
  Step 2  slotExtractor.extract(userId, examDate)          extract time slots from the timetable, filter out < 30 minutes
  Step 3  taskAllocator.allocate(quota, slots, weak)       greedy allocation: diagnostic > reinforcement > sprint, weak subjects first
  Step 4  continuityRule.adjust(tasks)                     continuity rule: no same subject 3 days in a row
  Step 5  aiGateway.chat(PLAN_NARRATOR_PROMPT, context)    AI generates the weekly goal narration
```

The dependent types (`PlanInput`/`PlanResult`/`WeeklyQuota`/`TimeSlot`/`StudyTask`, quotaCalculator, slotExtractor) **do not exist yet**; create them inside the planner package when implementing. AI calls must go through `AiGateway` — no self-built HTTP clients.

---

## 10. lang module structure & responsibilities

```
module/lang/
├── controller/     # REST endpoints (note: per §5.1 these must eventually move to api/lang/, see 11.1)
│   ├── ScheduleController.java   # study timetable / time blocks
│   ├── GoalController.java       # exam goals, target scores
│   ├── PlannerController.java    # AI scheduling plans
│   └── PracticeController.java   # quiz/writing/speaking practice submission (writing grading entry)
├── service/        # business orchestration
│   ├── ScheduleService / GoalService / PlannerService / WritingService
├── repository/     # data access (currently empty interfaces; extend JpaRepository when landing)
│   ├── ScheduleBlockRepository / ScoreTargetRepository / PracticeAttemptRepository
├── entity/         # DB entities (currently empty classes; add @Entity when landing, IDs via Snowflake)
│   ├── ScheduleBlock / ExamGoal / ScoreTarget / PracticeQuestion / PracticeAttempt
├── dto/
│   ├── request/WritingGradeRequest.java    # record, see 10.2
│   └── response/WritingGradeResponse.java  # record, see 10.2
├── enums/
│   ├── ExamType.java   # empty enum, to be filled: IELTS / TOEFL / GMAT
│   └── Section.java    # empty enum, to be filled: listening/reading/writing/speaking sections
├── planner/        # AI scheduling engine sub-package (§9.3)
│   ├── PlanGenerator (five-step design draft) / StageModel / TaskAllocator / ContinuityRule
├── ai/             # lang-specific AI orchestration (not infrastructure; infrastructure is only infra/ai/AiGateway)
│   ├── WritingScorer.java       # ✅ implemented
│   ├── SpeakingScorer.java      # 📋 placeholder, modeled on WritingScorer
│   ├── WeaknessAnalyzer.java    # 📋 placeholder, analyzes weak sections from PracticeAttempt records
│   ├── PlanNarrator.java        # 📋 placeholder, scheduling narration (pairs with planner Step 5)
│   └── prompt/
│       ├── WritingPrompt.java   # ✅ IELTS TR/CC/LR/GRA grading prompt
│       └── SpeakingPrompt.java  # 📋 placeholder
└── job/            # scheduled jobs
    ├── TimelineJob.java         # 📋 study-timeline related
    └── SeatReminderJob.java     # 📋 exam-seat reminders
```

### 10.1 `infra/ai/AiGateway` — unified AI entry point (shared by all; no side clients)

**Location**: `infra/ai/AiGateway.java`

| Method | Purpose | Typical callers |
|---|---|---|
| `String chat(String systemPrompt, String userPrompt)` | general chat, returns plain text | PlanNarrator, feedback polishing |
| `<T> T chatJson(String systemPrompt, String userPrompt, Class<T> responseType)` | forced JSON output with deserialization | WritingScorer, SpeakingScorer, WeaknessAnalyzer |
| `List<float[]> embed(List<String> texts)` | vector embedding (model-essay retrieval, paraphrasing) | future lang retrieval features |
| `double similarity(float[] a, float[] b)` | cosine similarity | pairing with embed for matching |

**Mandatory**:
- Every LLM / embedding call injects `AiGateway`; **building** OkHttp/RestClient direct connections to model vendors **in lang or any other module is forbidden**.
- Prompt text lives in each module's own `ai/prompt/` package as `public static final String` constants (text blocks) — **not** scattered inside method bodies.
- For structured output always use `chatJson` + record DTOs; no manual `ObjectMapper.readTree` parsing.

**Location**: `infra/ai/NoopAiGateway.java` (`@Component`): all 4 methods throw `UnsupportedOperationException("...not yet implemented")`; its purpose is keeping the Spring context and compilation green before a real model arrives.

### 10.2 Writing grading DTOs (Java records)

| Type | Fields |
|---|---|
| `WritingGradeRequest` | `String examType` (IELTS/TOEFL/GMAT), `String prompt` (topic), `String essay`, `Double targetTotal` (target total score), `Map<String,Double> targetParts` (per-section target scores) |
| `WritingGradeResponse` | `Double overall`, `Map<String,Integer> breakDown` (TR/CC/LR/GRA sub-scores), `String feedback` (≤200-char Chinese advice), `List<String> nextActions` (next actions, ≤15 chars each) |

`WritingPrompt.USER_TEMPLATE` fixes the model's JSON output schema: `overall`, `breakdown`, `feedback`, `next_actions`, constraining sub-scores to 0-9 integers and forbidding disclaimer boilerplate.

---

## 11. Alignment with Iteration 1 conventions (conflict prevention · key)

The lang skeleton came first; when implementing, it **must** align with Iteration 1's mandatory conventions:

1. **Package path deviation (known, to migrate)**: Controllers are currently in `module/lang/controller/`, DTOs in `module/lang/dto/`. Per §5.1:
   - Controllers finally belong in `api/lang/` (e.g. `api/lang/PracticeController.java`);
   - shared request/response DTOs go in `common/dto/`; lang-internal DTOs may stay in the module, but cross-module ones (like grading results) should move up.
   - Migration moves package paths only, never class names, to avoid breaking others' references.
2. **Controller trio**: `@RequireAuth` for login checks (or first-line `SecurityUtil.requireAuthentication()`), `@RateLimit` on submission endpoints that need it, responses always `ApiResponse.ok(...)` — bare Maps forbidden.
3. **Service conventions**: live in `module/lang/service/`, interfaces in `component/abstracts/` (e.g. `IWritingService`), constructor injection; `WritingScorer` is an AI orchestration component and never touches HTTP/persistence.
4. **Entities & repositories**: entities get `@Entity`, primary keys via `Snowflake.nextId()`; repositories extend `JpaRepository<Entity, Long>` in `module/lang/repository/` (the existing empty interfaces just `extends JpaRepository`).
5. **Learning records & pet XP**: after every graded practice, write `learning_records` (zone=`lang`); XP always via `PetUtil.calcExp(score, duration)` — **inventing** your own XP formula **is forbidden**.
6. **Enums**: once `ExamType`/`Section` get values, entity fields should prefer enums over strings; `WritingGradeRequest.examType` should also become an enum later.

### 11.3 AI integration notes

- Once the real implementation goes live, use `@Primary` or `@ConditionalOnMissingBean` so `NoopAiGateway` automatically steps aside, avoiding two `AiGateway` beans and injection conflicts.
- Model keys, base-urls and timeouts go through `application.yml` placeholders + environment variables (same as DATABASE_PASSWORD etc.) — **no hardcoding**.
- When the real model is unavailable, degrade by throwing `ApiException` (503 semantics) handled uniformly by `GlobalExceptionHandler`; never swallow exceptions and return empty scores.

---

## 12. Known risks / TODOs of the supplement

| # | Item | Description | Suggestion |
|---|---|---|---|
| 1 | 🔴 JSON field-name mismatch | the prompt outputs `breakdown` / `next_actions`, the record fields are `breakDown` / `nextActions`; direct `chatJson` deserialization yields null | before wiring a real model, add `@JsonProperty("breakdown")` / `@JsonProperty("next_actions")` to the DTO or unify the names |
| 2 | 🔴 AI not connected | `NoopAiGateway` throws on all methods; calling `WritingScorer.score()` always fails at runtime | open the endpoint only after a real `AiGateway` implementation + config exist |
| 3 | 🟠 Empty enums | `ExamType`, `Section` have no values; string comparisons won't compile | fill in IELTS/TOEFL/GMAT and the four sections soon |
| 4 | 🟠 Package path deviation | Controllers/DTOs still inside module, inconsistent with §5.1 | migrate to `api/lang/`, `common/dto/` before implementing endpoints |
| 5 | 🟠 Planner dependencies missing | the 5+ types/components `PlanGenerator` references don't exist | create them inside the planner package per §9.3; do not scatter them into service |
| 6 | 🟡 Hard-coded history trend | the "recent 3 writing trend" in `WritingScorer` is fixed `"N/A"` | WritingService should aggregate it from PracticeAttempt records and pass it in |
| 7 | 🟡 Repositories/entities not JPA-ized | empty interfaces/classes produce no table schema | add annotations and inheritance when the first endpoint lands |
| 8 | 🟡 No tests | only the context-load test exists | add WritingScorer unit tests (mock AiGateway, verify the 5 template placeholders' order) and NoopAiGateway behavior tests |

---

## 13. Supplement (1) task board (icons in docs/util/scrum.md)

| Task | Owner | Status |
|---|---|---|
| AiGateway interface + NoopAiGateway stub | QianLi071 | ✅ done |
| lang module layered skeleton (9 sub-packages) | QianLi071 | ✅ done |
| WritingScorer + WritingPrompt + grading DTOs | QianLi071 | ✅ done |
| Grading DTO field-name alignment (@JsonProperty) | QianLi071 | 📋 to do 🔥 |
| PlanGenerator scheduling engine implementation | QianLi071 | 🔄 in progress |
| PracticeController + WritingService (first integration-ready endpoint) | QianLi071 | 📋 to do 🔥 |
| Entity JPA-ization + Repository extends JpaRepository | QianLi071 | 📋 to do |
| Controller/DTO package migration to align with §5.1 | QianLi071 | 📋 to do |
| SpeakingScorer / SpeakingPrompt | (unclaimed) | 📋 to do |
| WeaknessAnalyzer / PlanNarrator | (unclaimed) | 📋 to do |
| TimelineJob / SeatReminderJob | (unclaimed) | 📋 to do |
| Real AiGateway implementation (model integration) | (unclaimed) | 📋 to do |

---
# AmiLingo Platform · Iteration 1 Supplement (2) (Python AI service landing & real frontend integration)

> Version: Iteration 1 · 2026-09-20 supplement (2)
> Owner: QianLi071
> Readers: all backend / frontend developers (especially AI-chain and lang-track owners)
> Purpose: record how AI writing grading went from a Noop stub to a **real local-LLM chain**: the FastAPI routing layer, the prompt single source of truth, the unified response contract, the Java-side HTTP bridge, multimodal image grading, and the IELTS frontend demo's real-AI integration with offline degradation conventions.
> Relation to supplement (1): the "real model not connected" status descriptions in §9-13 are superseded by this doc; for the closure/carry-over of §12 risks #1/#2 see chapter 20; §9.1 deliverable status is governed by chapter 14. Full frontend request/response examples live in the standalone doc [writing-frontend-api.md](writing-frontend-api.md).

---

## 14. Supplement (2) scope & overall architecture

### 14.1 Deliverables

| Deliverable | Status |
|---|---|
| FastAPI routing layer: `POST /api/v1/writing/grade`, `POST /api/v1/writing/grade-image`, `GET /api/v1/writing/health` | ✅ done (frontend↔Python verified end-to-end) |
| Pydantic v2 request/response schemas (incl. generic `ApiResponse[T]`, 23-field `WritingGradeResponse`) | ✅ done |
| Prompt single source of truth `prompts/registry.py`, dispatching by `exam_type` (CET4/CET6/IELTS_A/IELTS_G) | ✅ done |
| AI client migrated from Ollama to llama.cpp (GGUF): `LlamaClient` supports text/multimodal chat, embed, health | ✅ done |
| Startup scripts: `start_llama.bat` (8081, auto-attaches mmproj when detected), `start_embed.bat` (8082) | ✅ done |
| Java `PythonAiGateway` (`@Primary`, HTTP bridge to FastAPI) + `WritingScorer` sending exam_type/topic/content/level | ✅ done (🔴 Java↔Python unwrapping pending, see chapter 20 #1) |
| IELTS frontend practice page: text grading with real AI, mock fallback, "（离线模拟）" tag | ✅ done |
| IELTS onboarding assessment: `Assessment.scoreWritingRemote` + 1-3 min loading notice | ✅ done |
| Image essay recognition + grading chain (multimodal mmproj, single inference for recognized text + grade) | 🔄 in progress (code done, mmproj end-to-end acceptance pending) |
| Frontend API doc `docs/writing-frontend-api.md` | ✅ done |
| PracticeController / WritingService REST-ification, planner, speaking grading, weakness analysis | 📋 to do (follows the §13 board) |

### 14.2 Process topology & directory structure

```
Browser IELTS demo (localhost:8080 static)
    │  fetch (CORS allows 8080/5173/3000/127.0.0.1:8080/null)
    ▼
FastAPI gateway 0.0.0.0:8000 (main.py)
    │  writing_service pipeline: basic checks → grading → sentence-level revision → model-essay retrieval
    ├─► chat llama-server 127.0.0.1:8081 (Gemma q4_0 + optional mmproj, -c 8192)
    └─► embedding llama-server 127.0.0.1:8082 (Qwen3-Embedding-0.6B Q8_0)

Spring Boot main backend :8080
    └─ PythonAiGateway (@Primary, RestTemplate)
         └─ HTTP POST http://localhost:8000/api/v1/writing/grade
```

> Ports: the Java backend and the IELTS static demo both default to 8080; they never serve the frontend simultaneously — locally start one or the other per scenario. The Python side supports overrides via `.env` / environment variables (`LLM_BASE_URL`, `EMBEDDING_BASE_URL`, `LLAMA_TIMEOUT` default 300s).

```
src/main/python/OfflineAssistant/
├── main.py                       # FastAPI entry: CORS + registers writing/quiz/stats routes + GET /health
├── requirements.txt
├── backend/
│   ├── app/
│   │   ├── api/v1/writing.py     # the three writing endpoints; RuntimeError→503, other exceptions→500
│   │   ├── core/config.py        # CORS allowlist, BASE_DIR, GGUF paths, ports, timeouts
│   │   ├── prompts/
│   │   │   ├── registry.py       # get_grade_prompt / get_suggestion_prompt (only entry)
│   │   │   ├── writing_prompts.py# CET4/CET6 grading + sentence-level revision
│   │   │   └── ielts_prompts.py  # IELTS TR/CC/LR/GRA grading (incl. next_actions hard constraints)
│   │   ├── schemas/
│   │   │   ├── request.py        # WritingGradeRequest / WritingGradeImageRequest
│   │   │   └── response.py       # ApiResponse[T] generic + WritingGradeResponse
│   │   └── services/
│   │       ├── ai_client.py      # LlamaClient + singletons ai_client(8081), embed_client(8082)
│   │       ├── embedding_service.py
│   │       └── writing_service.py# grading pipeline (singleton writing_service)
│   ├── scripts/
│   │   ├── start_llama.bat       # 8081; appends --mmproj if present, warns only if missing
│   │   └── start_embed.bat       # 8082
│   └── data/                     # SQLite / vector cache (not committed)
├── frontend/IELTS/               # pure static demo (no npm/build tooling)
│   ├── index.html
│   └── js/api.js  data.js  assessment.js  onboarding.js  app.js ...
├── models/                       # 3 GGUFs (not committed)
└── llama.cpp/                    # llama.cpp source & build artifacts (not committed)
```

---

## 15. Core business chains

### 15.1 Chain 4: text essay grading (frontend → FastAPI → chat model)

```
IELTS practice page (app.js renderWriting)
  │  scoreWritingRemote(essay, topic)
  │    → window.AmiAPI.callWritingGrade({content, topic, examType:'IELTS_A', level:'Academic'})
  ▼
POST http://localhost:8000/api/v1/writing/grade          # api/v1/writing.py
  │  Pydantic validation WritingGradeRequest (exam_type is a 4-value Literal; invalid→422)
  ▼
writing_service.grade_essay(content, topic, level, exam_type)
  │  ① _basic_check()                 word count (CET4 120-180/CET6 150-200/IELTS 250-300) + template-phrase detection (no AI)
  │  ② _get_grade()                   registry.get_grade_prompt(exam_type).format(...)
  │       └─ ai_client.chat(format='json', max_tokens=2048) → strip markdown wrappers / regex fallback to extract JSON
  │  ③ _get_suggestions()             registry.get_suggestion_prompt(exam_type) → sentence-level revision
  │  ④ _find_similar_essays()         embedding_service.find_similar() → 8082 vector retrieval top2
  ▼
ApiResponse{success:true, message:'ok', data: WritingGradeResponse(23 fields)}
  │  llama-server unreachable: ai_client raises RuntimeError → route returns HTTP 503 {"detail": "AI 服务不可用: ..."}
  │  other exceptions: → HTTP 500; occasional model-JSON parse failure: the service degrades internally to empty scores, no 500
```

**Integration note**: local Gemma takes ~1-3 minutes per grading (168-194 seconds measured) — normal. The frontend must show loading and keep the submit button disabled while waiting.

### 15.2 Chain 5: image essay recognition + grading (multimodal, single inference)

```
app.js: hidden <input type="file"> triggered by a button
  │  FileReader.readAsDataURL(file) → strip the "data:image/xxx;base64," prefix
  │  imageType from file.type ('image/jpg' normalized to 'jpeg')
  ▼
AmiAPI.callWritingGradeImage({imageBase64, topic, examType, level, imageType})
  │  AbortController 10-minute timeout (600000ms)
  ▼
POST /api/v1/writing/grade-image
  │  route builds the data URL: f"data:image/{image_type};base64,{image_base64}"
  ▼
writing_service.grade_essay_image()
  │  builds multimodal messages: content = [ {type:'text'}, {type:'image_url', image_url:{url}} ]
  │  text instruction: verbatim transcription (no rewriting/translation) + grading by exam standard, JSON additionally outputs recognized_essay
  │  ai_client.chat(messages, format='json', max_tokens=3072)   ← single call
  ▼
response structure identical to /grade; except:
  · content = recognized_essay (frontend puts it in a <details open> "AI 识别出的原文（请核对）")
  · word_count / basic_issues recomputed from the recognized text
  · sentences=[], summary="", similar_essays=[] (image mode skips the second long inference)
```

Prerequisite: 8081 started with `--mmproj models\gemma-4-E2B-it-mmproj.gguf` (the script appends it only when the file exists; otherwise text-only with a warning); without it, image requests fail on the model side and return 503/500, and the frontend falls back to mock. While grading, hide `#word-count`; restore it in `finally`.

### 15.3 Chain 6: Java main backend → Python (PythonAiGateway)

```
WritingScorer.score(WritingGradeRequest record)
  │  builds the payload: exam_type (default CET4) / topic / content / level (mapLevel mapping)
  │  objectMapper.writeValueAsString(payload)
  ▼
aiGateway.chatJson(PythonAiGateway.ROUTE_WRITING_GRADE /* "writing_grade" */, json, WritingGradeResponse.class)
  │  injects whichever gateway is @Primary (PythonAiGateway; NoopAiGateway steps aside)
  ▼
PythonAiGateway.gradeWriting()
  │  RestTemplate.postForObject(pythonBaseUrl + "/api/v1/writing/grade")
  │  config key ai.python.base-url (application.yml, default http://localhost:8000, overridable via AI_PYTHON_BASE_URL)
  ▼
objectMapper.readValue(responseJson, WritingGradeResponse.class)
```

- **systemPrompt is used as the routing key**: only `"writing_grade"` routes to Python; unknown keys and the `chat`/`embed`/`similarity` methods all throw `UnsupportedOperationException` (generic chat/vector endpoints to be added later).
- **The Java side holds no prompt text**: `WritingPrompt` is `@Deprecated`; the prompt single source of truth is the Python `registry`.
- 🔴 This chain **has not been verified end-to-end yet**; cause and fix in chapter 20 #1 (ApiResponse not unwrapped + snake/camel naming unmapped).

### 15.4 Degradation chain: mock fallback when Python is down (mandatory, no blank screens)

```
AmiAPI call throws (network error / !resp.ok / json.success=false / 503 / timeout)
  ▼
Practice page app.js: catch → fall back to the original mockWritingScore(), result area gets a grey "（离线模拟）" tag
onboarding assessment.js: Assessment.scoreWritingRemote() catch → fall back to the original scoreWriting() mock
  │
  ├─ button state restoration must go in finally (buttons never stay disabled after an exception)
  ├─ grading failure messages shown in red
  └─ the existing mocks of speaking/listening/reading stay untouched
```

---

## 16. Python-side key modules & integration checklist

| File / singleton | Responsibility | Integration / extension conventions |
|---|---|---|
| `main.py` | FastAPI app, CORS, route prefix `/api/v1` | after creating a new router under v1, `include_router` it here |
| `api/v1/writing.py` | grade / grade-image / health | business errors via `HTTPException`; `RuntimeError` semantics fixed as 503 |
| `schemas/request.py` | `WritingGradeRequest` (level default "四级"/exam_type default CET4), `WritingGradeImageRequest` (level default Academic/exam_type default IELTS_A/image_type default jpeg) | new exam types: extend the `Literal` first, then register the prompt |
| `schemas/response.py` | `ApiResponse[T]` (success/message/data), `WritingGradeResponse` (23 mandatory fields, no defaults) | frontend contract — **adding fields is fine; deleting/renaming fields requires syncing the frontend api.js and writing-frontend-api.md** |
| `services/writing_service.py` (singleton `writing_service`) | four-step pipeline, JSON-extraction fallback, band determination, word-count/template rules, single multimodal image call | business orchestration lives only here; the `_extract_json` static method is reusable |
| `services/ai_client.py` (singletons `ai_client` 8081, `embed_client` 8082) | llama-server HTTP client: chat with optional multimodal params, embed, health/think/find_similar | all model HTTP calls go through it, **no side clients**; optional params must not break existing text calls |
| `services/embedding_service.py` | vectorization + similar-essay retrieval | 8082 being down must not break the main grading chain |
| `prompts/registry.py` | the `GRADE_PROMPTS` / `SUGGESTION_PROMPTS` tables + getters | new exam type: write `xxx_prompts.py` + one registry line, zero business-code changes |
| `core/config.py` (singleton `settings`) | CORS allowlist, BASE_DIR, GGUF paths, ports, `LLAMA_TIMEOUT=300` | the CORS allowlist is a hard constraint: 5173/3000/8080/127.0.0.1:8080/`null` |

**IELTS prompt hard constraints** (`ielts_prompts.IELTS_GRADE_PROMPT`): the output JSON top level must contain `next_actions` — exactly 3 items, ≤20 Chinese characters each, actionable, each covering a different one of TR/CC/LR/GRA; both the service and the frontend must handle empty arrays.

---

## 17. Unified response contract (frontend-backend integration focus)

### 17.1 Envelope

All business endpoints: `{ "success": true, "message": "ok", "data": <T> }`.
HTTP-level errors bypass ApiResponse (FastAPI convention): 503/500 → `{"detail": "..."}`; body validation failure → 422 `{"detail": [{...}]}`. The frontend judges only by `resp.ok` + `json.success`, never by error-body structure.

### 17.2 data field groups (WritingGradeResponse)

| Group | Fields | Notes |
|---|---|---|
| Basics | `content` `topic` `level` `exam_type` `word_count` `basic_issues[]` | for the image endpoint content is the recognized text |
| Total score | `total_score` `overall` `band` `band_comment` `total_106` `total_score_percent` | `total_score` and `overall` are **always equal**, letting different clients pick either; IELTS 0-9, CET 0-15 |
| Diagnosis | `scores` `dimensions` `dimension_labels` `dimension_comments` `overall_comment` `feedback` `next_actions[]` | `scores` equals `dimensions`; `overall_comment` equals `feedback`; IELTS keys are TR/CC/LR/GRA, CET is 8-dimensional |
| Sentence-level | `sentences[]` `summary` | empty in image mode |
| Model essays | `similar_essays[]` | empty in image mode |
| Meta | `generated_at` | ISO timestamp string |

The dual-name fields (total_score/overall etc.) are intentional: one rendering codebase serves both campus CET and IELTS semantics — **deleting either group is forbidden**.

### 17.3 Frontend mapping (`frontend/IELTS/js/api.js`)

| Python response | Frontend normalized structure |
|---|---|
| `data.total_score` | `overall` (number) + `overallText` (1-decimal string) |
| `data.scores.TR/CC/LR/GRA` | `breakdown.TR/CC/LR/GRA` |
| `data.band` / `data.band_comment` | `band` / `bandComment` |
| `data.next_actions` / `data.dimension_comments` / `data.sentences` | `nextActions` / `dimensionComments` / `sentences` (all with `\|\| []/{}` fallbacks) |
| `data.content` (image) | `recognizedText` |
| — (appended) | `source: 'ai'`; mock results `_source: 'mock'` |

---

## 18. IELTS frontend demo integration conventions (regression prevention · key)

1. **Global object, not an ES module**: the API client stays in `js/api.js`, exposing `window.AmiAPI = { callWritingGrade, callWritingGradeImage, API_BASE }`; `index.html` must load it **before app.js** (currently api.js?v=2, app.js?v=3). No npm/webpack/vite — keep it runnable by double-click / static server.
2. **Don't change HTML structure or CSS**: the upload button reuses the existing `.btn` class; the file input stays hidden and is triggered by the button; the recognized text uses `<details open>` with the summary "AI 识别出的原文（请核对）".
3. **Timeouts**: image requests use a 10-minute AbortController; text endpoints rely on the browser default timeout but must show loading copy (onboarding copy: "AI 正在评分（调用本地大模型），约需 1-3 分钟，请耐心等待…", inline styles inside the existing template strings).
4. **Degradation & state**: any fetch failure falls back to the existing mock — never a blank screen; offline results get the grey "（离线模拟）" tag; error messages in red; button restoration in `finally`; hide `#word-count` during image grading and restore afterwards.
5. **Namespaces**: new functions in assessment.js are exported on the `Assessment` namespace (currently exported in the object at the file end) to avoid colliding with app.js's global `scoreWritingRemote`.
6. **Cache busting (a real pitfall)**: `python -m http.server` applies heuristic caching; after editing api.js / app.js you must bump the corresponding `?v=` in `index.html`, or the browser runs stale code.
7. **The mocks and Web Speech logic of the speaking / listening / reading modules stay untouched.**

---

## 19. Java-side integration updates (revisions to §10 / §11.3)

1. The container holds both `NoopAiGateway` (@Component stub) and `PythonAiGateway` (@Component + `@Primary`); injection points always get the Python implementation; when adding a second real implementation keep using `@Primary` or conditional annotations — do not delete the stub.
2. `WritingScorer.score()` no longer assembles prompt templates; it sends a 4-field payload (`exam_type`/`topic`/`content`/`level`); the target-score fields are not sent for now; `WritingPrompt` remains only as @Deprecated history.
3. Config: `application.yml` gains `ai.python.base-url` (`${AI_PYTHON_BASE_URL:http://localhost:8000}`) — env-var driven like the DB/Redis config; hardcoding forbidden.
4. When Python is unavailable the gateway wraps it into a thrown `RuntimeException`; once REST-ified, GlobalExceptionHandler should map it to 503 semantics (per §11.3 item 3) — do not swallow it and return empty scores.
5. PythonAiGateway reuses Spring's own Jackson (pom already has spring-boot-starter-json); **introducing a new HTTP client for this bridge is forbidden**.

---

## 20. Supplement (2) known risks / TODOs

| # | Item | Description | Suggestion |
|---|---|---|---|
| 1 | 🔴 Java↔Python response not unwrapped + naming unmapped | Python returns `{success,message,data:{snake_case}}`; the gateway reads it directly into the Java `WritingGradeResponse` (camelCase, no @JsonProperty) — every field would be null; §12 #1 remains open on the Java side | unwrap `data` with JsonNode first, then convert to the record with a SNAKE_CASE ObjectMapper; or add `@JsonProperty` to the record (total_106, basic_issues, etc., one by one) |
| 2 | 🟠 RestTemplate has no timeout config | a bare `new RestTemplate()` has no read timeout; threads may block indefinitely during 3-minute inferences | configure `SimpleClientHttpRequestFactory` (connect 5s / read ≥360s) or migrate to RestClient; timeouts feed the §19.4 degradation |
| 3 | 🟠 Multimodal code-only | mmproj acceptance testing is missing (test_vision.py is ready) | after restarting 8081 and confirming mmproj loaded, run `python -m backend.test_vision <image path>` + a browser end-to-end upload check |
| 4 | 🟠 Synchronous long requests | text 1-3 min, image 2-5 min, HTTP blocks synchronously; the frontend relies on loading states | task-ify later (submit → poll/SSE); not blocking for the demo |
| 5 | 🟡 Image mode lacks sentence-level/model essays | sentences/summary/similar_essays are fixed empty to avoid a second long inference | if needed after acceptance, chain another 8081/8082 call |
| 6 | 🟡 Occasional non-compliant grading JSON | the service already degrades to empty scores + empty next_actions, but "successful empty scores" can appear | the frontend should hint retry on all-zero scores; later bake the schema example into the prompt (partially done) |
| 7 | 🟡 Embedding dependency | without 8082, model-essay retrieval is unavailable (main grading unaffected) | the health endpoint exposes status; embedding failures must silently return an empty list inside embedding_service |
| 8 | ✅ Closure status of §12 #2 | "AI not connected" is closed for the **frontend↔Python** chain; the Java chain closes once this page's #1 is fixed | — |

---

## 21. Supplement (2) task board (icons in docs/util/scrum.md)

| Task | Owner | Status |
|---|---|---|
| FastAPI routing layer (grade / grade-image / health) + Pydantic schemas | QianLi071 | ✅ done |
| Prompt single source of truth registry + IELTS next_actions hard constraints | QianLi071 | ✅ done |
| llama.cpp migration (LlamaClient text/multimodal/embed) + startup scripts (conditional mmproj) | QianLi071 | ✅ done |
| Unified response contract (ApiResponse + 23 fields) and CORS allowlist | QianLi071 | ✅ done |
| Java PythonAiGateway (@Primary routing bridge) + WritingScorer payload change + yml config | QianLi071 | 🔄 in progress (end-to-end acceptance after #1 unwrapping fix) |
| IELTS practice page real-AI integration + mock fallback + offline tag | QianLi071 | ✅ done |
| onboarding assessment Assessment.scoreWritingRemote + loading copy | QianLi071 | ✅ done |
| Image upload recognition-grading frontend flow (FileReader / details review / word-count hide-restore) | QianLi071 | 🔄 in progress (pending mmproj testing) |
| Frontend API doc docs/writing-frontend-api.md | QianLi071 | ✅ done |
| Java-side ApiResponse.data unwrapping + snake_case mapping (chapter 20 #1) | QianLi071 | 📋 to do 🔥 |
| RestTemplate timeout / failure degradation config (chapter 20 #2) | QianLi071 | 📋 to do |
| Multimodal end-to-end acceptance (test_vision.py + browser) | QianLi071 | 📋 to do 🔥 |
| PracticeController + WritingService REST-ification (follows §13) | QianLi071 | 📋 to do 🔥 |
| PlanGenerator scheduling engine implementation (follows §13) | QianLi071 | 🔄 in progress |
| SpeakingScorer / WeaknessAnalyzer / PlanNarrator / scheduled jobs | (unclaimed) | 📋 to do |

---

*This document is updated continuously with iterations. If anything is unclear or the doc disagrees with the code, the code wins — then update this doc.*

---

## 22. Career job discovery module (2026-10-18)

### 22.1 Business chain

```text
Company public job pages
  → career_job_crawler.py low-frequency crawling and normalization
  → job-postings.crawled.json
  → JobPostingSeedLoader creates or refreshes by officialUrl
  → JobPostingRepository combined filtering
  → GET /api/v1/career/jobs
  → /career/ job list, details and the company's official application entry
```

### 22.2 Constraints

1. The region enum is fixed as `MAINLAND_CHINA`, `HONG_KONG`, `MACAO`; job types are fixed as `INTERNSHIP`, `FULL_TIME`, `GRADUATE_PROGRAM`.
2. `officialUrl` is the business identity across crawls. Duplicate links refresh content only, never re-insert.
3. Without an explicit deadline from the official site, `null` must be stored — guessing is forbidden.
4. The platform only organizes information and links to company sites; it does not collect résumés or auto-submit applications.
5. When adding a data source, first add offline sample tests for its parser, then do low-frequency online verification.

### 22.3 Task status

| Task | Owner | Status |
|---|---|---|
| Mainland / Hong Kong / Macao job entities and filtering endpoints | Yolanda9085 | ✅ done |
| Low-frequency crawling of public job pages into unified JSON | Yolanda9085 | ✅ done |
| Database sync keyed by official links | Yolanda9085 | ✅ done |
| Job list, filtering, details and official-entry demo pages | Yolanda9085 | ✅ done |
| Transparent-rule job risk checker with verification checklist | Yolanda9085 | ✅ done |
| Explainable job match analysis (major, skills, experience, preferences) | Yolanda9085 | ✅ done |
| Browser-local job-hunt profile with application-field copy board | Yolanda9085 | ✅ done |
| Lightweight local application progress (save, manual add, status and notes) | Yolanda9085 | ✅ done |
| Explainable multi-dimension weighted offer comparison | Yolanda9085 | ✅ done |
| Application and signing deadline center | Yolanda9085 | ✅ done |
| Original interview practice, self-review and retrospectives | Yolanda9085 | ✅ done |
| Original written-test scenario questions with transparent criteria and weakness tracking | Yolanda9085 | ✅ done |
| Job data structure audit and explicit-deadline expiry handling | Yolanda9085 | ✅ done |
| Official job-link availability report | Yolanda9085 | ✅ done |
| Job data update-time display | Yolanda9085 | ✅ done |
| Extensible job-source registry and per-source crawling | Yolanda9085 | ✅ done |
| Expanding company official data sources | Yolanda9085 | ✅ done |

### 22.4 Explainable job-matching conventions

```text
Job details + the student's self-entered major/skills/experience/preferences
  → POST /api/v1/career/jobs/{jobId}/fit-assessments
  → JobFitAssessmentService computes item by item, keeping explanations
  → match evidence + items to verify + next-step preparation advice
```

1. The reference score organizes information; it must not be interpreted as a hiring probability, nor directly output "must apply" / "should not apply".
2. When the job summary is insufficient, the result must be marked `LIMITED` and the frontend must prompt the user to paste the full official job description.
3. Major and skills are text associations only; a non-match does not mean the student is unqualified — it must go to "to verify".
4. The model or rules must never fabricate student experience. All match evidence must come from user-entered content or the current job text.
5. Java Snowflake IDs are always transmitted as strings; the frontend must never convert them to `Number`.

### 22.5 Browser-local job-hunt profile conventions

1. `profile-store.js` allows only predefined ordinary job-hunt fields into `localStorage`; unknown fields are dropped.
2. Saving ID/passport numbers, bank cards, verification codes, passwords and ID documents is forbidden; later development must not expand this boundary unilaterally.
3. The copy board only responds to deliberate user clicks; auto-reading third-party recruiting pages, auto-filling or auto-submitting is forbidden.
4. The storage format is versioned; the current key is `amilingo.career.profile.v1`; structural upgrades must add a new version and a migration strategy.
5. The page must keep a clear-data entry and a prominent "stored only in this browser" notice.

### 22.6 Lightweight application-progress conventions

1. Application records default to browser-local `amilingo.career.applications.v1`, with no login or backend personal-data tables.
2. Adding from the job list deduplicates by `sourceJobId`; refreshing the job snapshot must preserve user progress, application dates and notes.
3. Supported statuses are fixed as `SAVED`, `APPLIED`, `WRITTEN_TEST`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`.
4. Only HTTPS official links are accepted; the page must never auto-submit, guess company processing status, or claim to have applied on the user's behalf.
5. This feature is a basic aid, not the career module's headline innovation; the core display remains job discovery, risk verification and explainable matching.

### 22.7 Offer-compare conventions

1. Six fixed dimensions: role fit, growth, pay & benefits, location & commute, work-life, stability; weights 0-5, scores 1-5.
2. The reference score is the weighted 100-scale result over scored dimensions; unscored or zero-weight dimensions must not enter the denominator.
3. Salary currencies, bonuses, taxes and benefit definitions are never auto-converted by the system; the user must verify the facts before scoring.
4. The page may only show rankings under the user's preferences, never "the best offer" wording, and never decides signing on the user's behalf.
5. Offers and scores are stored in `amilingo.career.offers.v1`, keeping at most 10; they can be imported from local application records with status `OFFER`.

### 22.8 Deadline-center conventions

1. The deadline center only aggregates user-entered application and signing deadlines; it never guesses company timing and stores no extra copies.
2. Calendar-day differences use UTC date parts, avoiding browser-timezone offsets.
3. Categories are fixed as `OVERDUE`, `TODAY`, `URGENT` (within 7 days), `UPCOMING` (within 30 days), `LATER`.
4. The current implementation shows reminders only while the page is open; it does not request browser-notification permissions and does not claim background reminders.

---

## 23. Campus exploration module (2026-10-18)

### 23.1 Current scope

1. The first release uses IEEE-MUST as the verifiable example, showing five exploration tracks: math competitions & modeling, algorithms, hardware, medical tech and fintech.
2. Users get an explainable ranking by interest, goal, time commitment and participation mode — or can ignore the ranking and browse all tracks freely.
3. Activity information sources the club's annual plan; tentative dates must be clearly marked, with a reminder that official notices prevail.
4. Users can favorite tracks and activities, and record participation processes, outcomes, skills and reflections locally in the browser.
5. Résumé material is a draft assembled only from user-entered facts; no fabricated achievements, no direct publishing to a résumé.

### 23.2 Recommendation boundaries

1. The recommendation score only narrows the exploration scope; it does not judge ability, admission odds, further-study outcomes or career potential.
2. "Exploring out of pure interest" is a complete goal in itself; club participation must not be forced into a job/study-investment framing.
3. Clubs other than IEEE are not invented (names, activities, sign-up entries) until official school material is obtained.
4. Local data keys are `amilingo.club.profile.v1`, `amilingo.club.saved.v1` and `amilingo.club.experiences.v1`; the pages must keep local-storage notices.

### 23.3 Task status

| Task | Owner | Status |
|---|---|---|
| IEEE five-track explainable exploration | Yolanda9085 | ✅ done |
| Annual-plan activity display and local favorites | Yolanda9085 | ✅ done |
| Campus participation records and résumé-material drafts | Yolanda9085 | ✅ done |
| Campus-experience to job-match page active import | Yolanda9085 | ✅ done |
| Official school club directory integration | Yolanda9085 | 📋 to do |
| Club activity publishing and sign-up entry verification | Yolanda9085 | 📋 to do |

---

## 24. Academic onboarding & research time management (2026-12-07)

### 24.1 Scope & business chains

This iteration touches only the `paper`, `patent`, `research` modules and the standalone `src/main/react/academic` frontend. Students can fill in an academic onboarding questionnaire, then view explainable next-step suggestions; once in the research stage they can plan weekly available time, schedule tasks, record actual time spent, and see due reminders when opening the page. The existing paper/patent/research record and attachment endpoints remain maintained by their modules.

```text
Main-system login session → AcademicSecurity.currentUser()
  → /api/research/exploration/onboarding/* → AcademicOnboardingService → AcademicExploration
  → /api/research/assistant/* → AcademicAssistantService → suggestions and Q&A
  → /api/research/guidance/home → AcademicGuideHomeService → guidance home aggregation
  → /api/research/time/* → ResearchTimeService → available slots / schedules / time spent / reminders
```

### 24.2 Module boundaries & data

1. Controllers live in `module/research/controller`, business rules in `module/research/service`; they reuse `module/paper/service/AcademicSecurity` for the current logged-in user — no new shared login implementation.
2. `ResearchTimeBlock`, `ResearchTimeAllocation`, `ResearchTimeEntry`, `ResearchReminder` persist via their own repositories, isolated per current user. The dev profile uses H2; the default profile uses the project's existing MySQL datasource; the repo contains no DB instance or demo data files.
3. Questionnaire completion state is stored in the existing `AcademicExploration`; suggestions are generated by `AcademicAssistantService`. When AI is unavailable, clearly-labeled rule-based suggestions are used, never claimed as real model inference.
4. Due reminders show only when the user opens the page and requests `/api/research/time/reminders/due`; there is no background push or mail job currently.
5. `AcademicDemoLoginController` registers only under the `dev` profile with `academic.demo.enabled` explicitly on, and is restricted to localhost. The React local demo mode uses clearly-marked sample data and never writes to the backend.

### 24.3 Frontend & integration entry

`src/main/react/academic` is a standalone React + TypeScript + Vite project. `src/api.ts` uses `/api/` locally and same-origin `/amilingo/api/` when deployed under `/amilingo/`, carrying the existing session cookie; `window.academicIntegration` reserves account-center, username and same-origin API prefix hooks. The Paper / Patent / Research cards in the main entry `src/main/react/latest` still point to placeholder routes; the formal wiring needs a separately agreed entry path and build/deploy flow.

### 24.4 Task status & verification

| Task | Owner | Status | Build | Test / integration |
|---|---|---|---|---|
| Academic questionnaire, suggestions and guidance-home backend | SHENQUE520 | ✅ done | ✅ backend compiles | ✅ dedicated academic tests; online integration pending |
| Research time allocation, time recording and in-site due reminders | SHENQUE520 | ✅ done | ✅ backend compiles | ✅ dedicated academic tests; online integration pending |
| Standalone academic React pages and local demo mode | SHENQUE520 | ✅ done | ✅ Vite build | ✅ 21 frontend tests |
| Main-page routing, shared login and online DB integration | SHENQUE520 / main-page owner | 📋 to do | — | — |

The academic backend suite passes 130 dedicated tests, including H2 integration tests; the 21 frontend tests and the Vite build pass. Online shared-login and database integration is not yet verified.

---

## 25. Contest module (Sprint 2 · Business Modules)

### 25.1 Scope

The contest module implements the full competition lifecycle for students and organizers: browsing and creating competitions, registering, forming teams, submitting work, judging, issuing certificates, and notifying participants. It is owned by WYK300 and lives under `module/contest` with its own React frontend under `src/main/react/latest/contest`.

### 25.2 Module structure

```
module/contest/
├── controller/          # CompetitionController, ContestController, ContestDashboardController,
│                        # ContestJudgeController, ContestNotificationController,
│                        # ContestSubmissionController, ContestSubmissionFileController, ContestTeamController
├── service/             # business orchestration per controller
├── repository/          # JPA repositories
├── entity/              # Competition, ContestRegistration, ContestTeam, ContestTeamMember,
│                        # ContestSubmission, ContestSubmissionFile, ContestJudgeAssignment,
│                        # ContestJudgeScore, ContestJudgingAssignment, ContestCertificate,
│                        # ContestNotification, ContestProfile, ContestAiUsage, ContestArticleVersion,
│                        # ContestAuditLog, ExamEvent, SeatSubscription
├── dto/  enums/         # request/response records and fixed enums
├── config/  bootstrap/  # wiring and demo-seed bootstrapping
```

### 25.3 Conventions

1. **Registration & teams**: registration is a first-class entity (`ContestRegistration`); team management is separate (`ContestTeam` + `ContestTeamMember`) so individual and team competitions share one flow.
2. **Submissions & judging**: submissions carry files (`ContestSubmissionFile`); judging is assignment-based (`ContestJudgeAssignment` / `ContestJudgingAssignment`) with per-judge scores (`ContestJudgeScore`).
3. **Certificates & notifications**: `ContestCertificate` is issued on completion; `ContestNotification` covers waitlist / drafts / deadline reminders.
4. **AI usage**: any model call is recorded via `ContestAiUsage` and goes through the shared `AiGateway` — no side clients (per §10.1).
5. **Audit**: `ContestAuditLog` and `ContestArticleVersion` keep change history and article revisions.
6. **Exam seats**: `ExamEvent` + `SeatSubscription` handle exam-seat events and seat subscriptions.

### 25.4 Task status

| Task | Owner | Status |
|---|---|---|
| Competition browsing / creation / dashboard | WYK300 | ✅ done |
| Registration, waitlist, notifications, drafts & pagination | WYK300 | ✅ done |
| Teams, submissions, judging, certificates & exam seats | WYK300 | ✅ done |
| AI-generated reports, detail page & model selector | WYK300 | ✅ done |
| Onboarding tour, page navigation & richer demo data | WYK300 | ✅ done |
| i18n (contest UI / messages / seed data → English) | WYK300 | ✅ done |

---

## 26. Interest module (Sprint 3 · Refinement)

### 26.1 Scope

The interest module lets users pick interest tags (with an optional `category` filter), save new tags, set their own interests with a 0–100 interest level, and view simple recommendations. The recommendation endpoint currently returns up to 10 tags the user has not followed yet, as a lightweight placeholder for a future recommendation engine.

### 26.2 Module structure

```
module/interest/
├── controller/InterestController.java   # /api/v1/interest
├── service/InterestService.java
├── repository/InterestTagRepository.java / UserInterestRepository.java
├── entity/InterestTag.java / UserInterest.java
└── Placeholder.java
```

### 26.3 Endpoints

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/interest/tags` | list interest tags (optional `category` filter) |
| POST | `/api/v1/interest/tags` | save a tag |
| GET | `/api/v1/interest/mine` | list the current user's interests |
| PUT | `/api/v1/interest` | set the current user's interests |
| GET | `/api/v1/interest/recommend` | list up to 10 tags the user has not followed yet (recommendation placeholder) |

### 26.4 Task status

| Task | Owner | Status |
|---|---|---|
| Interest tags + user-interest CRUD | — | ✅ done |
| Recommendation engine | — | 📋 to do (current endpoint is a lightweight placeholder) |

---

*This document is updated continuously with iterations. If anything is unclear or the doc disagrees with the code, the code wins — then update this doc.*


