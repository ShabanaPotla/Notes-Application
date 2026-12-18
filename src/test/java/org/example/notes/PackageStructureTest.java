package org.example.notes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * REQ-032 support: the layer rules of architecture section 2. They scan the import lines of the main sources. They
 * are guards for the qualitative review (Q-012), not proof of good design.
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
    @DisplayName("REQ-032: web does not use persistence")
    void webDoesNotTouchPersistence() throws IOException {
        assertNoImport("web", "persistence");
    }

    @Test
    @DisplayName("REQ-032: web has no direct database access (java.sql.SQLException only for sanitised error logging)")
    void webHasNoDirectDatabaseAccess() throws IOException {
        for (Path file : sourcesIn("web")) {
            assertThat(importsOf(file)).as(file.toString())
                    .noneMatch(l -> l.contains("JdbcClient") || l.contains("javax.sql")
                            || (l.contains("java.sql") && !l.equals("import java.sql.SQLException;"))
                            || l.contains("JdbcTemplate") || l.contains("springframework.jdbc"));
        }
    }

    @Test
    @DisplayName("REQ-032: persistence does not use service or web")
    void persistenceDoesNotKnowWebOrService() throws IOException {
        assertNoImport("persistence", "web", "service");
    }

    @Test
    @DisplayName("REQ-032: service does not use web")
    void serviceDoesNotKnowWeb() throws IOException {
        assertNoImport("service", "web");
    }

    @Test
    @DisplayName("REQ-032: model uses no other application package")
    void modelDependsOnNoOtherLayer() throws IOException {
        assertNoImport("model", "web", "service", "persistence", "validation");
    }

    @Test
    @DisplayName("REQ-032: validation uses no other application package")
    void validationDependsOnNoOtherLayer() throws IOException {
        assertNoImport("validation", "web", "service", "persistence", "model");
    }

    @Test
    @DisplayName("REQ-032 D-12: main code does not use gson")
    void mainCodeDoesNotUseGson() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                assertThat(importsOf(file)).as(file.toString()).noneMatch(l -> l.contains("com.google.gson"));
            }
        }
    }
}
