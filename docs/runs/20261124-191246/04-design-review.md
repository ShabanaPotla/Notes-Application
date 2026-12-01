---
run_id: "20261124-191246"
stage: design-review
agent: design-reviewer
status: approved
verdict: approved with conditions
inputs:
  - docs/runs/20261124-191246/01-requirements.md
  - docs/runs/20261124-191246/03-architecture.md
  - CLAUDE.md
  - .claude/rules/
  - pom.xml
  - .gitignore
iteration: 2
created: "2026-11-25"
---

# Design Review

## 1. Review Summary

Reviewed `03-architecture.md` (iteration 1) against `01-requirements.md` (REQ-001..028, A-001..A-009), CLAUDE.md and `.claude/rules/*`.

Verdict: **approve with conditions** (review status `changes_requested`, because three blocking findings need a small architect revision; no redesign is needed).

The architecture is sound, proportionate and well traced. Every requirement is mapped, the layering is clean, out-of-scope features are excluded, and the security model fits a localhost-only single-user app. The idempotency design (database unique constraint as the guard) is the right core idea.

Three items must be fixed before Gate 2 because they would cause defects or an incomplete approval request:

- F-01 (High): the H2 connection lifecycle contradicts itself. Connection-per-operation breaks in-memory test databases and forces repeated open/close of the file database.
- F-02 (Medium): the idempotency design is correct in principle but under-specified at the points where concurrency bugs occur.
- F-03 (Medium): open questions OQ-2, OQ-3, OQ-4 and OQ-5 are mis-framed, and the Gate 2 approval list is incomplete.

Everything else is non-blocking and can be carried into the plan.

Environment evidence gathered (read-only, no build run):

- `java -version`: 26.0.2 (Oracle HotSpot).
- IntelliJ-bundled `mvn -v`: Apache Maven 3.9.16, runs on JDK 26.0.2. So Maven itself starts on this JDK.
- `pom.xml`: `maven.compiler.source/target` 26, no dependencies, no plugin versions.
- `.gitignore`: has no `data/`, `*.mv.db`, `*.trace.db` or `*.lock.db` entries.
- `git log`: no commits exist yet. `src/` holds only `Main.java`. No `data/` directory exists.
- `state.json` records that no overrides of A-001..A-009 were recorded, so the defaults are approved as written.

Not verified (cannot be without building): whether the default `maven-compiler-plugin` and `maven-surefire-plugin` that Maven 3.9.16 binds accept release 26, and H2 2.x on JDK 26. The architecture correctly states both as unverified (R-01, R-02).

## 2. Requirement Coverage

All 28 requirements appear in section 15 of the architecture and map to a real component. Coverage is complete.

| Area | Result |
|---|---|
| REQ-001..018 functional | Covered. Gaps are in detail only: REQ-007 (see F-09), REQ-003 (see F-02) |
| REQ-019..025 non-functional | Covered. They rely on proxy measures and manual checks (R-08), which is honest |
| REQ-026..028 constraints | Covered. Localhost bind and no pom change are explicit |
| A-001..A-009 | All used. A-006 timestamps are an addition beyond the stories, accepted with the defaults |
| Out-of-scope items | None introduced (no search, tags, pagination, export, auth) |
| Beyond-requirement additions | Idempotency-key table, key cleanup, Host/Origin guard, CSP: justified by REQ-003 and REQ-021/023/026, except key cleanup (F-11) |

## 3. Review Checklist

| Area | Status | Comments |
|---|---|---|
| Requirement coverage | Pass | Every REQ mapped. Minor detail gap on REQ-007 (F-09) |
| Correctness | Conditional | F-01 connection lifecycle, F-05 code-point vs H2 length semantics |
| Security | Pass with notes | Localhost bind, Host/Origin, content-type, XSS, prepared statements are sound. Hardening in F-04, F-07 |
| Maintainability | Pass | Layering and package split are clear. Mildly heavy for about 15 classes (F-11) |
| Scalability | Pass | Single user. Full list without pagination is acceptable (D-13) |
| Reliability | Conditional | Startup fail-fast is good. Needs shutdown/close handling (F-01), slow-client note (F-10) |
| Testing | Pass with notes | Testable design. In-memory H2 setup flaw (F-01), concurrency test needs deterministic design (F-02) |
| Dependencies | Pass | Only H2 and JUnit 5. Hand-written JSON is a deliberate trade-off (F-08) |

