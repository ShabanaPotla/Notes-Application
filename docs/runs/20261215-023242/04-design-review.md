---
run_id: "20261215-023242"
stage: design-review
agent: design-reviewer
iteration: 2 of 3 (iteration 1 history kept below; iteration 2 appended at the end)
status: approved (iteration 2; iteration 1 was changes_requested)
reviewed:
  - docs/runs/20261215-023242/03-architecture.md
  - docs/runs/20261215-023242/01-requirements.md (Gate 1 approved, section 14)
  - src/main (all of it), src/test (file list, StaticUiGuardTest, PackageStructureTest, NotesUiBrowserTest excerpts), pom.xml not changed
created: "2026-12-15"
---

# Design Review: Notes Application (run 20261215-023242), iteration 1

Review status: **changes_requested**. Nothing here is approved. The architect's artifact was not edited. No tests were run; code claims below come from reading source.

## 1. Review summary

The architecture is sound in outline. Keeping the existing layered Spring Boot app, adding no dependency and making only three targeted changes (AD-02, AD-03, AD-04) is the right scale for this project. I checked the gap claims in section 14 against the code and they hold, with two corrections noted below. The design has three blocking weaknesses, all in the details of AD-02 and AD-04 and not in the overall approach:

1. AD-02 as specified silently loses an edit when a key is reused with different content (B-1).
2. AD-02's justification contains a factual error, and the necessity question (D-1) is not framed honestly enough for the user to decide (B-2).
3. AD-04 (title-only list) combined with AD-07 (keep search) leaves a search that matches text the user cannot see (B-3).

None needs a redesign. All can be fixed with edits to the architecture text, so I expect approval at iteration 2.

## 2. Verification of the architect's gap claims

| Claim | Verified? | Evidence |
|---|---|---|
| No success message on create/update/delete | Yes | `app.js` `save` and `deleteNote` only call `resetForm`/`loadNotes`; only `showAlert` (errors) exists |
| List shows title and description | Yes | `renderNotes` creates `.note-title` and `.note-description` |
| Only an in-flight `saving` guard for REQ-005, no server protection | Yes | `app.js` lines 22, 237-240; `NoteService.create` and `NoteController.create` have no key handling; `schema.sql` has only `note` |
| Idempotency was removed in the baseline rebuild | Yes | `CHANGELOG.md` lines 11, 14, 42 (key header, 409 gone) |
| 404 paths for update and delete exist | Yes | `NoteService.update/delete` throw `NoteNotFoundException`; `app.js` handles 404 |
| Delete confirm and cancel | Yes | `window.confirm("Delete this note?")` and early return; guarded by `StaticUiGuardTest.deleteAsksForConfirmation` |
| Search box is out-of-scope baseline behaviour | Yes | `#search` in `index.html`; `matchesNote` in `app.js` searches title and description; two browser tests (ENH-002) |
| Double-click is already covered | Yes, and under-stated by the architect | `NotesUiBrowserTest.s9DoubleClickingSaveCreatesExactlyOneNote` asserts exactly one POST and one row, so the Q-003 "double-click" half of REQ-005 is already met and tested |

Corrections to the architecture text: (a) section 14.1 and AD-02 say a second tab can create duplicates and that the new design covers it. It does not, see B-2. (b) section 5 says `app.js` gets a "title-only list"; the search function still reads descriptions, see B-3.

## 3. Requirement coverage

All 34 requirements are traced in section 16 and the statuses match what I saw in code. Out-of-scope items (timestamps, server-side search, paging) are correctly excluded; REQ-001..034 and CON-001..007 are covered. Coverage gaps in the design:

- REQ-005: covered only if AD-02 is fixed (B-1) or replaced by an explicit client-only decision (B-2).
- REQ-003/015/022: AD-03 is adequate in principle; the element choice needs one constraint (M-3).
- REQ-007: AD-04 satisfies it but creates B-3.
- No requirement is missing and no excluded feature is added. AD-07 leaves one pre-existing out-of-scope feature in place and flags it, which is acceptable.

## 4. Findings

Severity scale: Critical, High, Medium, Low, Informational. Classification: **blocking** (must be fixed in the architecture before Gate 2) or non-blocking (fix in the plan or accept).

### Blocking

