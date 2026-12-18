---
run_id: "20261218-145711"
stage: design-review
iteration: 2
verdict: approved
reviewer: design-reviewer
inputs: [01-requirements.md, 03-architecture.md]
created: "2026-12-18"
---

# Design Review: KAN-12 consistent error responses (iteration 1 of max 3)

Static review only. Nothing was built or executed. Spring behavior statements are from framework knowledge (Spring Boot 4.2.0 / Spring Framework 7 per pom.xml) and should be confirmed by the tests the architecture already plans.

## Summary
The overall approach (interceptor, one handler, mostly test-only) is sound and verifiable. Core claims check out. Two blocking issues: an existing test the design does not account for will break, and the interceptor's id parsing does not match Spring's own conversion, leaving gaps in REQ-004.2. Several non-blocking clarifications.

## Verified claims
- V1: A HandlerInterceptor can read URI template variables in preHandle. The handler mapping resolves the handler (and sets `HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE`) before the interceptor chain runs, and argument resolution happens after all preHandle calls. Precedence of an id error over a body error on PUT therefore holds. Risk R1 is real but low.
- V2: An exception thrown from preHandle is passed to the handler exception resolvers, so the `@RestControllerAdvice` is applied. The new specific `@ExceptionHandler(InvalidIdException)` takes precedence over `@ExceptionHandler(Exception.class)`.
- V3: PackageStructureTest only forbids imports (web must not import persistence or JDBC, service must not import web, etc.). New classes in `web` that import only Spring/servlet types pass. No package is added. NF3 is satisfied.
- V4: Current behavior claims match code: handler extends ResponseEntityExceptionHandler and overrides handleExceptionInternal; NoteController uses `long` path variables, so abc/overflow give MethodArgumentTypeMismatchException (400) and 0/-3 give service 404; arg order on PUT is id then body (id conversion error beats body error, as AD-4 caveat states). Wrong Content-Type stays 400 via the existing override (Q3).
- V5: LocalRequestFilter and JsonConfig are unaffected.

## Findings

### F-1 (High, blocking): Existing WebMvcTest assertions for zero/negative ids are not covered
Evidence: `src/test/java/org/example/notes/web/NoteControllerTest.java` lines 230-231 assert `GET /api/notes/0` and `/api/notes/-5` return 404 under `@WebMvcTest(NoteController.class)`. `@WebMvcTest` includes `WebMvcConfigurer` beans, so the new `WebConfig`/interceptor will be active there and these tests will fail (400). The architecture lists only `NotesApiIntegrationTest` as changing, and Q4 ("API tests only") was about UI, not about leaving stale unit tests. Also `GlobalExceptionHandlerTest` and `LocalRequestFilterTest` use `@WebMvcTest` and should be checked for impact. If the interceptor is registered through a bean that `@WebMvcTest` does not scan, the opposite problem occurs: the slice test would not exercise the rule.
Recommendation: Add `NoteControllerTest` (lines 230-231, expected -> 400) to the Components table and test plan; state explicitly how the interceptor is registered (a `WebMvcConfigurer` in `web`) and that the slice tests include it. Add a note that the full existing suite must be run to catch other stale assertions (NF4).

### F-2 (Medium, blocking): Interceptor parsing differs from Spring's long conversion
Evidence: AD-1 and Security use `Long.parseLong`. Spring's String-to-long conversion for `@PathVariable long id` uses `NumberUtils.parseNumber`/`Long.decode`, which also accepts hex (`0x0`, `-0x3`), `#`-prefixed and octal (`010`) forms. For `/api/notes/-0x3` the interceptor's parseLong fails and is ignored, then Spring converts it to -3, and the service returns 404, not 400. That violates REQ-004.2 for those inputs, and `010` is parsed as 10 by the interceptor but as 8 by Spring, so the checked value differs from the used value.
Recommendation: Make the check use the same conversion as the framework (for example `Long.decode` semantics or a strict decimal-only rule that rejects every non-`-?[0-9]+` form as 400 consistently), and add test cases (`0x0`, `-0x3`, `010`, `+0`, `-0`, `00`) to the matrix. Decide and document the intended behavior for these forms. A decimal-only rule would need to send non-decimal forms to 400 itself, since the framework would otherwise accept them.

