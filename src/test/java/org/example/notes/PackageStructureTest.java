package org.example.notes;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cheap guards that support the qualitative review of REQ-011 (modularity). They scan import lines of the main
 * sources. They are guards for a "reviewed" status, not proof of good design.
 */
class PackageStructureTest {

    private static final Path MAIN = Path.of("src", "main", "java", "org", "example", "notes");
    private static final String BASE = "org.example.notes.";

    private static List<Path> sourcesIn(String pkg) throws IOException {
        Path dir = MAIN.resolve(pkg);
        try (Stream<Path> files = Files.walk(dir)) {
            return files.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    private static List<String> importsOf(Path file) throws IOException {
        return Files.readAllLines(file).stream().map(String::trim).filter(l -> l.startsWith("import ")).toList();
    }

    private static void assertNoImport(String pkg, String... forbiddenPackages) throws IOException {
        List<Path> sources = sourcesIn(pkg);
        assertThat(sources).as("sources in " + pkg).isNotEmpty();
        for (Path file : sources) {
            for (String forbidden : forbiddenPackages) {
                assertThat(importsOf(file)).as(file + " must not import " + forbidden)
                        .noneMatch(l -> l.startsWith("import " + BASE + forbidden + "."));
            }
        }
    }

    @Test
    void webDoesNotTouchPersistence() throws IOException {
        assertNoImport("web", "persistence");
    }

    @Test
    void webHasNoDirectDatabaseAccess() throws IOException {
        for (Path file : sourcesIn("web")) {
            assertThat(importsOf(file)).as(file.toString())
                    .noneMatch(l -> l.contains("JdbcClient") || l.contains("javax.sql") || l.contains("java.sql")
                            || l.contains("JdbcTemplate") || l.contains("springframework.jdbc"));
        }
    }

    @Test
    void persistenceDoesNotKnowWebOrService() throws IOException {
        assertNoImport("persistence", "web", "service");
    }

    @Test
    void serviceDoesNotKnowWeb() throws IOException {
        assertNoImport("service", "web");
    }

    @Test
    void modelDependsOnNoOtherLayer() throws IOException {
        assertNoImport("model", "web", "service", "persistence", "validation");
    }

    @Test
    void mainCodeDoesNotUseGson() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                assertThat(importsOf(file)).as(file.toString()).noneMatch(l -> l.contains("com.google.gson"));
            }
        }
    }
}