**B-1 (High, blocking). Key reuse with different content returns the old note and the UI reports success.**
Evidence: section 6 says "if the key is known, return the note it created (200)". Nothing compares content. The UI keeps the same key after a failed attempt (data flow step 1: a new key only after "each successful save or cancel"). Scenario: the user submits "A", the response is lost although the server committed, the user notices a typo, edits to "B" and resubmits with the same key. The server returns note "A" with 200, the UI shows a success message (AD-03), and the edit is gone. This breaks the "no unintended modification" spirit of REQ-033 and silently misreports REQ-003. The pre-rebuild implementation handled this with a 409 for key reuse with different content (CHANGELOG line 42); the new design drops that without saying so.
Correction: choose one and state it in section 6, 7 and 10: (a) store a content fingerprint (or title and description) with the key and return 409 `ApiError` when the same key arrives with different content, with the UI reacting by generating a fresh key and telling the user; or (b) have the UI discard the key whenever either input changes after a failed submit (cheaper, client-only, but a direct API replay is still unguarded, so state that). Add the matching tests to section 11.

**B-2 (Medium, blocking). AD-02 rationale is partly wrong and D-1 is not framed fairly.**
Evidence: AD-02 and 14.1 claim a second tab is covered. Each tab generates its own key, so two tabs submitting the same form produce two keys and two notes. Also, per Q-003 "identical content in separate deliberate submissions is not blocked", a second tab is a deliberate separate submission anyway. What the server-side table actually adds over the existing client guard is only: (1) retry after a lost response, and (2) a direct API replay with the same header. On a loopback-only app, (1) needs the server to commit and then fail to deliver on 127.0.0.1, which is rare. Q-003 does list "retry", so a server-side mechanism is defensible, but it is not required for the double-click case, which is already met and tested (S9).
Correction: remove the second-tab claim; restate the benefit as retry-after-lost-response and API replay; give D-1 two real options with cost: Option A server-side key (new table, new component, header, 200/201 split, concurrency tests, roughly the largest change in the run) versus Option B keep the client guard, add only the B-1(b) style key handling or nothing, record the residual gap as a known limitation. I do not consider A unreasonable, but the architect must not present it as the only way to meet Q-003. The user decides at Gate 2.

**B-3 (Medium, blocking). AD-04 plus AD-07: search matches hidden text.**
Evidence: `matchesNote` in `app.js` (lines 92-100) matches title or description, and `enh002ClientSideFilteringAndClearRestoresListApiSeeded` (browser test line 146) searches by a description-only term ("alpha"). Once the list shows titles only, a result appears for a query that matches nothing visible. AD-07 says the search is "left untouched" and AD-04 changes what the list shows, but neither section mentions the interaction, and the architecture claims no test beyond "description in the list" assertions needs change.
Correction: state the decision explicitly. Options: keep search over title and description and accept (document it as known behaviour; the existing test stays valid); or restrict to title (changes an existing tested behaviour, so it needs approval, add as D-5). Default recommendation: keep matching on both, add to D-4 so the user sees the combined effect.

### Non-blocking

**M-1 (Medium). Replay-versus-created signal across layers is unspecified.**
Evidence: the controller must choose 200 or 201, but `NoteService.create` returns a `Note`, and `PackageStructureTest` forbids service from importing web and web from importing persistence. The architecture does not say how "replayed" reaches the controller. Recommend a small result type in `service` (for example a record holding the note and a created flag), named in the plan; keep the controller free of store access.

**M-2 (Medium). Transaction placement and testability.**
Evidence: R-5 proposes `TransactionTemplate` inside `NoteService`. That requires every `NoteServiceTest` (which uses `FakeNoteRepository`, no database) to supply a transaction manager or fake, and puts two repositories into one service transaction. Recommend instead one persistence operation such as "insert note and key atomically" implemented in the persistence layer, with the duplicate-key catch and re-read inside that layer. Service stays transaction-free and unit-testable with the existing fake; only the JDBC test needs a real H2.

**M-3 (Medium). H2 concurrency details to pin down.**
The approach (primary key violation as the arbiter, catch outside the transaction, re-read the winner) is correct on H2 2.x. Specify: the catch is `DuplicateKeyException` (Spring translates H2 error 23505); the re-read happens after rollback in a new transaction; a concurrent same-key insert may block up to H2's lock timeout while the first transaction commits, so the concurrency test must use a bounded wait and assert one note row and one key row. Note the failed insert consumes an auto-increment id (ids already allowed to have gaps, CHANGELOG line 89). Expect the in-memory H2 used in tests to behave the same as file mode here; confirm with one `PersistenceRestartTest`-style case on a file DB that replay works after restart (the main reason to persist keys).

**M-4 (Low). Key purge.**
"Delete rows older than 24 hours when a new key is stored" adds a write to the create path and, with cascade, purging a key never deletes a note (correct). Fine at this scale. Specify the purge uses a bound timestamp parameter and is covered by a test with an injectable clock (determinism rule), not `Thread.sleep`.