## 4. Findings

Blocking findings must be resolved in an architect revision before this review can be approved.

| Finding ID | Severity | Blocking | Description | Evidence | Recommendation |
|---|---|---|---|---|---|
| F-01 | High | Yes | H2 connection lifecycle is inconsistent and will break tests and add latency | Section 8 says tests use `jdbc:h2:mem:<unique-name>`, and D-09 says a "JDBC connection per operation... embedded H2 connections are cheap". An H2 in-memory database is destroyed when its last connection closes unless `DB_CLOSE_DELAY=-1` is set, so each operation would see an empty database. For a file database, closing the last connection closes and later reopens the MVStore file, so the "cheap" claim is wrong. The persistence-across-restart test also needs the first instance to close the database explicitly | Specify: URL option `DB_CLOSE_DELAY=-1` for both modes, per-operation connections kept (needed because create uses a transaction, so one shared connection is unsafe), and a `Database.close()` that issues `SHUTDOWN` or closes the pool-less holder. Wire it into a JVM shutdown hook and into test teardown. State that the restart test calls close before reopening. Alternative: keep one held "keeper" connection open for the DB lifetime, separate from the operation connections |
| F-02 | Medium | Yes | Idempotency design is correct in principle but under-specified where concurrency bugs occur | Section 10: "INSERT note then INSERT idempotency_key... if the key insert hits the unique constraint... rolled back, the stored note is loaded". Gaps: (a) the loser of a race may not get a duplicate-key error at once; H2 blocks until the winner commits, and on lock timeout throws a different error (SQLState 50200), not 23505; (b) the replay read must happen after rollback and in a new transaction or a fresh read; (c) `payload_hash` is undefined (what is hashed, in what form, so `("a\nb","c")` and `("a","b\nc")` must not collide); (d) a failed insert still consumes an auto-increment id, which is harmless but should be stated; (e) client key lifecycle: after a lost response the user may edit and resubmit with the same key and get a confusing 409; (f) deleting a note cascades its key, so a late retry after delete would recreate the note, a small gap against REQ-003 that is acceptable but should be stated; (g) the parallel same-key API test in section 11 needs a deterministic design (for example a CountDownLatch start barrier, N threads, assertion of exactly one row and all responses 201 or 200 with one note id) | Specify: map by SQLState `23505` to replay, treat lock-timeout as 503 or retry once, define `payload_hash` as SHA-256 over length-prefixed trimmed title and description, perform the replay lookup after rollback, define the UI behaviour on 409 (generate a fresh key and tell the user to resubmit), and document (f) as an accepted limitation. Add the latch-based concurrency test to section 11 |
| F-03 | Medium | Yes | Open questions are partly mis-framed and the Gate 2 approval list is incomplete | OQ-2 duplicates REQ-028 and section 12: it is an approval item, not an open question. OQ-3 (required Idempotency-Key) and OQ-4 (port 8080) are architect decisions with no user-visible effect; the architecture already justifies them. OQ-5 presents a choice (newer plugins vs lower Java) before any evidence exists; the correct first step is the empirical check in plan task 1 and it conflicts with approved A-002 if Java is lowered. Section 12 lists plugin pinning but does not state that exact H2/JUnit/plugin versions are decided and approved at Gate 2 rather than mid-implementation. A JSON-library decision is also absent (F-08) | See section 7 of this review for the corrected framing |
| F-04 | Medium | No | Host/Origin guard specification is loose in places | Diagram attaches `RequestGuard` only to `NotesApiHandler`. Section 9 says Origin "when it exists must match" and does not mention `Origin: null` (sent by sandboxed iframes and some redirects). Host check should apply to every request including static files, and must compare exact host and port. Content-type check must parse parameters (`application/json; charset=utf-8`). No `frame-ancestors` in the CSP | Apply Host check to all contexts. Reject `Origin: null` and any non-matching Origin on POST/PUT/DELETE. Match Content-Type by media type. Extend CSP with `frame-ancestors 'none'; base-uri 'none'; form-action 'self'`. Add `Cache-Control: no-store` on API responses. For tests with port 0, compute the allowed Host after bind |
| F-05 | Medium | No | Length limits counted in code points may disagree with the H2 column | Section 8: "limits apply to the trimmed value, counted in code points" while the column is `VARCHAR(100)`/`VARCHAR(2000)`. Whether H2 2.x counts UTF-16 units or code points for column length was not verified in this review. If it counts UTF-16 units, a 100-emoji title passes the validator and fails the insert with a 500, which violates REQ-014/021 | Add a repository and API test at exactly 100 and 2000 supplementary-plane characters. If it fails, size the columns larger than the validator limit (for example 4x) and keep the validator authoritative. Also define "whitespace" as `String.strip()`/`isBlank()` semantics, since H2 `TRIM` removes only spaces and the CHECK constraint is therefore weaker than the validator (acceptable as defence in depth, but state it) |
| F-06 | Medium | No | `.gitignore` handling and H2 data location | Current `.gitignore` has no database patterns. Section 8 proposes `data/`, which as an unanchored pattern also ignores any directory named `data` anywhere (for example `src/main/resources/data`). `./data/notebook` is relative to the working directory, so running from another directory creates a second database elsewhere. `notebook.db.path` is concatenated into the JDBC URL, so a value containing `;` can inject H2 settings such as `INIT=` (low risk since only the local user sets it). No commit exists yet, so a premature `git add .` is the real risk to personal data | Use anchored `/data/` plus `*.mv.db` and `*.trace.db`; drop `*.lock.db` (obsolete H2 1.x file). Make the `.gitignore` edit the first plan task and have verification check that `git status` shows no database files, as R-06 already says. Resolve the path to an absolute path at startup, log it, and reject paths containing `;` or `"`. Keep `./data/notebook` (explicit relative form, which H2 2.x requires) |
| F-07 | Low | No | Residual DNS-rebinding and local-process exposure not stated | Bind to 127.0.0.1 plus Host check is correct. Any local process or other local user can still call the API (no authentication by REQ-026). `localhost` may resolve to `::1` first on Windows, so browsers may fall back from `::1` to `127.0.0.1` with a small delay | Record in section 9 as accepted residual risk under REQ-026. Bind with an explicit `InetAddress.getByAddress(127.0.0.1)` rather than `getLoopbackAddress()`. Optionally accept `[::1]` only if the server also binds it (not recommended) |
| F-08 | Medium | No | Hand-written JSON codec is the one design choice with real defect risk | The codec parses attacker-influenced input in a security-relevant path. The doc sets its own fallback threshold (150 lines, R-04), which shows the architect considers it borderline. H2 and JUnit already need approval, so one more approved dependency is a small marginal cost | Keep the hand-written codec as the default (it honours A-003/REQ-028) but present it to the user at Gate 2 as an explicit choice with the Gson/Jackson alternative, instead of leaving it as an unannounced fallback. Require fuzz-style unit tests: nesting depth, huge strings, unpaired surrogates, duplicate keys, trailing data, `\u0000`, BOM |
| F-09 | Low | No | REQ-007 detail-panel refresh not specified | Section 15 says the UI re-fetches the list; REQ-007 also requires "any detail display" to show current data. After editing the note shown in the panel, or deleting it, the panel must refresh or close | State that after update the detail panel re-fetches the note, and after delete of the displayed note it closes. Add to the manual checklist |
| F-10 | Low | No | JDK `HttpServer` operational details | Contexts match by prefix (`/api/notes` also matches `/api/notesfoo`; `/` matches everything), trailing slashes and `HEAD`/`OPTIONS` need defined behaviour. There is no default request-read timeout, so a stalled client can hold one of the fixed pool threads. Chunked bodies need the bounded-read to work on the stream, not only on `Content-Length`. Handlers must always close the exchange | Define exact-match routing and 404/405 for the edge cases above, set the idle/read timeout system properties or document the limit, enforce the 32 KB cap on the stream, and add an API test for each. Acceptable risk for localhost |
| F-11 | Low | No | Mild over-engineering | 6 packages for about 15 classes; startup cleanup of keys older than 24 hours (no requirement, adds code and tests); duplicate rules in validator, column size and CHECK constraints (D-07); a hand-written fake repository plus in-memory H2 repository tests (justified for the "no DB call on invalid input" assertion, D-14) | Drop the 24-hour key cleanup (a few bytes per create is irrelevant here), or document it as optional. Consider folding `validation` into `service`. Keep the `NoteRepository` interface and the fake. Do not add more layers |
| F-12 | Low | No | Java 26 / Maven toolchain: risk is well framed but approval timing is off | Maven 3.9.16 starts on JDK 26.0.2 (verified with `mvn -v`). Plugin compatibility with release 26 is not verified. The pom uses `source`/`target`, not `release`, so javac 26 will warn that the system modules path is not set. JUnit 6 now exists; A-008 says JUnit 5, so a JUnit 6 choice would deviate from an approved assumption. No version numbers are given for any dependency or plugin | Keep plan task 1 as the toolchain smoke test. Ask Gate 2 to approve the pom change as a set: H2, JUnit 5 (state 5.x), pinned surefire and compiler plugin versions, optional `maven.compiler.release`. Add a documented fallback order: newer plugin versions first, Java 25 only with explicit approval. Use only the IntelliJ Maven path documented in R-01 and record it in the run instructions |
| F-13 | Informational | No | Lost updates and timestamps | Two browser tabs editing the same note produce last-write-wins; `updatedAt` could serve as an optimistic-lock token. Not required by any REQ | No action. Note as a known limitation in the PR package |
| F-14 | Informational | No | Nothing is committed yet | `git log` shows no commits, so replacing `Main.java` (boilerplate) cannot be recovered from history | No action needed because the file is trivial. Planner may note it |

