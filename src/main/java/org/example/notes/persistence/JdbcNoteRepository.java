package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** {@link NoteRepository} on {@link JdbcClient}. Parameterised SQL only. */
@Repository
public class JdbcNoteRepository implements NoteRepository {

    private static final String COLUMNS = "id, title, description, created_at, updated_at";

    private static final String MATCH =
            "(LOWER(title) LIKE :pattern ESCAPE '!' OR LOWER(description) LIKE :pattern ESCAPE '!')";

    private static final RowMapper<Note> NOTE_MAPPER = (rs, rowNum) -> new Note(
            rs.getLong("id"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getObject("created_at", OffsetDateTime.class).toInstant(),
            rs.getObject("updated_at", OffsetDateTime.class).toInstant());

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
        return findById(id.longValue())
                .orElseThrow(() -> new IllegalStateException("Inserted note could not be read back"));
    }

    @Override
    public List<Note> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM note ORDER BY id DESC")
                .query(NOTE_MAPPER)
                .list();
    }

    @Override
    public List<Note> search(String query, int limit, int offset) {
        if (query == null) {
            return jdbc.sql("SELECT " + COLUMNS + " FROM note ORDER BY id DESC LIMIT :limit OFFSET :offset")
                    .param("limit", limit)
                    .param("offset", offset)
                    .query(NOTE_MAPPER)
                    .list();
        }
        return jdbc.sql("SELECT " + COLUMNS + " FROM note WHERE " + MATCH
                        + " ORDER BY id DESC LIMIT :limit OFFSET :offset")
                .param("pattern", likePattern(query))
                .param("limit", limit)
                .param("offset", offset)
                .query(NOTE_MAPPER)
                .list();
    }

    @Override
    public long count(String query) {
        if (query == null) {
            return jdbc.sql("SELECT COUNT(*) FROM note").query(Long.class).single();
        }
        return jdbc.sql("SELECT COUNT(*) FROM note WHERE " + MATCH)
                .param("pattern", likePattern(query))
                .query(Long.class)
                .single();
    }

    /** Builds a contains-pattern in which the user's percent, underscore and exclamation mark (the escape character) are literal characters. */
    static String likePattern(String query) {
        String escaped = query.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    @Override
    public Optional<Note> findById(long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM note WHERE id = :id")
                .param("id", id)
                .query(NOTE_MAPPER)
                .optional();
    }

    @Override
    public boolean update(long id, String title, String description) {
        int rows = jdbc.sql("UPDATE note SET title = :title, description = :description, "
                        + "updated_at = CURRENT_TIMESTAMP WHERE id = :id")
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
