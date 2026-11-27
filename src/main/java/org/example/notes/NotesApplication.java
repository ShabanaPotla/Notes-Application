package org.example.notes;

import java.io.IOException;
import java.time.Clock;
import org.example.notes.persistence.Database;
import org.example.notes.persistence.JdbcNoteRepository;
import org.example.notes.service.NoteService;
import org.example.notes.validation.NoteValidator;
import org.example.notes.web.NotesServer;

/** Wires the layers together and owns shutdown order: server first, then database. */
public final class NotesApplication {

    static final int GRACE_SECONDS = 5;

    private final NotesServer server;
    private final Database database;

    private NotesApplication(NotesServer server, Database database) {
        this.server = server;
        this.database = database;
    }

    /**
     * Starts the server on the given database. If the server cannot start, the database is closed
     * before the exception propagates.
     *
     * @param port 0 picks a free port
     */
    public static NotesApplication start(Database database, int port, Clock clock) throws IOException {
        NotesServer server = null;
        try {
            JdbcNoteRepository repository = new JdbcNoteRepository(database, clock);
            NoteService service = new NoteService(repository, new NoteValidator());
            server = new NotesServer(port, service);
            server.start();
            return new NotesApplication(server, database);
        } catch (IOException | RuntimeException e) {
            if (server != null) {
                server.stop(0);
            }
            database.close();
            throw e;
        }
    }

    public int port() {
        return server.port();
    }

    /** Stops the server (draining in-flight requests), then closes the database. Idempotent. */
    public void stop() {
        stop(GRACE_SECONDS);
    }

    /** Same as {@link #stop()} with an explicit grace period in seconds. */
    public void stop(int graceSeconds) {
        try {
            server.stop(graceSeconds);
        } finally {
            database.close();
        }
    }
}
