---
run_id: "20261210-140013"
stage: design-review
agent: design-reviewer
status: approved_with_conditions
review_status: approved
verdict: approve-with-conditions
iteration: 2
max_iterations: 3
inputs:
  - docs/runs/20261210-140013/01-requirements.md
  - docs/runs/20261210-140013/03-architecture.md
  - pom.xml (read-only)
created: "2026-12-10"
---

> Replaces the root design-review.md of run 20261201-133702 (JDK HttpServer baseline, status approved, iteration 1). That version remains in `docs/runs/20261201-133702/04-design-review.md` and git history. This root copy mirrors `docs/runs/20261210-140013/04-design-review.md`.

# Design Review: Notes Application, Spring Boot new build (iteration 1 of 3 below; iteration 2 appended at the end, section 10)

Verdict: approve-with-conditions. (Iteration 1 text, superseded by section 10.) Formal review status was `changes_requested` because the architect should fold the conditions below into a short iteration 2 addendum before the planner starts. No redesign is needed. There are 0 Blocking, 6 Major and 9 Minor findings. Gate 2 approval by the user is not given here.

Method: read-only review of the two artifacts and `pom.xml`. I did not build or run anything. I could not verify Spring's support policy (see F-01). Statements about library behaviour below come from my knowledge and are marked where they need a spike to confirm.

## 1. Review summary

The architecture is coherent, small and proportionate to a one-table, single-user app. Layering, the JdbcClient choice, Bean Validation as the single rule source, one error shape and loopback binding are sound. The Java 26 compatibility check is honest about its limits, which is to the architect's credit.

The weaknesses are mostly in what the proposal leaves out. Using the BOM import instead of `spring-boot-starter-parent` silently drops parent defaults the design depends on (F-02). The tests-versus-production database wiring is unspecified (F-03). The new build drops the Host/Origin hardening the previous implementation had (F-04). The Java 26 evidence covers only a thin slice of the test stack (F-05). The Boot 3.5 support status is an unresolved human decision (F-01).

## 2. Requirement coverage

| Group | Result | Notes |
|---|---|---|
| REQ-001 to REQ-007 | Covered | Each maps to an endpoint, component and test (sections 6, 7, 15). |
| REQ-008, REQ-011 | Covered (qualitative) | As the requirements intend. |
| REQ-009 | Covered with a weakness | Timing test runs on in-memory H2, not the file DB (F-12). |
| REQ-010 | Covered with gaps | Catch-all handler can turn 404/405 into 500 (F-06). |
| REQ-012 | Covered | Confirmation plus explicit endpoints. |
| REQ-013 | Covered | Manual checklist; skipped browsers recorded. |
| BR-001 to BR-008 | Covered | BR-002 and BR-003 have edge cases (F-08, F-09). |
| CON-001 to CON-008 | Covered | CON-007/008 depend on F-01 and F-02. |
| Out of scope (auth, sharing, attachments, cloud, timestamps) | Excluded | Multipart disabled, no security starter, no timestamp columns. |

Requirement IDs missing from the design: none. Scope creep: none (CSP and Host filter below are hardening of an in-scope surface, not features).

## 3. Findings

Severity classes: Blocking (must fix before Gate 2 can be requested), Major (fix or explicitly accept before planning), Minor (fix in plan or code review).

### Major

**F-01 Boot 3.5.16 support status and the decision framing (R-01, AD-02). Major, human decision. REQ/CON: CON-007, CON-008.**
Evidence: section 12.1 says 3.5 open-source support "is believed" to have ended mid-2026 and that Spring's JDK matrix was not confirmed. I tried to check. A web search returned nothing. The spring.io project page I fetched did not render its support table, but it showed the current Boot release as 4.2.0, which makes it very likely that 3.5 is out of open-source support (not confirmed). My recollection is that 3.5 supports Java 17 to 25, so Java 26 is outside the documented range. Both claims remain unverified.
Assessment: the choice is sound under CON-007. The architect's own test shows Boot 4.x breaks the existing JUnit 5.14.4 (`NoSuchMethodError` in the Spring test support), so 3.5.x is the only line that honours "keep JUnit/H2/Gson versions". The reasoning is not defective. The risk is that the user may read "verified" as "supported". For a loopback-only, single-user app, missing security patches are low exposure, but this must be an informed choice.
Fix: in iteration 2, state plainly in section 3 and 12.1 that 3.5.16 is "works in practice on JDK 26.0.2, believed outside OSS support", and present the Gate 2 options (section 4 below). Remove "Verified" from the section 3 row, or qualify it to "build and 2 tests verified".