## 5. Risks

Existing risks R-01..R-10 are accurate. Additional or changed risks:

| ID | Risk | Rating | Comment |
|---|---|---|---|
| R-11 | H2 lifecycle flaw (F-01) discovered late in implementation | High until fixed | Fix in the architecture, then it becomes Low |
| R-12 | Concurrency tests flaky if not latch-based (F-02) | Medium | REQ-025 requires deterministic tests |
| R-13 | Personal notes committed to a public GitHub repository before `.gitignore` is in place (F-06) | Medium | The first plan task and verification check already mitigate it. Gate 3 diff review is the last line of defence |
| R-14 | Toolchain compatibility is unverified (F-12, R-01, R-02) | Medium | Reported honestly. Needs plan task 1 evidence |
| R-04 | Custom JSON codec (F-08) | Medium | Rated Medium rather than a footnote |

## 6. Required Changes

Blocking, for architect iteration 2:

1. F-01: Rewrite the Database/connection description in sections 5, 8, 11 and D-09: `DB_CLOSE_DELAY=-1`, explicit close/`SHUTDOWN`, shutdown hook, restart test sequence.
2. F-02: Add the missing idempotency specification points (a) to (g), including SQLState mapping, hash definition, UI behaviour on 409, accepted limitation after delete, and a latch-based concurrency test.
3. F-03: Reframe the open questions as in section 7 below and extend the Gate 2 approval table (pinned versions, JSON choice, `.gitignore` entries).