**M-5 (Low). AD-03 element and guards.**
Add the success message in a new element with `role="status"` separate from `#alert`. Existing tests assert `#alert` is hidden after success (browser test line 121) and `StaticUiGuardTest.errorAreaIsAnAlertRegion` expects `role="alert"`. Reusing `#alert` for success would break both and mark success as an assertive error. Add a new guard test for the status region; do not loosen existing ones. Keep it free of inline style (guard `noInlineStyleAttributesOrStyleBlocks`).

**M-6 (Low). AD-04 test impact is smaller than stated.**
Browser tests identify list entries by `.note-title`; I found no test reading `.note-description`. Section 11 and R-4 can be tightened to the tests actually affected after the plan runs a grep, and CSS for `.note-description` can be removed with the element.

**M-7 (Low). Validation of the new header.**
The 1 to 64 character `[A-Za-z0-9_-]` rule is good. State the behaviour for an empty header (`Idempotency-Key:` with blank value): treat as malformed, 400, not as absent. Also state that a key is recorded only after validation passes (already in data flow) so invalid requests cannot burn keys.

**I-1 (Informational). Security.**
No new auth, secret or external call. Header is bound as a SQL parameter only; same-origin, so `LocalRequestFilter` needs no change (it checks only Host and Origin; I saw no header allow-list). The unused `gson` dependency is correctly left alone (D-3). No conflict with CLAUDE.md or `security.md`.

**I-2 (Informational). Scalability and performance.**
One extra indexed insert per create and an occasional delete; trivial against the 2-second REQ-030 limit. Add the create-with-key path to `PerformanceTest` only if cheap.

**I-3 (Informational). Dependencies.**
None added. `TransactionTemplate` comes from the existing JDBC starter. Java 26 with Spring Boot 4.2.0 support (R-6) remains unconfirmed until the verifier runs the build; not a design defect.

## 5. Specific questions asked

- **AD-02 vs client-only guard, given Q-003.** Q-003 defines duplicate as "repeated submission of the same create request (double-click/retry)". Double-click is already met and tested client-side. Retry after a lost response is the only case needing the server, and it is rare for a loopback single-user app. Server-side idempotency is therefore not strictly needed, but it is the only way to honour the word "retry" fully and the cost is moderate and additive. Conclusion: acceptable as an option, must be presented as a user decision with the lighter option, and only with B-1 fixed.
- **Concurrency on H2.** The primary-key arbiter works. Remaining work is in M-2 and M-3. The practical race (two requests with the same key) can only come from a script, since the UI disables Save while in flight.
- **AD-03/AD-04 and test impact.** AD-03 is safe if it uses a separate status element (M-5). AD-04 is small but interacts with search (B-3).
- **AD-07 and Q-002.** Keeping the search box is reasonable: it is existing, tested, harmless, and removal would itself be a scope change needing approval. It does not violate Q-002, which excluded timestamps and server-side search/paging. Leave as default and keep it a Gate 2 decision (D-4), with the B-3 interaction stated.
- **Security.** No findings above Informational.

## 6. Risks (remaining after the corrections)

- Largest change of the run is still AD-02; if the user picks Option A, the plan should isolate it into its own tasks so it can be dropped.
- Executed test evidence is still absent; the "Met (code)" statuses are unverified until the verifier runs.
- Existing guard tests must be extended, not loosened.

## 7. Required corrections for iteration 2

1. B-1: define behaviour for key reuse with different content and add tests.
2. B-2: remove the second-tab claim; present D-1 as two options with costs.
3. B-3: state the AD-04/AD-07 interaction and add it to the Gate 2 decisions.
4. Recommended with the same revision: M-1, M-2, M-5 (small edits that prevent plan rework).

## 8. Final recommendation

**changes_requested.** Iteration 1 of 3. Not rejected: the architecture is proportionate and traceable, and no critical finding exists. After the architect addresses B-1 to B-3 the design should be approvable. Gate 2 still needs the user's approval of D-1, D-2, D-4 (and D-5 if added).

Next agent: `architect` (revision). Then re-review as iteration 2. If approved, next agent is `implementation-planner`.

---

# Iteration 2 (of max 3)

