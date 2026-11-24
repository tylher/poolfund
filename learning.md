# PoolFund Learning Log: user-service authentication, endpoints and tests

**Date:** 13 November 2026
**Stack:** Java 21, Spring Boot 4.1.1 (Spring Framework 7), PostgreSQL 16, Flyway, jjwt 0.12, JUnit, AssertJ, Mockito, Testcontainers
**Scope:** everything built and debugged so far in `user-service`: the auth configuration, the three endpoints, and the unit, slice and integration tests.

> Class names follow your project where I know them (`UserService.signUp`, `RegisterDto`, `LoginDto`, `TestContainerConfig`). Some code samples keep the names used in the guide (`AuthService`, `AuthController`). Treat them as the same roles.

---

## 1. Where things stand

| Piece | Status | Notes |
|---|---|---|
| `User` entity + Flyway `V1__init.sql` | Done | `ddl-auto: validate`, UUID id, unique email |
| `POST /api/users/register` | Done | Returns a token + user id (your run returned `201 Created`) |
| `POST /api/users/login` | Done | Generic `401` for any credential failure |
| `GET /api/users/{id}` | Designed | Needed by circle-service's Feign client |
| `JwtService` | Done | Constructor-injected, HS384 in your run |
| `JwtAuthenticationFilter` + `SecurityConfig` | Done | Stateless, CSRF off, CORS on |
| Unit tests | Done | `JwtServiceTest`, filter test, `UserServiceTest` |
| Controller slice test | Done | `@WebMvcTest` + `MockMvc` |
| Integration test | Done | `AuthFlowIT` against real Postgres in Docker |

---

## 2. Spotlight: why `JwtService` uses constructor injection

### The two versions

The first version read config into fields:

```java
@Service
public class JwtService {
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration-ms}")
    private long expirationMs;
    // ...
}
```

The version we ended up with takes the values through the constructor:

```java
@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); // throws WeakKeyException if < 32 bytes
        this.expirationMs = expirationMs;
    }
}
```

### A small correction to the way I first described it

The contrast isn't really "`@Autowired` versus no `@Autowired`". Since Spring 4.3, a class with exactly one constructor gets constructor injection without `@Autowired`. The real contrast is **field injection** (Spring pokes values into private fields after construction) versus **constructor injection** (the object can't exist without its dependencies). `@Value` on a constructor parameter is still Spring-driven in production. A test can ignore it and just pass the values.

### Why the constructor version is better for the unit test

1. **A plain `new` works.** `new JwtService(SECRET, ONE_HOUR)` needs no Spring context, no Docker, no config files. The whole test class runs in milliseconds. With field injection, the fields are `private` and there is nothing to call, so you'd need `@SpringBootTest` (seconds, plus a database) or reflection hacks.
2. **Tests need several differently-configured instances.** This is the strongest reason. Spring would give one bean with one configuration, but the tests need:
    - `new JwtService(SECRET, -1_000L)` to mint an already-expired token (no sleeping in tests)
    - `new JwtService("attacker-secret-...", ONE_HOUR)` to mint a token signed with the wrong key
    - `new JwtService("too-short", ONE_HOUR)` to prove construction fails with `WeakKeyException`
3. **Fail fast.** The key is built once at construction, so a weak or missing secret crashes the app at startup, not on the first login.
4. **Immutability.** `final` fields mean the object is never half-configured. Field injection can't be `final`.
5. **No hidden dependencies.** The constructor signature states exactly what the class needs.

### Where injection still appears

| Test type | How it gets `JwtService` | Why |
|---|---|---|
| Unit (`JwtServiceTest`) | `new JwtService(secret, expiry)` | Isolation, speed, full control of inputs |
| Unit (`UserServiceTest`) | `@Mock JwtService` | The service under test is not the token service |
| Integration (`AuthFlowIT`) | `@Autowired JwtService` | The real bean, wired like production |

### Takeaway

> If a class can't be built in a test without Spring, that is a design smell, usually field injection or hidden static access. Constructor injection fixes it, and the same class works in both worlds.

---