Non-blocking, to be carried into the plan or folded into iteration 2 at the architect's discretion: F-04 to F-14. F-04, F-05, F-06 and F-08 should be tasks or acceptance checks in the plan.

## 7. Agreed Decisions

Assessment of the open questions and how they should be framed:

| OQ | Assessment | Reframing |
|---|---|---|
| OQ-1 | Correctly framed as a real user decision with a safe default | Keep. Add that Option A uses anchored `/data/`, is a `.gitignore` edit needing approval, and Option B keeps data outside the repo (safer against accidental commits, but harder to find and back up). Reviewer recommends Option A, since the `.gitignore` change is small and R-06 already covers verification |
| OQ-2 | Not an open question: it duplicates REQ-028 and section 12 | Move into the Gate 2 approval table as an approval item |
| OQ-3 | Architect decision, not a user question | Decide: required header, 400 if missing, because the only client is the bundled UI. Record as a decision |
| OQ-4 | Low value | Decide: default 8080, configurable via `notebook.port`, clear startup error if busy (already in R-10). Drop the question |
| OQ-5 | Premature and partly conflicts with approved A-002 | Replace by a contingency: plan task 1 runs the toolchain smoke test; only if it fails does the orchestrator escalate with evidence, offering newer plugin versions first, lower Java only with explicit approval |
| Missing | JSON codec vs library | Add as a Gate 2 decision (F-08) |

