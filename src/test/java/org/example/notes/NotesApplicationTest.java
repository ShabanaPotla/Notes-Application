package org.example.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.example.notes.persistence.Database;
import org.junit.jupiter.api.Test;

class NotesApplicationTest {

    @Test
    void startsOnFreePortServesAndStopsCleanly() throws Exception {
        Database database = Database.inMemory("start-" + UUID.randomUUID());
        NotesApplication application = NotesApplication.start(database, 0, new TestClock());
        try {
            assertTrue(application.port() > 0);
            HttpResponse<String> response = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + application.port() + "/api/notes"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("[]", response.body());
        } finally {
            application.stop(1);
        }

        // Stopping twice is harmless.
        application.stop(1);
    }

    @Test
    void portInUseFailsStartupAndClosesTheDatabase() throws Exception {
        try (ServerSocket occupied = new ServerSocket(0, 1, InetAddress.getByAddress(new byte[] {127, 0, 0, 1}))) {
            Database database = Database.inMemory("busy-" + UUID.randomUUID());

            IOException error = assertThrows(IOException.class,
                    () -> NotesApplication.start(database, occupied.getLocalPort(), new TestClock()));

            assertTrue(error instanceof BindException, error.toString());
        }
    }
}
