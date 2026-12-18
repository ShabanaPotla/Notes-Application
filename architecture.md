---
run_id: "20261218-145711"
stage: architecture
agent: architect
status: approved (design review iteration 2; Gate 2 approved)
inputs: [01-requirements.md]
created: "2026-12-18"
---

# Architecture: KAN-12 consistent error responses (REQ-004.x)

Layering unchanged: web -> service -> persistence. No pom.xml, Java version, dependency or package change. Conclusions about current behavior come from reading code and tests only; nothing has been executed in this stage.

## Current behavior (from code)
- GlobalExceptionHandler extends ResponseEntityExceptionHandler: every framework exception is rendered as ApiError (status, error, message, fieldErrors); unexpected exceptions give 500 "Internal server error" (stack only logged) - supports NF1.
- Non-numeric/overflow id: MethodArgumentTypeMismatchException -> handleExceptionInternal -> 400 "Bad request" (REQ-004.1 likely already met).
- Malformed JSON/empty body: HttpMessageNotReadableException -> 400 fixed message (REQ-004.4 likely already met); wrong field type likewise.
- Missing id: NoteNotFoundException -> 404 ApiError (REQ-004.3 met).
- Zero/negative id: passes type conversion, service throws NoteNotFoundException -> 404. Only real gap (REQ-004.2).
- PUT order today: argument resolution (id conversion, then body parse/validation) runs before the method, so body 400 precedes missing-id 404 (retained per Q2).

## Decisions
- AD-1 (REQ-004.1, .2, .5; revised after F-2, F-3, F-5): A new web.PathIdInterceptor (HandlerInterceptor) is registered by a new web.WebConfig (WebMvcConfigurer) for the single-segment route pattern /api/notes/{id} only (list/create routes have no id variable and are untouched; the interceptor also does nothing if variable "id" is absent). It applies only to GET, PUT and DELETE (other methods pass through unchanged, so 405 etc. are unaffected). preHandle reads template variable "id" (HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) and applies a strict decimal rule: the value must match [0-9]+ and parse by Long.parseLong to a value > 0; anything else throws web.InvalidIdException. This rejects abc, overflow, 0, 00, -3, -0, +0, 0x0, -0x3, 010-style ambiguity is removed because only plain decimal digits are accepted (010 = 10, leading zeros allowed as decimal, never octal) and every other form is 400 here, so Spring's Long.decode (hex/octal/#) is never reached for these routes. Interceptors run before argument resolution, so the id error deterministically wins over body errors on PUT (Q2).
  Interceptor details: NumberFormatException from a 19+ digit value is caught and mapped to InvalidIdException; preHandle returns true for other methods or when "id" is absent; WebConfig has no constructor dependencies (creates the interceptor with new). Behavior change to confirm at Gate 2: ids written as hex (0x10), octal, with a plus sign (+5) or padded with whitespace, which Spring previously accepted, now return 400. This is stricter, matches the intent "malformed id is 400", and no UI or test uses them.
- AD-2: GlobalExceptionHandler gets one @ExceptionHandler(InvalidIdException) -> 400 ApiError, message "Id must be a positive whole number", empty fieldErrors, no id echoed (NF1).
- AD-3 (rejected alternatives): a controller-side check (argument resolution, including body parsing, runs before the method body, so body errors would win) and @Positive on @PathVariable. Method validation would then also take over @Valid @RequestBody validation in the same method (HandlerMethodValidationException), risking loss of field names in the 400 body (NF4), and body errors would still win over the id error. Rejected.
- AD-4: Precedence documented in Javadoc on the interceptor and in CHANGELOG.md (README not touched): (1) invalid id 400 (zero/negative by interceptor, non-numeric by type conversion), (2) malformed/invalid body 400, (3) missing note 404. Because the interceptor validates every id form on GET/PUT/DELETE, non-numeric ids are now also answered by InvalidIdException (the framework type-mismatch path only remains for pass-through methods); REQ-004.1 therefore moves from "already passing" to interceptor-driven, and an id error always wins over body errors.
- AD-5 (REQ-004.6): Everything else is test-only. Production change limited to AD-1/AD-2 unless a new test fails.
- AD-6: Wrong Content-Type stays 400 (existing AD-05 deviation); UI unchanged (Q3, Q4).

## Components
| Component | Change | Traces to |
|---|---|---|
| web.InvalidIdException (new, RuntimeException) | Signals non-positive id | REQ-004.2 |
| web.PathIdInterceptor (new) | preHandle: check id template variable | REQ-004.2, .5 |
| web.WebConfig (new, WebMvcConfigurer, in package web, component-scanned so @WebMvcTest slices include it) | Register interceptor for /api/notes/{id} | REQ-004.2 |
| GlobalExceptionHandler | Handler for InvalidIdException | REQ-004.2, NF1 |
| NoteControllerTest (@WebMvcTest) | Test zeroAndNegativeIdsAreLookedUpAndReturn404 (lines ~225-232) changes to expect 400 and is renamed; add a case for hex id; review GlobalExceptionHandlerTest and LocalRequestFilterTest (also @WebMvcTest) for impact, run full suite (NF4) | REQ-004.2 |
| NotesApiIntegrationTest | Update the existing test (zero/negative -> 400, renamed); add tests per case | REQ-004.1-.6 |
| NoteController, service, persistence, static UI, pom.xml | No change | NF3 |

## Data flow (id error)
Request PUT /api/notes/0 -> LocalRequestFilter -> handler mapping (template vars set) -> PathIdInterceptor.preHandle throws InvalidIdException -> GlobalExceptionHandler -> 400 ApiError JSON. Controller, body parsing and DB are never reached.

## Security
Fixed generic messages; no stack traces; id value not echoed; strict decimal check (digits only, Long.parseLong guarded, overflow rejected); no new dependency; Host/Origin filter and loopback binding untouched.

## Testing approach (deterministic, API-level, existing test class and DB cleanup)
Cases: GET/PUT/DELETE x {abc, 99999999999999999999, 0, 00, -0, +0, -3, 0x0, -0x3, 0x10} = 400 ApiError; GET/PUT/DELETE of missing positive id = 404; POST/PUT x {truncated JSON, non-JSON text, wrong field type, empty body} = 400 and nothing stored/changed; PUT /api/notes/0 with bad body = 400 with id message; PUT missing id with bad body = 400 (body wins); no case returns 500 and bodies contain no "Exception"/stack text; server serves after errors. Each ApiError assertion checks status, error, message, fieldErrors and JSON content type.

## Risks
- R1: Interceptor reading template variables relies on Spring attribute HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE; covered by tests (fails loudly if unset).
- R2: Interceptor not applied to unmatched routes - intended (404 stays).
- R4: Valid id with leading zeros (e.g. 007) is accepted as 7 (decimal); documented, tested.
- R3: Existing test rename affects traceability docs; keep rename noted in CHANGELOG.

## Revision log
- Iteration 2: addressed F-1 (NoteControllerTest and slice tests), F-2 (strict decimal rule, extended id matrix), F-3 (single pattern, absent variable), F-4 (AD-3 note), F-5 (GET/PUT/DELETE only, README not touched).
- Iteration 2 review notes N-1 to N-3 folded in (wording, Gate 2 behavior-change list, interceptor edge branches).