Agreed with the architecture (no change needed): layered monolith without a framework (D-01), JDK `HttpServer` as feasible for five endpoints (D-02), classpath whitelist for static files (D-03), 404 for all not-found cases (D-06), `window.confirm` for delete (D-11), 127.0.0.1 bind with Host/Origin/content-type checks (D-12), `PreparedStatement` everywhere, `textContent` only plus CSP, no Mockito (D-14), no pagination (D-13).

## 8. Final Recommendation

- Status: changes_requested
- Verdict: approve with conditions. The design is acceptable once F-01, F-02 and F-03 are corrected in one small architect revision. No rework of the layering or technology choices is needed.
- Iteration: 1 of 3
- Unresolved critical findings: 0
- Unresolved high findings: 1 (F-01)
- Unresolved medium blocking findings: 2 (F-02, F-03)
- Next agent: `architect` for revision, then `design-reviewer` for a short re-check of F-01 to F-03, then `implementation-planner`. Gate 2 remains pending; nothing has been implemented, no pom or Git change was made by this review.

---

# Iteration 2 (focused re-check)

Scope: re-check of F-01, F-02, F-03 against `03-architecture.md` iteration 2, plus a scan of the folded-in F-04..F-14 changes for new contradictions. Read-only review; no build was run, nothing else was modified.

## 9. Verification of Blocking Findings

| Finding | Result | Evidence in architecture iteration 2 |
|---|---|---|
| F-01 H2 connection lifecycle | Resolved | Section 8 "Connection lifecycle": `DB_CLOSE_DELAY=-1` in file and in-memory URLs; per-operation connections retained with a stated reason (transactional create); idempotent `Database.close()` issuing `SHUTDOWN`; shutdown hook stops server then closes DB; tests close in `@AfterEach`; restart test sequence closes A before opening B. D-09, section 5 `Database` row and section 11 are consistent with it. A repository test guards against data loss across operations |
| F-02 Idempotency specification | Resolved | Section 10: lock-timeout (SQLState 50200) distinguished from `23505`, retry once then `503 SERVICE_BUSY`, never treated as replay; replay lookup after rollback on a fresh connection; length-prefixed SHA-256 `payload_hash` defined; "key row missing" case retries create; 409 UI behaviour defined; late-retry-after-delete recorded as accepted limitation; id gap stated; latch-based N-thread test with bounded await in section 11. `503` added to the API table in section 7 |
| F-03 Open questions and Gate 2 list | Resolved | Section 16 keeps only OQ-1 (a real user decision, Option A recommended). OQ-2 is in the Gate 2 table, OQ-3 is D-15, OQ-4 is D-16, OQ-5 is replaced by the plan task 1 smoke test with escalation only on failure. Section 12 lists pinned H2, JUnit 5.x, surefire, compiler plugin, JSON codec choice, optional exec plugin and `.gitignore` entries as one approval set, and states versions are approved at Gate 2, not mid-implementation |

Non-blocking items F-04 to F-13 are folded in and traceable (section 17). Spot checks: Host check on all routes (sections 5, 9), `Origin: null` rejected, media-type parsing, extended CSP, anchored `/data/`, explicit IPv4 bind, exact-match routing with 404/405 rules, stream-level 32 KB cap, detail-panel refresh in sections 5, 6, 11, 15, and key cleanup dropped (D-17). No contradiction found between sections 4, 5, 8, 9, 10, 11, 12, 13, 15 and 17. The earlier "not yet re-checked" status line is now superseded by this review.

## 10. New and Remaining Findings (all non-blocking)