### F-3 (Low, non-blocking): Path pattern inconsistency
Evidence: AD-1 says `/api/notes/*`; Components table says `/api/notes/**`. Recommendation: use one pattern (`/api/notes/{id}`-shaped, single segment) and say so. Also state that the interceptor reads the template variable by name `id` and does nothing when the variable is absent (list/create routes), so the intent is unambiguous.

### F-4 (Low, non-blocking): Complexity versus alternatives
A new exception, interceptor and config class (3 classes) is more than a minimal change, but it is the only option reviewed that makes id errors win over body errors on PUT (Q2) without touching the controller. Acceptable. Consider an explicit sentence in AD-3 that a controller-side check was also rejected because argument resolution (body) runs before the method body.

### F-5 (Low, non-blocking): Precedence documentation and HEAD/OPTIONS
AD-4 puts documentation in README/CHANGELOG and Javadoc; confirm README is in scope since "root documents" list does not include it. Also state that the interceptor applies to all HTTP methods on the route (HEAD/OPTIONS included); GET behavior is covered by tests, others are not. Recommendation: either restrict to GET/PUT/DELETE or accept and note it.

### F-6 (Informational): Security and reliability
Generic fixed message, no id echo, no stack leakage, no new dependency, no secrets. The test list (no 500, no "Exception" text, server keeps serving) covers NF1. The interceptor never touches the DB, so failure modes are minimal.

## Requirement coverage
| Req | Covered | Note |
|---|---|---|
| REQ-004.1 | Yes | Existing type-mismatch path; tests planned |
| REQ-004.2 | Partially | See F-1, F-2 |
| REQ-004.3 | Yes | |
| REQ-004.4 | Yes | |
| REQ-004.5 | Yes | Precedence matches Q2; PUT missing id + bad body remains 400 |
| REQ-004.6 | Yes | |
| NF1-NF4 | Yes | NF4 depends on F-1 being fixed |
Out-of-scope features (UI, dependencies, packages) are excluded.

## Risks
- Stale slice tests fail the build if F-1 is not addressed.
- Id forms accepted by Spring but not by the interceptor leave REQ-004.2 gaps (F-2).
- All behavior claims remain unexecuted until verification; the plan must record already-passing vs fixed cases.

## Required corrections (for the architect)
1. Add NoteControllerTest (and review GlobalExceptionHandlerTest, LocalRequestFilterTest) to the change list and registration description (F-1).
2. Align interceptor parsing with Spring conversion, or define strict decimal behavior, and extend the test matrix (F-2).
3. Resolve the path pattern and method scope (F-3, F-5).

## Final recommendation
Status: `changes_requested`. Blocking: F-1, F-2. Non-blocking: F-3 to F-5. Next agent: `architect` for revision, then re-review (iteration 2).

---

## Iteration 2

Status: `approved` (non-blocking notes only). Static review; nothing built or executed. Spring behavior is from framework knowledge (Spring Boot 4.2.0 / Spring Framework 7) and is to be confirmed by the planned tests. Re-read: revised 03-architecture.md, NoteController, GlobalExceptionHandler, NoteControllerTest, GlobalExceptionHandlerTest, LocalRequestFilterTest, NotesApiIntegrationTest.

### Resolution of iteration-1 findings
| Finding | Status | Evidence |
|---|---|---|
| F-1 (stale NoteControllerTest lines 230-231) | Resolved | Components table now lists NoteControllerTest (rename, expect 400, add hex case), review of GlobalExceptionHandlerTest and LocalRequestFilterTest, and a full-suite run for NF4. WebConfig is a WebMvcConfigurer in package web; Spring Boot's @WebMvcTest type filter includes WebMvcConfigurer beans even when a specific controller class is named, so the slices exercise the rule. |
| F-2 (parseLong vs Long.decode mismatch) | Resolved | AD-1 now uses a strict regex [0-9]+ plus Long.parseLong > 0. Hex, octal, "#", sign forms are rejected by the interceptor itself, so the checked value always equals the used value (no divergence like 010 = 8 vs 10, because Spring never converts a rejected id). Matrix extended with 00, -0, +0, 0x0, -0x3, 0x10. |
| F-3 (pattern) | Resolved | Single pattern /api/notes/{id}; no-op if variable absent. |
| F-4 (AD-3 note) | Resolved | AD-3 explains controller-side check loses to body parsing. |
| F-5 (methods, README) | Resolved | GET/PUT/DELETE only; README untouched, CHANGELOG plus Javadoc. |