**F-02 Pom proposal is incomplete without `spring-boot-starter-parent`. Major. REQ/CON: REQ-001..005, CON-006, CON-007.**
Evidence: section 12.2 uses a BOM import instead of the parent. The parent normally supplies (a) `maven.compiler.parameters=true` (the `-parameters` flag), (b) the `repackage` execution of `spring-boot-maven-plugin`, (c) resource filtering and `mainClass` defaults. None of these are configured in the proposal.
Impact: (a) Spring MVC 6.1+ no longer infers `@PathVariable`/`@RequestParam` names from bytecode without `-parameters` or an explicit name, so `GET /api/notes/{id}` can fail at runtime with "Name for argument ... not specified". A `@WebMvcTest` would catch it, but only if the test exists and runs. (b) Section 12.4 tells the user to run `java -jar target/NoteBook-1.0-SNAPSHOT.jar` "after repackage", yet no execution is bound, so `mvn package` yields a plain jar that does not run. The architect admits `repackage` was not tested, and `spring-boot:run` was not tested either (section 12.2 only claims `mvn package` and `mvn test`).
Fix: (1) require explicit names (`@PathVariable("id")`) and also set `<maven.compiler.parameters>true</maven.compiler.parameters>` (a property, not a dependency or Java change); (2) either bind `repackage` with a `<goal>repackage</goal>` execution, or drop `java -jar` from 12.4 and support only `mvn spring-boot:run`; (3) add a plan task that runs `mvn package`, `java -jar` (if kept) and `mvn spring-boot:run` plus a curl smoke test on JDK 26 and records the results. Note: the BOM-import ordering itself is correct (the first import wins, and overriding `junit-jupiter.version` as a property does not work through an import, only through the parent), so the architect's `junit-bom`-first approach is the right mechanism.

**F-03 Test configuration will hit the production file database. Major. REQ/CON: REQ-007, REQ-009, rule "deterministic tests".**
Evidence: section 5 puts `jdbc:h2:file:./data/notes-v2` in `application.properties`. Section 8 says tests use in-memory H2 with a unique name, but gives no mechanism. A `@SpringBootTest` without an override would read the main properties and open `./data/notes-v2`, so tests would write to the user's real data and fail with a file-lock error while the app is running (H2 embedded file DBs are single-process).
Fix: specify `src/test/resources/application.properties` (or `@SpringBootTest(properties=...)` / a shared test base class) with `spring.datasource.url=jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1`, and add a test that asserts the test datasource URL is not the file path. Also state that tests never use the relative `./data` path; the restart test uses `@TempDir`.