## 3. Spotlight: how the integration tests are built

### The goal

Prove the whole chain works together: HTTP, validation, security filter, service, JPA, Flyway, and a **real PostgreSQL**. Unit tests can't see problems that only appear when the pieces connect, such as a column type mismatch, a unique constraint, or a security rule that rejects everything.

### The pieces

**1. A real database in Docker, owned by Spring.**

```java
@TestConfiguration(proxyBeanMethods = false)
public class TestContainerConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }
}
```

- `new PostgreSQLContainer<>("postgres:16-alpine")` describes the throwaway database (same major version as production).
- `@Bean` makes the container a Spring bean, so Spring starts it and stops it.
- `@ServiceConnection` tells Spring Boot "this container is the app's datasource". Docker assigns a **random port** each run, so Spring reads the real host, port and credentials from the container and overrides the `localhost:5433` in `application.yml`.

**2. A base class that every integration test extends.**

```java
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",   // config-server isn't running in tests
        "eureka.client.enabled=false",         // don't register with Eureka
        "jwt.secret=integration-test-secret-integration-test-0123456789",
        "jwt.expiration-ms=3600000"
})
@AutoConfigureMockMvc                          // MockMvc wired through the real security chain
@Import(TestContainerConfig.class)
public abstract class AbstractIntegrationTest { }
```

The `properties` switch off only what needs other services. The values are fake test secrets, never real ones.

### The correction: why the container is a bean and not `@Container static`

I first suggested a base class with `@Container static PostgreSQLContainer` plus `@ServiceConnection`. That works with **one** test class and breaks with two or more.

Spring caches application contexts between test classes, because building one takes seconds. The cached context remembers the database address it was given.

**With `@Container` (container belongs to the test class):**

```
Class A starts → container on port 51001 → context built, remembers 51001
Class A ends   → container deleted
Class B starts → NEW container on port 51002
                 cached context still points at 51001 → connection refused
```

**With the container as a bean (container belongs to the context):**

```
Context built → container on port 51001 → context remembers 51001
Class A and Class B both reuse the same context and container
JVM exit → context closes → container stops
```

The cached context and the database now live and die together, so the saved address never goes stale.

### What happens when the class runs

1. Failsafe launches the JVM and JUnit finds `AuthFlowIT`.
2. Spring builds the context and creates the `PostgreSQLContainer` bean.
3. Testcontainers asks Docker for the image (first run pulls it) and waits until Postgres reports ready. A helper container called Ryuk is also started to clean up if the JVM dies.
4. `@ServiceConnection` registers the container's real address as the datasource.
5. Flyway runs `V1__init.sql`. Then Hibernate's `ddl-auto: validate` compares the entity to the real table. **A green context load is itself a test** that the entity and migration agree.
6. Each test runs after `@BeforeEach cleanDatabase()`.
7. At JVM exit the container is removed.

### Decisions inside `AuthFlowIT`

- **No `@Transactional` on the test class.** A test-managed transaction rolls back and never flushes, so database constraints (like unique email) would silently never be exercised. Instead, `@BeforeEach` calls `userRepository.deleteAll()` and the container is shared.
- **`saveAndFlush` in the constraint test** forces the `INSERT` to happen immediately, so the `DataIntegrityViolationException` surfaces inside the test.
- **A real Postgres instead of H2.** The unique-email and migration tests only mean something against the real database engine.
- **Real tokens, not mocks.** Tests mint tokens with the real `JwtService` and a deliberately wrong secret or lifetime, so the real filter is exercised.
- **Assert what must *not* appear:** `jsonPath("$.passwordHash").doesNotExist()` guards against leaking the hash.

### Running them

| Command | Runs |
|---|---|
| `./mvnw test` | Unit and slice tests only (Surefire). No Docker needed. |
| `./mvnw verify` | The above plus `*IT` classes (Failsafe). **Docker must be running.** |
| `./mvnw -Dit.test=AuthFlowIT verify` | One integration test class |

`*Test` classes run under Surefire. `*IT` classes run under Failsafe, but only if the `maven-failsafe-plugin` is in the `pom.xml`.