| Finding ID | Severity | Blocking | Description | Evidence | Recommendation |
|---|---|---|---|---|---|
| F-15 | Low | No | Status code for Host rejection is undefined, and `403` is not in the API error table | Section 9 specifies `403` for bad Origin; Host mismatch has no stated status. Section 7 table lists no `403` | Plan should fix one code (`403`, or `400`) for both Host and Origin failures and add it to the API test list and error codes |
| F-16 | Low | No | Concurrency test assertion can flake under lock timeout | Section 11 asserts every response is `201` or `200`, while section 10 allows `503` after a double lock timeout. H2 default lock timeout is short and eight parallel creates are the exact case that could hit it | Keep the test deterministic: state in the plan that a `503` is a test failure and verify with the real H2 default; if flakes appear, raise the test database lock timeout through the URL in test config only, not by weakening the assertion |
| F-17 | Low | No | UI treatment of `200` replay not stated | Section 7 returns `200` on replay and `201` on first create; section 5 only mentions success for create | Plan should state that `app.js` treats `200` and `201` identically (success message, list re-fetch, new key) |
| F-18 | Low | No | `SHUTDOWN` on the shutdown hook may race with in-flight requests | Hook stops the server with a short grace period, then closes the database | Acceptable. Plan should make `stop()` wait for the executor to drain up to the grace period before `Database.close()` |
| F-12 (carry) | Low | No | Toolchain compatibility (release 26 with plugins, H2 on JDK 26) is still unverified | R-01, R-02 | Plan task 1 smoke test with evidence recorded. Not an architecture issue |
| F-05 (carry) | Medium | No | H2 `VARCHAR` length semantics for supplementary characters unverified | R-13 | Becomes a required acceptance test in the plan; fallback is already specified |
| F-08 (carry) | Medium | No | Hand-written JSON codec | R-04, D-04 | Gate 2 explicit choice and fuzz tests already specified; carry as plan test tasks |

No critical, high or blocking findings remain.

## 11. Conditions for the Plan

The architecture is acceptable. The implementation planner must:

1. Make the `.gitignore` change task 1a and the toolchain smoke test task 1b, before any other work, with pinned versions proposed for Gate 2 approval.
2. Include acceptance tasks for F-05 (emoji boundary), F-08 (JSON fuzz cases), F-02 (latch concurrency test with `503` treated as failure), F-01 (data survives across operations, restart test with close before reopen), F-04 and F-10 (Host, Origin, routing, 405, 413 chunked).
3. Resolve F-15, F-17, F-18 as plan notes.
4. Present to the user at Gate 2: OQ-1, the pom and dependency set, JSON codec versus library, the `.gitignore` edit, and the accepted limitations (late retry after delete, last-write-wins, local-process access).

## 12. Final Recommendation (Iteration 2)

- Status: approved
- Verdict: approved with conditions (conditions are plan-level, none require an architecture revision)
- Iteration: 2 of 3
- Unresolved critical: 0. High: 0. Blocking medium: 0.
- Next agent: `implementation-planner`. Gate 2 (user approval of design-reviewed architecture and implementation plan) remains pending; no code, pom or Git change was made.

## 13. Gate 2b Addendum

Added after the user approved Gate 2 and Gate 2b. This is not a new review iteration and not a new verdict; the verdict in section 12 (approved with conditions, iteration 2 of 3) is unchanged.

- The architecture was changed by user-directed decisions, not by a reviewer finding: JSON codec is Gson 2.15.0 behind a strict adapter; exact versions H2 2.5.252, Gson 2.15.0, JUnit Jupiter 5.14.4, maven-compiler-plugin 3.15.0, maven-surefire-plugin 3.5.4, `maven.compiler.release` 26; columns `title VARCHAR(200)` and `description VARCHAR(4000)`; H2 file `./data/notebook`; limitations L-1..L-6 accepted (architecture section 18).
- **F-08 (carry) resolved** by the Gson choice: the custom parser no longer exists. A residual point is that Gson is lenient by default (unknown fields, duplicate keys last-wins, loose numbers), so strictness is now an adapter responsibility with required unit tests (plan TASK-006). These tests are the evidence for closing F-08; the design-reviewer did not re-inspect the adapter design.
- **F-05 (carry) confirmed** by the TASK-002 smoke test: H2 counts `VARCHAR(n)` in UTF-16 units (100 emoji failed in `VARCHAR(100)`). Fallback applied as specified: validation counts code points (100 and 2000), columns are `VARCHAR(200)` and `VARCHAR(4000)`, and emoji boundary tests remain required (TASK-005, TASK-008, TASK-015).
- Other findings and conditions in section 11 are unchanged.