Review status after iteration 2: **approved** (design review only; Gate 2 is still the user's decision). Re-read `03-architecture.md` (iteration 2, section 0 change log) against iteration 1 findings and the code. No code or architecture edited, no tests run.

## 9. Resolution check

| Finding | Verdict | Evidence in iteration 2 |
|---|---|---|
| B-1 key reuse with different content | Resolved | SHA-256 fingerprint stored in `create_request.request_fingerprint` (section 8); same key with different content gives 409 and stores nothing (sections 6, 7, 10); UI drops key, keeps input, tells the user (section 6); tests listed for service, persistence and browser (section 11); R-9 added |
| B-2 AD-02 rationale and D-1 framing | Resolved | Second-tab claim removed and explicitly refuted in AD-02; benefit restated as retry after lost response and API replay; S9 cited as already covering double-click; D-1 presents Option A and Option B with costs and states "A is not the only way to meet Q-003"; REQ-005 traceability changed to Partial |
| B-3 AD-04 x AD-07 | Resolved | AD-07 states that a query can match undisplayed description text, default accept and document, existing test stays valid; new D-5 offers title-only; R-8 updated |
| M-1 replay signal | Resolved | `service.CreateResult(note, created)`; controller maps to 201/200; no repository access in web |
| M-2 transaction placement | Resolved, with note N-1 | Atomic operation moved into `JdbcNoteRepository.insertIdempotent`; service transaction-free; `NoteServiceTest` stays DB-free using the fake |
| M-3 H2 concurrency | Resolved | `DuplicateKeyException`, catch outside the failed transaction, re-read in new transaction, bounded-wait test, id gaps accepted, file-DB restart replay test |
| M-4 purge and clock | Resolved, with note N-2 | Injected `java.time.Clock`, bound timestamp, fixed-clock tests, no sleeps |
| M-5 status element | Resolved | New `#status` with `role="status"`, separate from `#alert`; new guard; existing guards not loosened; no inline style |
| M-6 AD-04 test impact | Resolved | Tests locate entries by `.note-title`; plan must grep tests and CSS before removing `.note-description` |
| M-7 blank header | Resolved | Blank, over-long or malformed is 400, not absent; key recorded only after body validation |

All ten findings are addressed. No critical or high finding remains.

## 10. New issues introduced by the revision (all non-blocking)

**N-1 (Low). Programmatic transaction inside the repository.** Change log row M-2 says `TransactionTemplate` was "dropped", but `insertIdempotent` still needs its catch outside the failed transaction. If implemented as a single `@Transactional` method that catches `DuplicateKeyException` itself, the catch sits inside the transaction and the re-read would run in a rollback-only transaction. The plan must state the mechanism: either a `TransactionTemplate` used inside `JdbcNoteRepository` (no new dependency, comes from the JDBC starter), or two separately proxied methods. This is persistence-layer detail and does not affect the layering.

**N-2 (Low). Constructor and bean changes.** `JdbcNoteRepository` currently takes only `JdbcClient` and `JdbcNoteRepositoryTest` builds it directly. Adding an injected `Clock` (and a transaction template) needs a `Clock` bean (Boot does not provide one) and updates to that test and to `FakeNoteRepository`. Also `insertIdempotent` returns "created-or-existing plus stored fingerprint"; since persistence must not import service (`PackageStructureTest.persistenceDoesNotKnowWebOrService`), its return type must be a persistence-level type, not `CreateResult`. The plan should name it and keep a key-less `create` overload so existing service and controller tests stay valid.

**N-3 (Low). Replay after the note was edited.** A replay with the same key and equal content returns the note as it is now stored (possibly changed by a later PUT), still with 200. Harmless; document in the plan or test so the behaviour is deliberate.

**N-4 (Informational). Lost response then corrected edit.** After the 409 the user may end with both the original note and the corrected one. This is inherent and better than silently losing the edit. The 409 message should say the earlier attempt may already have been saved, so the user can check the list.

**N-5 (Informational). Precedence wording.** Section 6 item 6 says 400 comes first "because validation runs before the controller body"; a malformed header and an invalid body are both 400, so the order between them is immaterial. No action.

## 11. Remaining risks

- Option A remains the largest change; the plan should isolate it so it can be dropped if the user chooses Option B.
- "Met (code)" statuses are still unproven until the verifier runs the suite; Java 26 with Spring Boot 4.2.0 support unconfirmed.
- Existing guard tests must be extended, not loosened.

## 12. Final recommendation (iteration 2)

**approved.** Blocking findings from iteration 1 are resolved; N-1 to N-5 are non-blocking and should be carried into the plan as explicit notes. Gate 2 still requires the user's decisions on D-1 (Option A recommended, B acceptable), D-2, D-4 and D-5 (D-3 optional). Review iterations used: 2 of 3.

Next agent: `implementation-planner` (the planner must plan Option A and Option B variants, or wait for the D-1 answer, and must include N-1 and N-2 in the tasks).
