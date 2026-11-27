package org.example.notes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AppConfigTest {

    @Test
    void defaultsAreUsedWhenNothingIsSet() {
        AppConfig config = AppConfig.of(null, null);

        assertEquals(8080, config.port());
        assertTrue(config.dbPath().isAbsolute());
        assertEquals(Paths.get("./data/notebook").toAbsolutePath().normalize(), config.dbPath());
    }

    @Test
    void blankValuesFallBackToDefaults() {
        AppConfig config = AppConfig.of("  ", " ");

        assertEquals(8080, config.port());
        assertEquals(Paths.get("./data/notebook").toAbsolutePath().normalize(), config.dbPath());
    }

    @Test
    void overridesAreApplied() {
        Path target = Paths.get("build-tmp", "other").toAbsolutePath().normalize();

        AppConfig config = AppConfig.of("9090", "build-tmp/other");

        assertEquals(9090, config.port());
        assertEquals(target, config.dbPath());
        assertTrue(config.dbPath().isAbsolute());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "0", "-1", "65536", "80.5"})
    void invalidPortIsRejected(String port) {
        assertThrows(IllegalArgumentException.class, () -> AppConfig.of(port, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"data/note;book", "data/note\"book", "data;DB_CLOSE_DELAY=0"})
    void pathWithUrlSettingCharactersIsRejected(String path) {
        assertThrows(IllegalArgumentException.class, () -> AppConfig.of(null, path));
    }

    @Test
    void columnSizesAreTwiceTheCodePointLimits() {
        assertEquals(100, AppConfig.MAX_TITLE_CODE_POINTS);
        assertEquals(2000, AppConfig.MAX_DESCRIPTION_CODE_POINTS);
        assertEquals(200, AppConfig.TITLE_COLUMN_SIZE);
        assertEquals(4000, AppConfig.DESCRIPTION_COLUMN_SIZE);
        assertEquals(32 * 1024, AppConfig.MAX_BODY_BYTES);
    }
}
