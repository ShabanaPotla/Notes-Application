package org.example.notes.web;

import jakarta.validation.Valid;
import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.example.notes.service.CreateResult;
import org.example.notes.service.NoteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

/**
 * HTTP mapping for notes (REQ-001..REQ-028 API side). No business logic: validation is declarative, rules live in the
 * service.
 *
 * <p>Create check order (architecture section 7, C-7). Do NOT add the class-level Spring validation annotation to
 * this class and do NOT put a constraint annotation on any parameter: Spring's method validation would then replace
 * {@code MethodArgumentNotValidException} and the per-field errors (REQ-026) would be lost. The header is bound with
 * {@code required = false} so that a missing key never fails argument resolution before the body is validated
 * (REQ-027). The key is checked explicitly, as the first statement of {@link #create}.
 */
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    private static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Note> create(
            @Valid @RequestBody NoteRequest request,
            @RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey) {
        // The body is already validated here, so an invalid request can never consume a key (REQ-027).
        if (idempotencyKey == null || !IDEMPOTENCY_KEY_PATTERN.matcher(idempotencyKey).matches()) {
            throw new InvalidIdempotencyKeyException();
        }
        CreateResult result = service.create(idempotencyKey, request.title(), request.description());
        if (result.created()) {
            return ResponseEntity.created(URI.create("/api/notes/" + result.note().id())).body(result.note());
        }
        return ResponseEntity.ok(result.note());
    }

    @GetMapping
    public List<NoteSummary> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public Note get(@PathVariable("id") long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public Note update(@PathVariable("id") long id, @Valid @RequestBody NoteRequest request) {
        // Body validation ran during argument resolution, before this existence check (REQ-027, BR-004).
        return service.update(id, request.title(), request.description());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") long id) {
        service.delete(id);
    }
}
