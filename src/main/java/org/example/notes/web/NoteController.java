package org.example.notes.web;

import jakarta.validation.Valid;
import org.example.notes.model.Note;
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

/** HTTP mapping for notes. No business logic: validation is declarative, rules live in the service. */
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
            @RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody NoteRequest request) {
        // The body is already validated here, so an invalid request can never consume a key.
        if (idempotencyKey == null) {
            Note note = service.create(request.title(), request.description());
            return created(note);
        }
        if (!IDEMPOTENCY_KEY_PATTERN.matcher(idempotencyKey).matches()) {
            throw new InvalidIdempotencyKeyException();
        }
        CreateResult result = service.create(idempotencyKey, request.title(), request.description());
        return result.created() ? created(result.note()) : ResponseEntity.ok(result.note());
    }

    private static ResponseEntity<Note> created(Note note) {
        return ResponseEntity.created(URI.create("/api/notes/" + note.id())).body(note);
    }

    @GetMapping
    public List<Note> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public Note get(@PathVariable("id") long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public Note update(@PathVariable("id") long id, @Valid @RequestBody NoteRequest request) {
        return service.update(id, request.title(), request.description());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") long id) {
        service.delete(id);
    }
}