### The trap: Initializr's `UserApplicationTests`

The generated `@SpringBootTest contextLoads()` test doesn't import the container config, so it tried the datasource URL from `application.yml` (`localhost:5433`) and failed with `Connection refused`. Either make it an `*IT` that imports `TestContainerConfig` or delete it. Tests that pass only when a specific local service happens to be running are exactly what Testcontainers exists to avoid.

### Takeaways

> Give each resource the lifetime of the thing that caches it. The cached context owns the container, so both are created once and destroyed together.
>
> A test that needs the real thing (database engine, security chain) should get the real thing. A test that needs isolation should get fakes. Don't mix the two jobs in one test.

---

## 4. Authentication design

### 4.1 Why JWT, and the request flow

A session stored in one service's memory is useless to the others, and breaks horizontal scaling inside one service too. A signed JWT is self-contained: any service holding the secret can verify it without calling `user-service`.

```
register/login → user-service checks password → issues JWT
every later request → Authorization: Bearer <JWT>
   → JwtAuthenticationFilter validates signature + expiry
   → puts the user into SecurityContextHolder
   → authorization rules decide if the endpoint allows that user
```

### 4.2 What is inside a JWT

`header.payload.signature`, each part base64url-encoded.

- **Header and payload are readable by anyone.** A JWT is *signed*, not *encrypted*. Never put secrets inside claims. A tool like jwt.io, or `base64 -d` on the middle segment, shows them.
- Your token's header decodes to `{"alg":"HS384"}`. jjwt picks the algorithm from the key length: 32 to 47 bytes gives HS256, 48 to 63 gives HS384, 64+ gives HS512.
- Claims used: `sub` (user id), `email`, `role`, `iat`, `exp`. Your sample token's `exp - iat` is exactly 3600 seconds, matching `expiration-ms: 3600000`.
- Don't paste real production tokens into third-party sites.

### 4.3 How the service knows a token is forged

It doesn't "know the key is wrong". It recomputes and compares:

```
signature = HMAC-SHA(key, base64url(header) + "." + base64url(payload))
```

Verification takes the received header and payload, recomputes the HMAC with its own key, and compares to the received signature. A mismatch throws `SignatureException`. A mismatch has three possible causes: wrong key, edited payload, corrupted token. All three look identical, which is why the "tampered payload" and "different key" tests expect the same exception. The key never appears in the token, so an attacker can't produce a valid signature for any payload.

Related details: `verifyWith(key)` with an HMAC key rejects `"alg":"none"` tokens, and jjwt compares signatures in constant time.

### 4.4 Generating and handling the secret

- Generate it, never invent it: `openssl rand -base64 64`, or in PowerShell `[Convert]::ToBase64String((1..64 | ForEach-Object { Get-Random -Maximum 256 }))`.
- Symmetric signing means **every service that validates tokens needs the same secret**. A mismatch gives `401` on every request.
- Keep it out of git. Local plaintext config is a learning shortcut. Real deployments use a secrets store.
- Longer-term fix: Week 11 moves to Keycloak with asymmetric signing, so services only hold a public key.

### 4.5 `JwtAuthenticationFilter`

- Extends `OncePerRequestFilter` (runs exactly once per request).
- Missing or non-`Bearer` header: continue unauthenticated. The filter **populates** identity, it never **rejects** requests.
- Valid token: build an `Authentication` with the user id as principal, `ROLE_<role>` as authority, and set it on `SecurityContextHolder`.
- Invalid token: `clearContext()` and continue.
- Token extraction uses `substring(7)` after a `startsWith("Bearer ")` check, not `split(" ")`. `split` gives empty-string tokens with double spaces and an `ArrayIndexOutOfBoundsException` for a bare `"Bearer"`.

**Why `SecurityContextHolder`:** it is the single place Spring Security looks to answer "who is this request?". `authorizeHttpRequests`, `@AuthenticationPrincipal`, `Authentication.getName()` and method security all read from it. Validating a token without setting the context means the request is still treated as anonymous. It is a per-request thread-local, which is the direct consequence of `STATELESS`.

