package org.example.notes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Q-006, requirements section 9a, D-19, C-4: tests must never open the real database file ./data/notes-v2. This guard
 * fails if the test datasource is not an in-memory database. It does not touch {@code data/notes-v2.mv.db} at all
 * (no open, no read, no timestamp check).
 */
@SpringBootTest
class TestIsolationTest {

    @Value("${spring.datasource.url}")
    private String configuredUrl;

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("Q-006 D-19: the configured test datasource URL is jdbc:h2:mem: and not the real file")
    void configuredDatasourceIsInMemoryAndNotTheRealFile() {
        assertThat(configuredUrl).startsWith("jdbc:h2:mem:").doesNotContain("notes-v2").doesNotContain("data/");
    }

    @Test
    @DisplayName("Q-006 D-19: the actual test connection is in memory and not the real file")
    void actualConnectionIsInMemoryAndNotTheRealFile() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:h2:mem:")
                    .doesNotContain("notes-v2")
                    .doesNotContain("data/");
        }
    }

    @Test
    @DisplayName("Q-006 D-19: the test properties file sets an in-memory URL and no ./data path")
    void testPropertiesFileUsesAnInMemoryUrl() throws IOException {
        // Comment lines are ignored: the file header explains the isolation and mentions ./data in words.
        String properties = new ClassPathResource("application.properties")
                .getContentAsString(StandardCharsets.UTF_8)
                .lines()
                .filter(line -> !line.trim().startsWith("#"))
                .collect(Collectors.joining("\n"));

        assertThat(properties).contains("spring.datasource.url=jdbc:h2:mem:");
        assertThat(properties).doesNotContain("jdbc:h2:file").doesNotContain("./data");
    }
}
