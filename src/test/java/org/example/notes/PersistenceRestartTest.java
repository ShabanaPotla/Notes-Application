package org.example.notes;

import org.example.notes.model.Note;
import org.example.notes.service.CreateResult;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** REQ-007: notes survive an application restart. Uses a file database in a temporary directory, never ./data. */
class PersistenceRestartTest {

    @TempDir
    Path tempDir;

    private ConfigurableApplicationContext start() {
        String url = "jdbc:h2:file:" + tempDir.resolve("notes").toAbsolutePath().toString().replace('\\', '/');
        return new SpringApplicationBuilder(NotesApplication.class)
                .web(WebApplicationType.SERVLET)
                .run("--spring.datasource.url=" + url, "--server.port=0", "--spring.main.banner-mode=off");
    }

    @Test
    void noteCreatedBeforeRestartIsReadBackIdenticallyAfterRestart() {
        Note created;
        try (ConfigurableApplicationContext first = start()) {
            created = first.getBean(NoteService.class).create("  Kept title ", "Kept\ndescription");
        }

        try (ConfigurableApplicationContext second = start()) {
            NoteService service = second.getBean(NoteService.class);
            assertThat(service.get(created.id())).isEqualTo(created);
            assertThat(service.list()).containsExactly(created);
        }
    }

    @Test
    void startingAgainOnTheSameFileRunsTheSchemaScriptHarmlessly() {
        Note created;
        try (ConfigurableApplicationContext first = start()) {
            created = first.getBean(NoteService.class).create("t", "d");
        }
        try (ConfigurableApplicationContext second = start()) {
            second.getBean(NoteService.class).create("t2", "d2");
        }
        try (ConfigurableApplicationContext third = start()) {
            assertThat(third.getBean(NoteService.class).list()).hasSize(2).contains(created);
        }
    }

    // REQ-005 (AD-02, M-3): keys live in the file database, so a replay after a restart is still recognised.
    @Test
    void replayOfAKeyedCreateAfterRestartReturnsTheOriginalNoteWithoutADuplicate() {
        CreateResult original;
        try (ConfigurableApplicationContext first = start()) {
            original = first.getBean(NoteService.class).create("restart-key", "Keyed", "text");
            assertThat(original.created()).isTrue();
        }

        try (ConfigurableApplicationContext second = start()) {
            NoteService service = second.getBean(NoteService.class);

            CreateResult replay = service.create("restart-key", "Keyed", "text");

            assertThat(replay.created()).isFalse();
            assertThat(replay.note()).isEqualTo(original.note());
            assertThat(service.list()).containsExactly(original.note());
        }
    }

    @Test
    void deletedNoteStaysDeletedAfterRestart() {
        long id;
        try (ConfigurableApplicationContext first = start()) {
            NoteService service = first.getBean(NoteService.class);
            id = service.create("gone", "x").id();
            service.delete(id);
        }
        try (ConfigurableApplicationContext second = start()) {
            assertThat(second.getBean(NoteService.class).list()).isEmpty();
        }
    }
}