**Where the `401` comes from.** `clearContext()` throws nothing and writes no response. The `401` comes later in the chain:

```
JwtAuthenticationFilter        (sets or clears identity, then continues)
  → AuthorizationFilter        (rule .anyRequest().authenticated() fails → AccessDeniedException)
  → ExceptionTranslationFilter (anonymous user → authentication entry point)
  → HttpStatusEntryPoint(401)  (writes the 401)
```

The same bad token on a `permitAll()` endpoint (like login) gets through. Authentication and authorization are separate jobs.

**Bug found by a test:** the filter caught only `JwtException`, but jjwt throws a plain `IllegalArgumentException` for an empty token (`Authorization: Bearer `). That would escape the filter and return `500`. The fix is `catch (JwtException | IllegalArgumentException ex)`.

### 4.6 `SecurityConfig`: each line and why

| Setting | Why |
|---|---|
| `csrf(disable)` | CSRF abuses the browser auto-attaching **cookies**. A bearer-token API has no cookies to abuse. A hostile page can't read your token to set the header. |
| `cors(...)` | The SPA and API are different origins, and browsers block the response without explicit permission. CORS answers "may this origin's JS read the response?". It is separate from CSRF. |
| `sessionCreationPolicy(STATELESS)` | No `HttpSession`, ever. Identity comes only from the token on each request. |
| `HttpStatusEntryPoint(UNAUTHORIZED)` | Clean `401` for APIs instead of a redirect or `403`. |
| `requestMatchers(HttpMethod.POST, "/register", "/login").permitAll()` | Scoped to POST so a future `GET` on the same path isn't accidentally public. |
| `/actuator/health` permitted | Otherwise Docker healthchecks get `401` and the container looks unhealthy. |
| `addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)` | The JWT identity must be in place before authorization checks run. |

All three of `csrf`, `cors` and `sessionManagement` follow from one decision: **this API authenticates with bearer tokens, not cookies.** If that changed, all three would need to flip together.

**CORS detail:** `allowCredentials(true)` combined with `allowedOrigins("*")` is refused at startup by Spring. A wildcard origin plus credentials would let any site read authenticated responses. List real origins explicitly.

**Why `.cors()` and not a hand-built `CorsFilter` bean:** Spring Security builds the same filter but places it correctly in its own chain, so preflight `OPTIONS` requests (which carry no `Authorization` header) are answered before authentication runs.

**Why cookies and tabs matter:** the browser's cookie jar is per-domain, not per-tab. Any request to `bank.com`, from any page, gets `bank.com`'s cookies attached automatically. That is the whole CSRF mechanism, and a bearer header doesn't have it.

### 4.7 Principals, `AuthenticationManager` and `UserDetailsService`

- `@AuthenticationPrincipal` is generic. It returns whatever object was passed as the principal when the `Authentication` was built (here a `String` id). `UserPrincipal` is a common custom class, not a type the annotation requires.
- The "textbook" route (`UserDetailsService` + `DaoAuthenticationProvider` + `AuthenticationManager`) verifies **credentials at login**. It doesn't belong in the per-request filter, where it would add a database lookup on every request and defeat the point of stateless JWTs.
- We wrote the `AuthenticationManager` version to compare. It is functionally identical to the manual `findByEmail` + `passwordEncoder.matches`, with more files. We kept the manual version, because Keycloak in Week 11 removes local credential checking entirely.

### 4.8 Smaller auth decisions

- **Registration returns a token.** Registration proves identity as well as login does, so one round trip beats two. The trade-off: if you add email verification later, registration must stop issuing a token.
- **Login errors are generic.** "Unknown email" and "wrong password" return the same `401 Invalid credentials`, so login can't be used to discover which emails are registered. Registration can be descriptive, login must not be.
- **`AuthResponse(token, userId)`:** the minimum the client needs for its next step. Anything richer belongs to `GET /api/users/{id}`.
- **Role in the token goes stale.** A role changed in the database doesn't update tokens already issued. Short expiry bounds this.
- **Google sign-in doesn't fit `passwordHash NOT NULL`.** Patching it now (nullable hash plus an `authProvider` enum) is throwaway work. Week 11 (Keycloak) handles federation as configuration.

