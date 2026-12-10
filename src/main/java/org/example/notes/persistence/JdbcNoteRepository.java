package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** {@link NoteRepository} on {@link JdbcClient}. Parameterised SQL only. */
@Repository
public class JdbcNoteRepository implements NoteRepository {

    private final JdbcClient jdbc;

    public JdbcNoteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Note insert(String title, String description) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO note (title, description) VALUES (:title, :description)")
                .param("title", title)
                .param("description", description)
                .update(keys, "id");
        Number id = keys.getKey();
        if (id == null) {
            throw new IllegalStateException("Insert did not return a generated id");
        }
        return new Note(id.longValue(), title, description);
    }

    @Override
    public List<Note> findAll() {
        return jdbc.sql("SELECT id, title, description FROM note ORDER BY id DESC")
                .query(Note.class)
                .list();
    }

    @Override
    public Optional<Note> findById(long id) {
        return jdbc.sql("SELECT id, title, description FROM note WHERE id = :id")
                .param("id", id)
                .query(Note.class)
                .optional();
    }

    @Override
    public boolean update(long id, String title, String description) {
        int rows = jdbc.sql("UPDATE note SET title = :title, description = :description WHERE id = :id")
                .param("title", title)
                .param("description", description)
                .param("id", id)
                .update();
        return rows > 0;
    }

    @Override
    public boolean delete(long id) {
        return jdbc.sql("DELETE FROM note WHERE id = :id").param("id", id).update() > 0;
    }
}