### Checks requested by the caller
- Existing tests vs strict rule: NotesApiIntegrationTest lines 320-323 and 330 use abc and 99999999999999999999 and only assert status 400 and a non-blank message (assertApiError); they still pass because the interceptor also returns 400. GlobalExceptionHandlerTest line 112 (abc) asserts only status 400 and error "Bad Request" (reason phrase), which is unchanged; NoteControllerTest line 210 (abc) should be confirmed to assert status only. No existing test uses hex/octal ids. Tests that must change are exactly the zero/negative ones (NoteControllerTest 230-231; NotesApiIntegrationTest 322-323, which sits in the test named nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404 and also needs renaming; the architecture mentions the rename generally but should name this test).
- Interceptor path pattern: addPathPatterns("/api/notes/{id}") is valid; with the default PathPatternParser, MVC interceptor patterns are PathPatterns and URI-variable syntax is allowed. The pattern only selects requests; the template variables are set by the handler mapping (RequestMappingInfoHandlerMapping) before the interceptor chain runs, so reading HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE in preHandle is valid. No trailing-slash match in Spring 6+/7, so /api/notes/5/ stays a 404 as before. Value is URL-decoded and matrix parameters stripped before reaching the variable, so %30 is treated as 0 (correct) and ASCII-only digits are required (Unicode digits rejected, correct).
- Exception from preHandle: DispatcherServlet routes it to the handler exception resolvers; the @RestControllerAdvice applies. A specific @ExceptionHandler(InvalidIdException) wins over @ExceptionHandler(Exception.class) (closest match), so no 500. Because InvalidIdException is not one of the ResponseEntityExceptionHandler framework types, it does not collide with the inherited handler.
- WebMvcTest inclusion: confirmed as above. Keep WebConfig free of constructor dependencies (instantiate PathIdInterceptor with new) so the slices need no extra mocks; existing @MockitoBean service setup is unaffected.

### New findings (all non-blocking)
- N-1 (Low): Internal inconsistency. "Current behavior" and AD-4 still say non-numeric ids are handled by type conversion, but AD-1 now makes the interceptor reject abc and overflow before conversion. Result: for GET/PUT/DELETE, REQ-004.1 is now served by InvalidIdException (message "Id must be a positive number"), not "Bad request"; the type-mismatch path stays only for HEAD or other pass-through methods. Fix wording in AD-4 and the Javadoc; consider message "Id must be a positive whole number" since abc is not a number at all. Also the test plan should record that REQ-004.1 changes from already-passing to interceptor-driven, so verification does not claim "no production change" for it (AD-5 says production change is limited to AD-1/AD-2, which remains true).
- N-2 (Low): The Gate 2 behavior-change note lists only hex/octal. Also newly rejected: "+5" and whitespace-padded ids, which Spring's converter previously accepted (trim, plus sign). Add them to the note and add one positive-case test (e.g. 007 and a normal id still 200) alongside +5.
- N-3 (Low): State in preHandle that NumberFormatException from Long.parseLong (19+ digit overflow after regex pass) is caught and mapped to InvalidIdException, and that it returns true (continue) for non-GET/PUT/DELETE methods and when the variable is absent. Optional: a small direct unit test of the interceptor for these branches.
- N-4 (Informational): Risk IDs in the architecture are listed out of order (R4 before R3); cosmetic.

### Requirement coverage
REQ-004.1 to .6 and NF1 to NF4 are covered. REQ-004.2 gap from iteration 1 is closed. Out-of-scope items (UI, dependencies, packages, pom.xml) remain excluded; PackageStructureTest is unaffected (new classes import only Spring and servlet types).

### Risks (carried)
- All behavior claims are unexecuted until verification; the plan must distinguish already-passing from fixed cases.
- Behavior change (ids previously accepted by Spring now 400) must be confirmed at Gate 2.

### Final recommendation
Status: `approved`. No critical or high findings. N-1 to N-3 are wording and test-detail corrections that the implementation planner can fold into the plan or the architect can touch up; they do not need another review iteration. Next agent: `implementation-planner`.