---

## 5. Endpoints and the layers behind them

### 5.1 Endpoint table

| Method and path | Auth | Success | Failures |
|---|---|---|---|
| `POST /api/users/register` | Public | `201` + `{token, userId}` | `400` validation, `409` email taken |
| `POST /api/users/login` | Public | `200` + `{token, userId}` | `401` invalid credentials, `400` malformed body |
| `GET /api/users/{id}` | Bearer token | `200` + `{id, email, fullName}` | `401` no/bad token, `404` unknown id |

`UserResponse` deliberately has no `passwordHash`. The DTO is the allow-list of what leaves the service.

### 5.2 Layering

Controller holds HTTP concerns only (routes, `@Valid @RequestBody`, status codes). The service holds the business rules. Splitting them is what made two different kinds of tests possible (section 6).

### 5.3 Validation DTOs

- Messages should be descriptive on registration and generic on login.
- **Phone regex** `^\+?[0-9]{10,15}$`: optional `+`, then 10 to 15 digits, anchored with `^`/`$` so the whole string must match. It checks shape only, never reachability (that needs an OTP).
- **Password regex** `^(?=.*[A-Za-z])(?=.*\d).+$`: two **lookaheads** that check "a letter exists somewhere" and "a digit exists somewhere" without consuming characters, then `.+` consumes the string. `.*` gives freedom over *position*, and `[A-Za-z]` / `\d` is still mandatory. Length is a separate `@Size`, which keeps each rule readable.
- **Double backslash:** Java parses the string literal first (`\\` becomes one `\`), then the regex engine reads `\+`. That is why every regex escape is doubled in Java source.
- `@Size(max = 72)` on passwords is worth adding, because BCrypt only uses the first 72 bytes.
- `@NotBlank`/`@Email` on repository method parameters do nothing. Bean Validation only runs where the framework triggers it (`@Valid` on request bodies).

### 5.4 Exception mapping (`GlobalExceptionHandler`)

| Exception | Status |
|---|---|
| `EmailAlreadyExistsException` | `409` |
| `BadCredentialsException` | `401` with the fixed message "Invalid credentials" (never the exception text) |
| `UserNotFoundException` | `404` |
| `MethodArgumentNotValidException` | `400` with `errors: {field: message}` |

### 5.5 The registration race

Two simultaneous requests can both pass `existsByEmail()` before either inserts. The `UNIQUE` constraint is the real guarantee. The service uses `saveAndFlush` inside a `try`, catches `DataIntegrityViolationException`, and rethrows `EmailAlreadyExistsException`, so the loser gets the same `409` instead of a `500`. `saveAndFlush` matters because a plain `save` can defer the insert past the `try`.

### 5.6 Entity and database choices

- No `@Data` on entities. Equality on `id` only (`id != null && id.equals(user.id)`, `hashCode` returns the class hash). The `instanceof` pattern variable (`o instanceof User user`) is just an inline cast.
- `protected` no-arg constructor for JPA, a real constructor for application code, no `setEmail()` (a rename should be an explicit method).
- `id` is generated by Hibernate on save, so `new User(...)` has a `null` id. That is why unit tests need `ReflectionTestUtils.setField(user, "id", ...)`: `generateToken` calls `user.getId().toString()`.
- `UNIQUE` already creates an index, so an extra `CREATE INDEX` on the same column is redundant.
- `NUMERIC` and `DECIMAL` are identical in Postgres. Use them (with Java `BigDecimal`) for money, never floating point.
- Store timestamps as `Instant` (a point on the UTC timeline). `LocalDateTime` is for wall-clock rules like "9am local, forever", and `ZonedDateTime` is for remembering the original zone.
- Flyway owns the schema. `ddl-auto: validate` makes Hibernate check the entity against it at startup and fail fast on drift. Flyway 10+ needs `flyway-database-postgresql` alongside `flyway-core`.

---

## 6. Testing lessons beyond the integration setup

### 6.1 The layers and what each one proves

| Layer | Class | Spring? | DB? | Proves |
|---|---|---|---|---|
| Unit | `JwtServiceTest` | No | No | Claims, expiry, forgery, tampering, malformed, weak key |
| Unit | `JwtAuthenticationFilterTest` | No | No | Valid token authenticates, bad token never does, empty bearer is not a `500` |
| Unit | `UserServiceTest` (service logic) | No | No | Hashing, duplicates, generic login failure, token only on success, race handling |
| Slice | `UserControllerTest` | Web layer only | No | Status codes, JSON shape, `@Valid` rejection, exception mapping |
| Integration | `AuthFlowIT` | Full | Real Postgres | Everything together, plus DB constraints and Flyway |

Each level fakes as little as it can while still isolating what it tests. The unit tests pinpoint a bug to one class. The integration test catches wiring problems.

### 6.2 Tools

| Tool | Role |
|---|---|
| JUnit | Finds `@Test` methods, new instance per test, lifecycle, `@ParameterizedTest` |
| AssertJ | Fluent assertions with good failure messages (`assertThat(x).isEqualTo(y)`) |
| Mockito | Fakes (`@Mock`), scripting (`when/thenReturn`), checking calls (`verify`) |
| Spring Test mocks | `MockHttpServletRequest`/`Response`/`FilterChain` run a filter without a server |
| MockMvc | Sends requests through real Spring MVC and Security in-process |
| JsonPath | Queries JSON bodies (`$.token`, `$.errors.email`) |
| Testcontainers | Throwaway real Postgres in Docker |
| Surefire / Failsafe | Run `*Test` during `test`, `*IT` during `verify` |

### 6.3 `@Mock` versus `@MockitoBean`

| | `@Mock` | `@MockitoBean` |
|---|---|---|
| Needs Spring | No | Yes |
| Who builds the class under test | You (`@InjectMocks` or `new`) | Spring |
| Where the fake lives | Only the test class | As a bean in the context |
| Used here | `UserServiceTest` | `UserControllerTest` |

A plain `@Mock` in a Spring test is invisible to Spring, so the controller would still ask for a real bean. `@MockitoBean` needs Spring Framework 6.2+ (Boot 3.4+). Older versions use `@MockBean`.

### 6.4 Techniques worth remembering

- **Don't sleep in tests.** An expired token comes from a service with `-1_000L` lifetime.
- **Two different forgeries:** wrong key (outsider mints a token), and tampered payload (real token edited to say `ADMIN`, original signature kept). The second one shows why the signature is the only defense.
- **`isCloseTo(..., within(1_000L))`** for JWT timestamps, which have 1-second resolution.
- **`verifyNoInteractions(jwtService)`** is a security assertion: a failed login must never touch token creation.
- **`ArgumentCaptor`** grabs what was passed to `save()`, so a test can prove the **hash** was stored and not the raw password.
- **Strict stubs** fail the test for unused or mismatched stubs. That caught a real mismatch (below).
- **`@ParameterizedTest` + `@CsvSource`:** one method, several inputs. Change one thing per row, so a failure names the rule that broke. `{index}` and `{2}` in the `name` pattern make the report readable. Avoid commas inside CSV values.
- **`.andDo(print())`** dumps the request and response, and it usually shows the problem immediately.
- **`@AfterEach` clearing `SecurityContextHolder`** in filter tests, because it is a thread-local and leaks between tests.
- **`@WebMvcTest` also scans servlet filters,** so a mock of `JwtService` may be needed just to construct `JwtAuthenticationFilter`.

### 6.5 Reading a failing test

1. Find the `Tests run: ... Errors:` summary at the bottom first.
2. A huge stack trace is usually the same exception repeated. Read the **last `Caused by:`**.
3. The "CONDITIONS EVALUATION REPORT" Spring prints on context failure is a diagnostic dump, not the error.
4. A Failure means an assertion didn't hold (the code is wrong). An Error means something blew up unexpectedly.

---

## 7. Debugging diary

| Symptom | Real cause | Fix |
|---|---|---|
| `failed to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine` | Docker Desktop wasn't running | Start it, wait for "Engine running", check `docker info` |
| `Could not find a valid Docker environment` in Testcontainers | Same root cause | Same fix, then rerun |
| `No property 'existByEmail' found for type 'User'` | Typo: Spring Data needs `existsBy...` | Fix the method name |
| Eureka crash, `For input string: ""` | An unresolved `${...}` placeholder resolved to an empty string and Eureka parsed it as a port | Use a literal, or a default like `${SERVER_PORT:8081}` |
| Dashboard shows `PC-NAME:user:8081` instead of an IP | That column shows `instanceId`, which always includes the hostname. `prefer-ip-address` controls `ipAddr` | Verify via `GET /eureka/apps/USER` |
| Config fetch to `http://localhost:888` | Port typo (should be 8888). `optional:` hid it | Fix the URL, or disable config in tests |
| Controller test: `400`, every field `null` | Body arrived but binding failed. We suspected a missing `@RequestBody`. Later runs returned `201` | Check controller parameter binding. I never confirmed which suspect it was |
| `contextLoads` fails, `Connection to localhost:5433 refused` | Initializr test doesn't import the container config | Make it `*IT` with `@Import`, or delete it |
| `PotentialStubbingProblem` on `generateToken` | Service passed the object it built, but the test stubbed the object `save` returned | Use the return value of `save`/`saveAndFlush` and stub that |
| Login test: `JSON parse error: Unrecognized token 'ada'` | Login helper's text block had no quotes around `%s`, so the JSON was invalid | `{"email":"%s","password":"%s"}` |
| `json string can not be null or empty` at `JsonPath.read` | Knock-on: the login `400` had an empty body | Fix the cause above |
| Register assertions expecting `200` | Controller returns `201 Created` | `isCreated()` |
| NPE in JWT unit tests | `new User(...)` has no id until persisted | `TestUsers.withId()` using `ReflectionTestUtils` |
| Empty `Bearer` header gave `500` | `IllegalArgumentException` not caught in the filter | Catch it alongside `JwtException` |

---

## 8. Principles to carry forward

1. **Constructor injection by default.** It makes classes testable by plain `new`.
2. **Separate responsibilities along their failure modes.** The filter sets identity, the rules authorize, the entry point writes the `401`.
3. **The database is the final authority on uniqueness.** Application checks are an optimization.
4. **Don't leak.** Generic login errors, DTO allow-lists, never echo exception text to clients.
5. **Prefer real dependencies in integration tests and fakes in unit tests.** Don't blur them.
6. **Give resources the lifetime of whatever caches them** (container and context).
7. **Make failures loud and early:** weak secret at startup, `ddl-auto: validate`, strict stubs.
8. **Test the unhappy paths on purpose.** Forged, expired, tampered, duplicate and malformed inputs taught more than the happy path.
9. **A config default that hides failure (`optional:`) is a trade-off.** It also hid a port typo.

---

## 9. Open items and next steps

- Write `GET /api/users/{id}` and confirm it returns `404` for unknown ids (circle-service's `UserNotFoundException` mapping depends on it). It currently lets any authenticated user look up any user's email. Tighten that before real users exist.
- Add `@Size(max = 72)` to the password and fix the "Enter a email address" message.
- Unit-test the circle-service the same way, with WireMock standing in for user-service, including a check that a `404` is **not** retried.
- Add rate limiting and lockout for login, plus token refresh and logout. None exist yet.
- Move the JWT secret out of plain config.
- Fix the config-server URL (`8888`) and align service names: the app registers as `user`, so Feign clients and gateway routes must use `user`, not `user-service`.
- Check Boot 4 specifics (from memory, verify against the migration guide): `@AutoConfigureMockMvc`/`@WebMvcTest` moved packages and need a separate starter, and Testcontainers 2.x renamed artifacts and classes.
- Week 11 replaces most of section 4 with Keycloak. Keep this log as the "before" half of that migration story for the README.