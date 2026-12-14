package org.example.notes.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.example.notes.model.Note;
import org.example.notes.service.NotePage;
import org.example.notes.service.NoteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** HTTP mapping for notes. No business logic: validation is declarative, rules live in the service. */
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    public static final String TOTAL_COUNT_HEADER = "X-Total-Count";

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Note> create(@Valid @RequestBody NoteRequest request) {
        Note note = service.create(request.title(), request.description());
        return ResponseEntity.created(URI.create("/api/notes/" + note.id())).body(note);
    }

    /** Optional q (text search), limit and offset (paging). The number of matching notes is in X-Total-Count. */
    @GetMapping
    public ResponseEntity<List<Note>> list(
            @RequestParam(name = "q", required = false)
            @Size(max = 100, message = "q must be at most 100 characters") String q,
            @RequestParam(name = "limit", required = false)
            @Min(value = 1, message = "limit must be at least 1")
            @Max(value = 100, message = "limit must be at most 100") Integer limit,
            @RequestParam(name = "offset", required = false)
            @Min(value = 0, message = "offset must not be negative") Integer offset) {
        NotePage page = service.list(q, limit, offset);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(page.total()))
                .body(page.items());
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
