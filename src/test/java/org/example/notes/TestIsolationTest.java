package org.example.notes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** AD-15, R-12: tests must never open the real database file ./data/notes-v2. */
@SpringBootTest
class TestIsolationTest {

    private static final Path REAL_DB = Path.of("data", "notes-v2.mv.db");

    private static boolean existedBefore;
    private static Instant modifiedBefore;

    @Value("${spring.datasource.url}")
    private String configuredUrl;

    @Autowired
    private DataSource dataSource;

    @BeforeAll
    static void recordRealDatabaseState() throws IOException {
        existedBefore = Files.exists(REAL_DB);
        modifiedBefore = existedBefore ? Files.getLastModifiedTime(REAL_DB).toInstant() : null;
    }

    @AfterAll
    static void realDatabaseIsUnchanged() throws IOException {
        assertThat(Files.exists(REAL_DB)).isEqualTo(existedBefore);
        if (existedBefore) {
            assertThat(Files.getLastModifiedTime(REAL_DB).toInstant()).isEqualTo(modifiedBefore);
        }
    }

    @Test
    void configuredDatasourceIsInMemoryAndNotTheRealFile() {
        assertThat(configuredUrl).startsWith("jdbc:h2:mem:").doesNotContain("notes-v2").doesNotContain("./data");
    }

    @Test
    void actualConnectionIsInMemoryAndNotTheRealFile() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:h2:mem:")
                    .doesNotContain("notes-v2")
                    .doesNotContain("./data");
        }
    }
}