**F-04 Loss of Host/Origin hardening: DNS rebinding and clickjacking. Major (security). REQ/CON: CON-001, A-005, security rule.**
Evidence: section 9 relies on loopback binding and says "no CORS, no CSRF needed". Loopback binding does not stop a web page in the user's own browser. With DNS rebinding, a hostile site can resolve its name to 127.0.0.1, become same-origin with the app, and read, change or delete every note. Embedded Tomcat does not check the Host header by default. The previous implementation (run 20261201-133702) had a Host/Origin check and security headers; the replacement drops them. The user asked that 127.0.0.1 binding be challenged: it is necessary but not sufficient. A-005 excludes "malicious actors" from REQ-012, but this is an attack through the user's own browser, which is the realistic local-app threat.
Fix: promote the optional CSP (R-06) to planned work and add a small `OncePerRequestFilter` (no new dependency) that (1) rejects requests whose `Host` is not `localhost:<port>` or `127.0.0.1:<port>` with 400/403, and (2) sets `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, `Cache-Control: no-store` for `/api/**`. The UI must then avoid inline scripts and `onclick=` attributes (use `addEventListener`), which also helps XSS. Tests: Host `evil.example` returns the error; allowed hosts pass. If the user prefers not to carry this, record the risk acceptance at Gate 2.

**F-05 Java 26 evidence does not cover the actual test stack. Major. REQ/CON: CON-008, REQ-011.**
Evidence: the compatibility spike ran 2 tests (`@SpringBootTest` with an HTTP call, plus `@AutoConfigureMockMvc`). The real plan uses `@WebMvcTest`, `@JdbcTest` or plain DataSource, Mockito, Hibernate Validator on request records, `JdbcClient`, and classes compiled with release 26 (class file version 70). Known risk areas on a JDK newer than the framework's documented range: Mockito and Byte Buddy rejecting class file version 70 (needs `-Dnet.bytebuddy.experimental=true` or a newer Byte Buddy), ASM in Spring failing on newer class files during component scanning or `@WebMvcTest`, and JDK warnings about dynamic agent loading with the Mockito inline mock maker. I could not confirm any of these fail; I only note that they are untested.
Fix: add a first plan task (a spike before feature work) that compiles and runs one test of each type with the real pom: `@WebMvcTest` with `@MockitoBean`, `@JdbcTest`, a Bean Validation test, `JdbcClient` against H2 2.5.252. If Mockito fails, fall back to hand-written fakes for `NoteService` and a real in-memory repository in the web slice, which removes Mockito risk. Record skipped or failed checks.

**F-06 Catch-all exception handler can mis-map 404/405 to 500. Major (correctness). REQ/BR: REQ-010, BR-004, BR-007.**
Evidence: section 10 has a handler for `Exception` returning 500, and says unknown paths are "mapped to the same shape". If `GlobalExceptionHandler` does not extend `ResponseEntityExceptionHandler`, the generic `Exception` handler catches `HttpRequestMethodNotSupportedException` (for example `POST /api/notes/1`), `NoResourceFoundException` and `HttpMediaTypeNotAcceptableException` and returns 500. That contradicts "server errors are only for faults" and the REQ-010 acceptance criterion.
Fix: specify that the advice extends `ResponseEntityExceptionHandler` and overrides `handleExceptionInternal` so every framework exception yields `ErrorResponse` with its own status (405 for wrong method, 404 for unknown path), and only unclassified exceptions get 500. Add tests for 405, unknown path and `Accept` mismatch.

### Minor

**F-07 Replace instead of migrate (AD-01, R-03). Minor, human decision. REQ/CON: BR-008, CON-007.**
Sound. The old schema has `created_at`/`updated_at` and an idempotency table that BR-008 contradicts, and much of the old surface is out of scope. Migration would carry dead features. Concerns to manage: (a) the deletion removes Host/Origin and security-header work (see F-04), so port those ideas intentionally; (b) the "no data migration" statement (AD-07) means any real notes in `./data/notebook` are invisible. Fix: do the deletion as its own plan task and commit so it is reviewable and revertible; confirm that `./data/` is git-ignored (the architect says so, I did not re-verify beyond the repository's `.gitignore` listing); ask the user at Gate 2 whether the old DB holds data they want to keep (a one-off export or copy is cheap, an unrequested migration is not).

**F-08 Whitespace handling and length limits (AD-12, BR-002, BR-003). Minor. REQ/BR: BR-002, BR-003.**
Storing values untrimmed does not conflict with BR-002/003 as written, but the interactions need documenting: (a) `@NotBlank` uses `Character.isWhitespace`, which does not treat U+00A0 (no-break space) and some other Unicode spaces as whitespace, so an NBSP-only title is accepted; the DB `TRIM` check only trims plain spaces, so it is a weaker backstop than the Java rule, not an equal one; (b) leading and trailing whitespace counts toward the 100 and 1000 limits, so a 100-character title plus one trailing space is rejected with 101; (c) rendering must preserve or ignore the whitespace consistently. Fix: keep untrimmed (it avoids silently altering user data and keeps the "exactly 100" boundary literal), but state it in the architecture, add boundary tests (100 chars plus trailing space, tab-only, newline-only, NBSP-only), and decide whether NBSP-only counts as blank (recommend a custom check using `String.strip().isEmpty()`, which uses Unicode whitespace semantics and still excludes NBSP, or add an explicit regex). Do not rely on the DB check for BR-002.

**F-09 "Characters" in BR-003 versus UTF-16 units. Minor. REQ/BR: BR-003.**
The architect's claim that `@Size` counts UTF-16 code units and is therefore "equal to or stricter than" H2 VARCHAR is logically sound whether H2 counts code points or UTF-16 units (units >= code points), so a validated value always fits and no 500 from length overflow is expected. The cost is that characters outside the BMP (most emoji) count as 2, so 60 emoji are rejected as "over 100 characters", which a user could reasonably call a BR-003 violation; the HTML `maxlength` also counts UTF-16 units, so UI and server agree. Fix: either document "length is measured in UTF-16 code units" (cheap, consistent) or add a small custom constraint using `codePointCount`, in which case the DB column must be sized for the worst case or the CHECK must be the code-point rule. Recommend documenting, plus one boundary test with a supplementary character, and ask the user only if they care about emoji.

**F-10 400-over-404 precedence and id parsing (section 6). Minor. REQ/BR: REQ-004, BR-007, REQ-010.**
Acceptable and conventional: the requirements do not rank the two for an invalid body sent to a missing id. It is an implicit decision, so record it as an AD item and test it (PUT with invalid body to missing id returns 400, valid body returns 404). Also unspecified: a non-numeric id returns 400, but BR-007 says a note that does not exist returns 404; an id above `Long.MAX_VALUE` also fails type conversion (400), while 0 and negative ids return 404. Fix: add these to the API table and tests. Mapping 415 to 400 (section 7.2) is a deviation from HTTP semantics driven by BR-004; acceptable, but note it as intentional.

**F-11 Gson kept but unused (AD-08, R-05). Minor, human decision. CON-007.**
Keeping it is the lowest-risk reading of CON-007 ("keep the existing Gson version") and avoids needing approval to remove a dependency. Cost: a dead dependency and, on the classpath with Jackson, an unused Gson auto-configuration (Boot prefers Jackson by default, so behaviour is unchanged). Do not switch the MVC mapper to Gson just to use it (worse tooling for records and validation). Recommended: keep unused, mark it in the changelog as a candidate for removal, let the user decide later. Optionally add a test that asserts the response is produced by Jackson to prevent accidental mapper changes (low value).

**F-12 REQ-009 timing test and list scalability. Minor. REQ/CON: REQ-009.**
A single in-memory call under 2000 ms proves little and ignores file-DB cost; it is also timing-based and can be flaky on busy machines (R-08 acknowledged). The unbounded `GET /api/notes` (no paging) is fine for personal-scale data; at a few thousand notes the response is a few MB at most, still well within 2 s. Fix: run the timing test against a file DB in `@TempDir`, seed a realistic number of notes (for example 1000), keep the 2 s bound, and document "no pagination, by design, single user".

**F-13 Error and input edge cases. Minor. REQ/BR: REQ-006, BR-004.**
(a) Jackson coerces scalars to String by default, so `{"title": 123}` is stored as "123" and `{"title": true}` as "true"; decide whether that is acceptable or disable `ALLOW_COERCION_OF_SCALARS` for strictness. (b) The message for unreadable JSON must be generic; do not echo Jackson parser internals. (c) Duplicate JSON keys or very large bodies: bounded by Tomcat defaults (`maxPostSize` does not apply to JSON), so consider `server.tomcat.max-swallow-size`/`spring.codec.max-in-memory-size` or a body-size check; low risk on loopback. (d) A DB CHECK failure would surface as 500; it should be unreachable, and a test should prove the Java rules fire first.

**F-14 UI details. Minor. REQ/BR: BR-005, BR-006, REQ-008, REQ-012.**
(a) The static test that checks `app.js` "references `confirm(`" is weak evidence for BR-006; keep the manual checklist as the real evidence and say so in the plan. (b) Disable Save while a request is in flight; the old design handled double-submit, the new one creates duplicates on a double click. (c) Clarify that the empty state is shown only after a successful empty list (not during loading or on error). (d) Give the user the URL `http://127.0.0.1:8080/` in 12.4 instead of `localhost`, as `localhost` may resolve to `::1` first on some machines while the server listens on IPv4 loopback only.

**F-15 Smaller maintainability items. Minor.**
(a) `@Transactional` on single-statement operations is unnecessary; keep it only where more than one statement runs. (b) `NoteNotFoundException` package: pick `service` and stay consistent. (c) `spring-boot-starter-test` pulls JUnit 5.12.2 transitively; the junit-bom first approach resolves it, so keep the planned `mvn dependency:list` check (R-02) and also check `mvn dependency:tree` for `junit-platform-*` and `mockito`/`byte-buddy` versions. (d) Port 8080 in use: state the expected failure and the override property.

## 4. Specific challenges, answered

1. Boot 3.5.16 plus `junit-bom` 5.14.4 ordering: mechanically correct (see F-02), and the only line that keeps CON-007 intact given the architect's Boot 4 finding. The weakness is the support-status framing (F-01) and incomplete parent-less pom (F-02). Alternatives: (A) Boot 3.5.16 as proposed; (B) Boot 4.x with JUnit 6.0.3, which needs the user to relax CON-007 for JUnit; (C) Boot 4.x kept on JUnit 5.14.4 by not using Boot or Spring test support (plain JUnit, standalone MockMvc, hand-written fakes). Option C is speculative and untested; I flag it only as something to evaluate if the user wants a supported Boot line without changing JUnit.
2. Replace versus migrate: replacement is justified (F-07), provided deletion is a separate reviewable task and the old DB question is asked.
3. New DB path `./data/notes-v2`: sound; it is a relative path, so it depends on the working directory. Specify running from the project root, or make it absolute via a documented property.
4. Gson unused: acceptable (F-11).
5. Newest-first ordering and untrimmed values: acceptable design choices not contradicting the requirements (F-08); newest-first is a stable choice for `id DESC`.
6. 400 over 404 and CHECK versus Bean Validation: see F-10, F-08 and F-09. The DB constraints are only a backstop and are weaker than the Java rules.
7. Unverified `repackage`: see F-02.

## 5. Security checklist

| Item | Status |
|---|---|
| 127.0.0.1 binding | Present. Not sufficient alone (F-04). |
| XSS | `textContent` rendering and JSON responses are correct. Add CSP and `nosniff` (F-04). |
| SQL injection | Parameterised `JdbcClient` only. Adequate. |
| Input validation | Bean Validation plus type checks. See F-08, F-09, F-13. |
| H2 console off, no actuator | Present. Add an assertion test that `/h2-console` returns 404. |
| Error leakage | Generic 500 body, details logged. Good (F-06 for mapping). |
| Secrets | None in config. Good. |
| CSRF/CORS | Not needed for JSON-only same-origin with the Host check in place. |

## 6. Risks (carried forward and new)

- R-01 (open): Boot 3.5 outside open-source support; Java 26 outside documented range (F-01).
- R-new-1: untested parts of the Java 26 plus Boot 3.5 test stack (F-05).
- R-new-2: DNS rebinding against the local app if F-04 is not accepted or implemented.
- R-new-3: tests polluting production data if F-03 is not fixed.
- R-04 (old DB invisible) stays, to be raised with the user.

No risk is concealed. Nothing in this review was executed.

## 7. Items for human decision at Gate 2

1. Boot line: accept 3.5.16 (works on JDK 26.0.2 in practice, believed outside open-source support and outside its documented JDK range) or relax CON-007 for JUnit 6 and move to Boot 4.x. Recommendation: accept 3.5.16 for now, record the risk, and plan an upgrade.
2. Approve the revised `pom.xml` (BOM import order, `-parameters`, plugin execution or run-only mode).
3. Approve deleting the previous implementation, tests and UI (AD-01), and say whether the old `./data/notebook` data matters.
4. Gson: keep unused (recommended), use, or remove.
5. Security hardening: approve the Host-header filter and CSP (recommended) or accept the DNS-rebinding risk.
6. Character counting (F-09) and whitespace rules (F-08): accept documented UTF-16 counting and untrimmed storage, or ask for code-point counting.

## 8. Required corrections for the architect (iteration 2, addendum only)

1. F-01: restate Java 26 and Boot 3.5 support honestly; reword "Verified".
2. F-02: complete the pom proposal (`-parameters`, explicit path-variable names, plugin execution or drop `java -jar`), and add a packaging and run smoke-test task.
3. F-03: specify the test datasource override and a guard test.
4. F-04: add the Host filter, CSP and headers to the design and tests (or request risk acceptance).
5. F-05: add a Java 26 stack spike as the first plan task, with a no-Mockito fallback.
6. F-06: specify that the advice extends `ResponseEntityExceptionHandler`, with 405 and unknown-path tests.
7. F-08 to F-10, F-13, F-14: add the stated decisions and boundary tests. Minor items can be handled in the plan.

## 9. Final recommendation

Approve with conditions. The design is sound for the approved requirements and contains no Blocking finding. The six Major findings are specification gaps that are cheap to close; none changes the component structure. Planning should not start until the architect submits the iteration 2 addendum (or the user waives specific Major items) and the user decides the Gate 2 items in section 7. If three iterations pass with Majors unresolved, escalate to the user.

Next agent: `architect` (iteration 2 addendum), then `implementation-planner`.

---

## 10. Iteration 2 (of max 3)

Date: 2026-12-10. Inputs re-read: `01-requirements.md`, `03-architecture.md` (iteration 2, Addendum 1 = section 17), `pom.xml`, `state.json`. Read-only. I ran no build or test. I did read the Boot 4.2.0 artifacts in the local Maven repository (`~/.m2`) to check the architect's version claims.

Two direct user decisions are treated as decided: (a) Spring Boot 4.x with CON-007 relaxed (JUnit 6 and Boot-managed versions), Java stays 26, deletion of old code approved, no manual tests; (b) Playwright for Java (test scope, including its browser download) is approved for automated UI tests. Decision (b) arrived after the architect submitted and is not yet in the architecture (it still lists it as Gate 2 decision 8, R-13, A1.12).

Iteration 2 status: `approved` with conditions (verdict approve-with-conditions). 0 Blocking, 1 Major (N-01), 7 Minor. All six iteration 1 Major findings are resolved at design level. No third iteration is needed if the conditions in 10.7 are carried into the plan. Gate 2 approval is the user's and is not given here.

### 10.1 Status of F-01 to F-06

| Finding | Status | Evidence checked | Residual |
|---|---|---|---|
| F-01 Boot line and support wording | Resolved (decision plus honest wording) | Sections 3, 12.1, A1.1 and R-01 no longer say "Verified"; they say "observed" and "official support unconfirmed". The local Maven repo holds `spring-boot-starter-parent` 4.2.0 and its BOM. The BOM pins the versions the architect lists: Spring Framework 7.1.0, Tomcat 11.0.27, Hibernate Validator 9.1.6.Final, Jackson 3.1.8, JUnit Jupiter 6.1.3, Mockito 5.24.0, H2 2.5.252 (same as the project's). I could not confirm Boot 4.2's published JDK range either. | R-01 stays (Medium to Low): JDK 26 unconfirmed against the documented range. `01-requirements.md` (CON-007, CON-008) and `state.json` still carry the old wording (N-07). |
| F-02 Pom completeness | Resolved | The Boot 4.2.0 parent sets `maven.compiler.release=${java.version}` (default 17) and compiler `<parameters>true</parameters>`. The project's own `maven.compiler.release` 26 overrides the parent's property, so Java 26 is kept. `-parameters` is real. Explicit `@PathVariable("id")` is a second guard. Starters `webmvc`, `webmvc-test`, `jdbc`, `jdbc-test`, `validation` exist in the local repo. | The plugin must be declared in `<build><plugins>` for `repackage` to bind (the parent only manages it). A1.2 item 4 reads as "declare it"; the plan must say so. `spring-boot:run` was not run in the spike (plan covers it). The pom's explicit compiler 3.15.0 and surefire 3.5.4 differ from the parent-managed versions used in the spike; A1.2 item 2 leaves this to the plan (acceptable if the plan verifies the chosen combination). |
| F-03 Test DB isolation | Resolved | A1.3: `src/test/resources/application.properties` with `jdbc:h2:mem:${random.uuid}`, plus a guard test. The parent filters resources with `@` delimiters, so `${random.uuid}` is not mangled by Maven. | The test file shadows the main file completely, so every needed property must be restated (A1.3 says so). The guard's "no new `data/notes-v2*` file" check misleads if a real DB already exists (N-06). |
| F-04 Host/Origin hardening | Resolved in design, pending Gate 2 | A1.4 specifies Host allow-list, CSP, nosniff, no-store, Origin check, no inline JS, tests. See 10.4. | User has not yet approved AD-16. Spec gaps in N-03. |
| F-05 Stack spike | Resolved | A1.5: TASK-001 on the real pom, with fallback. The architect's throwaway spike (5 tests on 4.2.0 and 4.1.3, packaged run) is evidence only, as stated. | Playwright must be added to the spike (10.3). Exception mapping, Jackson 3 coercion and Hibernate Validator 9 stay untested until TASK-001 (R-11). Accepted. |
| F-06 Catch-all mapping | Resolved | A1.6: `GlobalExceptionHandler extends ResponseEntityExceptionHandler`, `handleExceptionInternal` override, final `Exception` handler, tests for 405, 404, 406, malformed JSON, wrong media type, bad id, 500 and recovery. | Naming clash and the 415 override detail (N-04). |

F-07 to F-15: folded into A1.7 and A1.8 as decisions, tests or plan hints. Adequate, with the inconsistencies noted in 10.2.

### 10.2 Boot 4.2.0 pom proposal: coherence and stale text

Coherent: parent 4.2.0, `maven.compiler.release` 26 kept, starters as listed, explicit `junit-jupiter` 5.14.4 removed (JUnit 6.1.3 arrives through the test starters), H2 2.5.252 kept (the Boot BOM already manages 2.5.252, so the explicit version is redundant but harmless and honours CON-007), Gson 2.15.0 kept (the BOM manages 2.14.0, so the explicit version wins; it stays unused, AD-08). Effective versions in A1.1 match the BOM I read.

Stale or inconsistent text still in `03-architecture.md` (the addendum says it wins, but the planner reads the whole file):

1. Section 12.2 still holds the full Boot 3.5.16 `junit-bom` XML and the old "Keep unchanged ... JUnit 5.14.4" text; 12.1 holds the 3.5.16 table. Both are labelled history. Risk: a developer copies the wrong block. Collapse to a two-line pointer to A1.1 and A1.2.
2. Section 16 is the old decision list (Boot 3.5, junit-bom). Labelled superseded. Same advice.
3. Section 11 "Performance" row says in-memory H2, single call; A1.7 (F-12) says file DB in `@TempDir`, 1000 notes. Conflict.
4. Section 11 "Static UI" row, section 14 R-13 and A1.12 treat the browser library as open. It is now decided (Playwright).
5. A1.12's package-structure test says "`controller` does not touch `persistence`". There is no `controller` package; the controller lives in `web`.
6. Sections 5, 7.2 and 15 (BR-001, BR-002) say `@NotBlank`; AD-17 and A1.7 recommend a custom Unicode-aware non-blank constraint (pending Gate 2).
7. Section 5 row for `NoteNotFoundException` still says "`service` (or `model`...)"; A1.8 says section 5 was amended to `service`. It was not.
8. Section 12.3 and R-03 say deletion "needs human approval at Gate 2". The user has approved it. A1.11 already treats it as decided.
9. AD-08 offers `spring.mvc.converters.preferred-json-mapper=gson` as an alternative. That is a Boot 3 property name; I did not verify it under Boot 4 (Jackson 3). It is a rejected alternative, so harmless, but should not be offered.
10. Section 9 says Spring sets `X-Content-Type-Options: nosniff` for static resources by default. I believe that comes from Spring Security, which is not in the design, and I could not verify it. The design is safe regardless because `LocalRequestFilter` sets the header. Remove the claim.
11. Outside sections labelled history and A1, I found no remaining Boot 3.5 or manual-test text. `state.json` still shows `design_review: 0` (orchestrator bookkeeping).

### 10.3 Automated-only testing and the Playwright decision

Coverage by requirement without a browser (A1.12 as written):

| Requirement | Without a browser (MockMvc, real-port `HttpClient`) | Playwright needed |
|---|---|---|
| REQ-001, 004, 006, 007, 009, 010, BR-001..004, BR-007, BR-008 | Adequate: backend contract, validation, restart, timing, recovery are all testable. | No |
| REQ-002, BR-005 empty state | API returns `[]` only. The element and its visibility logic are not exercised. | Yes |
| REQ-003 view details | API only. Detail panel not exercised. | Yes |
| REQ-005, BR-006 confirm | Source-pattern test only: proves a string exists, not that cancel sends no request. It can pass while the behaviour is wrong or dead. | Yes |
| REQ-012 | Depends on BR-006 in the UI. Same limit. | Yes |
| REQ-006 message shown to the user, input kept on 400 | API message only. | Yes |
| REQ-008, REQ-011 | Qualitative. Static assertions are hygiene guards, not evidence of usability. | No |
| REQ-013 | No evidence at all. | Yes |

A1.12 was honest about its limit but understated the gap: it names BR-005, BR-006 and REQ-013; the gap also covers REQ-003, the REQ-006 UI messages and REQ-012. With Playwright approved the gap closes, provided the edits in 10.3.2 are made. The `confirm(` source-pattern assertion becomes a cheap guard, not BR-006 evidence.

#### 10.3.1 Is Playwright for Java sufficient?

Sufficient for BR-005, BR-006, REQ-002, REQ-003, REQ-006 (UI), REQ-012, and a reasonable approximation of REQ-013. Points to settle:

- Dialogs: Playwright auto-dismisses dialogs unless a handler is registered. `page.onDialog` can accept or dismiss `confirm()`, and a request listener or route counter proves that cancel sends no `DELETE`. Both BR-006 branches are testable. Also assert the note is still listed after cancel and gone after accept.
- Determinism: web-first locators and assertions (auto-waiting), no sleeps, fresh in-memory DB per test class, unique titles, state reset through the API. Headless is the default.
- Server: `@SpringBootTest(webEnvironment = RANDOM_PORT)`, base URL `http://127.0.0.1:<port>/`. Use `127.0.0.1`, not `localhost` (IPv4-only listener, A1.9). The Host filter must take the allowed port from the actual local port, not from `server.port` (0 under RANDOM_PORT). Add a test for that.
- CSP: browser tests are the right place to assert there is no CSP violation and no console or page error on load and during the CRUD scenario (`console` and `pageerror` events). This catches an inline handler that a grep misses.
- REQ-013 wording: the requirement says latest stable Chrome, Edge and Firefox. Playwright's bundled Chromium and Firefox are builds tied to the Playwright version (the Firefox is a patched build; the Chromium is not branded Chrome). They are not "latest stable Chrome/Firefox". For branded Chrome and Edge, Playwright can use installed browsers via `setChannel("chrome")` or `"msedge"`. On this machine I saw Edge and Chrome under their usual Program Files paths, and a Playwright cache at `%LOCALAPPDATA%\ms-playwright` containing `chromium-1243`, `firefox-1543` and `webkit-2359`, so earlier Playwright use exists. I found no Playwright Java artifact in `~/.m2`. Recommend running the same scenario on Playwright Chromium, Playwright Firefox and channel `msedge` (and `chrome` if wanted), recording exact browser versions, and stating in the verification report that Chromium and Firefox are Playwright builds. A missing channel browser is skipped and recorded as skipped (the requirement's acceptance text allows this).
- Java 26: Playwright for Java and its bundled Node driver are not evidenced on JDK 26 here. Treat as unverified. Add to TASK-001: launch each browser headless against a RANDOM_PORT Spring test and run one assertion. Playwright Java depends on Gson, which interacts with the project's explicit Gson 2.15.0 (the project's declared version wins); check with `mvn dependency:tree`.
- Maven: Playwright is not in the Boot BOM, so its version must be declared explicitly (test scope). That is a pom change for Gate 2: the user approved the dependency, not a specific version. Pick a version whose browser revisions match the local cache if the user wants to avoid a fresh download; otherwise accept the download.
- Download: Playwright fetches browsers on first run into `%LOCALAPPDATA%\ms-playwright` (or `PLAYWRIGHT_BROWSERS_PATH`) from Playwright's CDN. The user approved this. Record the risks: size and time on first run; behind a proxy or offline, `mvn test` fails with an environment error rather than a test failure; an external binary fetch on a work machine (security.md: this carries no employer data, but state it in the verification report).
- Failure semantics (important): UI tests must not silently skip when a bundled browser cannot launch, or `mvn test` can go green with zero UI coverage. Recommend: Chromium and Firefox are required and fail loudly; only channel browsers (Edge, Chrome) use `Assumptions` to skip, and the verifier lists every skipped browser. Tag UI tests (for example `@Tag("browser")`) so their count is reported separately. Any surefire grouping or profile is a build change and needs approval.
- Cost: seconds per scenario per browser. Keep one end-to-end scenario plus focused tests (empty state, cancel delete, accept delete, validation message, view). Share one `Playwright` and `Browser` per class; fresh `BrowserContext` per test.

#### 10.3.2 Architecture edits needed (for the architect; not made by me)

1. Section 3 (Tests row), 12.2 and A1.2: add Playwright for Java, test scope, explicit version chosen with `mvn dependency:tree` and a download check; mark user-approved.
2. Section 11: replace the "Static UI" row with a "Browser" row (Chromium, Firefox, channel `msedge`, optional `chrome`) covering BR-005, BR-006, REQ-002, REQ-003, REQ-006 UI, REQ-012, REQ-013; keep the static assertions as guards; add the failure semantics and tag convention. Update the Performance row to the file-DB version.
3. A1.12: rewrite the table and the "needs real browsers" paragraph; fix the package-test wording (`web`, not `controller`).
4. A1.5 and TASK-001: add the Playwright launch check on JDK 26.
5. A1.11 decision 8: move to "decided by the user"; replace with the open item on browser set and skip-versus-fail policy.
6. Section 14 and A1.10: replace R-13 with R-15 (10.5). Section 15: update REQ-013, BR-005, BR-006.
7. Clear the stale text listed in 10.2.

### 10.4 LocalRequestFilter and CSP design

Sound and proportionate: no new dependency; closes DNS rebinding (the realistic local-app attack) and clickjacking (`frame-ancestors 'none'`); adds defence in depth for stored XSS. CSRF is covered by the Origin check, by wrong content types returning 400, and by cross-origin `PUT`/`DELETE` needing a CORS preflight that is never granted. `default-src 'self'` allows same-origin `fetch`, blocks inline script and `style=` attributes (A1.4 already forbids them), and does not affect `confirm()`.

Gaps to close in the plan (N-03):
- State behaviour for a missing `Host`, a `Host` without a port, mixed case and `[::1]` (suggest: reject missing; accept only exact allow-list entries, case-insensitive; port must equal the actual local port).
- The allow-list is configurable (`notes.allowed-hosts`) but the port must come from the real local port, or the filter breaks with `--server.port` overrides and RANDOM_PORT tests.
- `Origin: null` and mismatching scheme or port: reject on state-changing methods; compare scheme, host and port.
- Errors raised in a servlet filter do not reach `GlobalExceptionHandler`. The filter must write the error JSON itself, or delegate to the error path. Say which.
- Tests: the JDK `HttpClient` cannot set a custom `Host` header by default (restricted), so hostile-Host tests need MockMvc (`.header("Host", ...)`) or a raw socket. MockMvc sends no `Host` unless set, so tests must set it explicitly for allowed cases. Confirm in TASK-001 that `@WebMvcTest` picks up the `Filter` bean.
- Add a test that 404 and 400 responses also carry CSP and nosniff.
- Side effect: access through a machine name, other port mapping or reverse proxy returns 400. Intended; document it (R-16).

### 10.5 Risks R-10 to R-14, and additions

| ID | Assessment |
|---|---|
| R-10 DNS rebinding if AD-16 declined | Correctly conditional. Recommend approving AD-16. |
| R-11 untested stack parts | Fair. Bounded by TASK-001. |
| R-12 tests polluting production data | Mitigated by AD-15, with the N-06 caveat. |
| R-13 UI evidence limited | Superseded by the Playwright decision; replace with R-15. |
| R-14 Boot 4 newer than docs | Fair. TASK-001 must pin Jackson 3 and Spring 7 behaviour (error shape, coercion). |
| R-01 JDK 26 support unconfirmed | Stays; a user-accepted risk, not a design defect. |
| New R-15 | Browser tests: first-run download, proxy or offline failure, Playwright on JDK 26 unverified, slower `mvn test`, bundled Chromium and Firefox are not branded stable builds. Medium. Mitigation in 10.3.1. |
| New R-16 | Host filter rejects legitimate access through other host names or ports. Low, documented. |
| New R-17 | Mockito dynamic-agent warning on JDK 26 may become an error in a later JDK (A1.1 mentions it; list it as a risk). Low; fallback in A1.5. |

### 10.6 New findings (iteration 2)

| ID | Severity | Finding | Fix |
|---|---|---|---|
| N-01 | Major | The architecture does not reflect the Playwright decision. R-13, A1.12, section 11 and A1.11 decision 8 still describe UI behaviour as unevidenced or undecided; the UI gap also covers REQ-003, REQ-006 (UI) and REQ-012, which A1.12 omits; skip-versus-fail for missing browsers is undefined (a green build could have zero UI coverage). | Edits in 10.3.2 and the failure rules in 10.3.1. Major because the planner cannot write UI test tasks without them. |
| N-02 | Minor | Stale and inconsistent text, 10.2 items 1 to 10. | Architect errata, or a resolution table in the plan. |
| N-03 | Minor | `LocalRequestFilter` spec gaps (10.4). | Add to A1.4 or the plan task. |
| N-04 | Minor | The error record `ErrorResponse` clashes with `org.springframework.web.ErrorResponse`, which `ResponseEntityExceptionHandler` and Spring 7 use. Mapping 415 to 400 means overriding the specific handler (or changing status inside `handleExceptionInternal`), not only the generic override. | Rename (for example `ApiError`); state the override approach. |
| N-05 | Minor | Playwright version and the JDK 26 launch are unverified; the version is not chosen. | TASK-001 item; choose at plan time. |
| N-06 | Minor | The "no new `data/notes-v2*` file" guard misleads if a real DB already exists. | Compare existence plus modified time before and after, or assert on the datasource URL only. |
| N-07 | Minor | `01-requirements.md` (CON-007 "keep JUnit version", CON-008 "verify Java 26 support") and `state.json` do not record the user's decisions. I did not edit them (requirements are not mine to change). | Orchestrator records decisions in `state.json`; requirements-analyst adds a dated note on the CON-007 and CON-008 relaxation, or the plan cites the user decision as authority. |
| N-08 | Minor | REQ-008 and REQ-011 acceptance is qualitative review, which sits awkwardly with "no manual tests". | Report them in verification as "reviewed", not "tested". No design change. |

Counts: Blocking 0, Major 1 (N-01), Minor 7 (N-02 to N-08).

### 10.7 Conditions carried forward

1. The planner treats Addendum 1 as authoritative and opens the plan with a resolution table for the stale items in 10.2.
2. The architect makes the 10.3.2 edits before Gate 2 is requested (small; recommended), or the plan includes them as a task.
3. TASK-001 covers: real pom, `@WebMvcTest`, `@JdbcTest`, Bean Validation, exception mapping, Jackson 3 coercion, `mvn dependency:tree`, and a headless Playwright launch of Chromium, Firefox and `msedge` on JDK 26.
4. Browser tasks are marked blocked until the pom change (with the Playwright version) is approved at Gate 2.
5. The verification report lists browsers actually run with versions, skipped browsers, and states that Chromium and Firefox are Playwright builds.

### 10.8 Items for human decision at Gate 2 (final list)

Already decided by the user (record, do not re-ask): Boot 4.x with JUnit 6, CON-007 relaxed, Java 26; deletion of old code; no manual tests; Playwright test-scope dependency with browser download.

Open:
1. Boot 4.2.0 (recommended) or 4.1.3, and acceptance that official JDK 26 support is unconfirmed (R-01).
2. Approve the pom change: Boot parent, new starters, removal of explicit JUnit 5.14.4, plugin declaration, Playwright with an explicit version, and whether to keep the explicit compiler 3.15.0 and surefire 3.5.4 or let the parent manage them.
3. Old `./data/notebook`: any notes to keep; approve `./data/notes-v2` and no migration (R-04).
4. Gson: keep unused (recommended), use, or remove.
5. AD-16: LocalRequestFilter, CSP, nosniff, no-store, no inline JS (recommended), or accept R-10.
6. AD-17: UTF-16 length, untrimmed storage, custom Unicode-aware non-blank constraint (recommended) or default `@NotBlank`.
7. Strict JSON scalars; optional body-size limit; Mockito `argLine` only if the spike needs it.
8. Browser set and failure policy: Chromium and Firefox required, Edge and Chrome by channel skip-if-absent (recommended) versus all required; UI tests in default `mvn test` with a tag (recommended) versus a separate profile (needs surefire change approval).

### 10.9 Final recommendation (iteration 2)

Approve with conditions. The six Major findings from iteration 1 are resolved at design level; the Boot 4.2.0 proposal is coherent and its version claims match the BOM I inspected; the filter and CSP design is sound; automated-only testing is adequate for the backend and, with the approved Playwright dependency, for the UI once the architecture is updated (N-01). No Blocking findings. Next agent: `architect` for the small errata and Playwright edits (before Gate 2 is requested; no further review iteration needed unless the design changes), then `implementation-planner`.

---

Update (run 20261215-023242): the idempotency table mentioned in F-07 was reintroduced in a simpler form (optional `Idempotency-Key` header, 24-hour key table, 409 on conflicting content). See `docs/runs/20261215-023242/04-design-review.md` for that review (approved at iteration 2).
