package org.example.notes.config;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Application settings. Limits live here only (risk R-07).
 *
 * @param port   TCP port of the local HTTP server (1..65535)
 * @param dbPath absolute H2 database path without the {@code .mv.db} suffix
 */
public record AppConfig(int port, Path dbPath) {

    /** Maximum title length in Unicode code points (A-001). */
    public static final int MAX_TITLE_CODE_POINTS = 100;
    /** Maximum description length in Unicode code points (A-001). */
    public static final int MAX_DESCRIPTION_CODE_POINTS = 2000;
    /**
     * Column sizes are derived values: twice the limit, because H2 counts VARCHAR(n) in UTF-16 units
     * and a code point can take two units.
     */
    public static final int TITLE_COLUMN_SIZE = MAX_TITLE_CODE_POINTS * 2;
    public static final int DESCRIPTION_COLUMN_SIZE = MAX_DESCRIPTION_CODE_POINTS * 2;
    /** Request body cap in bytes. */
    public static final int MAX_BODY_BYTES = 32 * 1024;

    public static final String PORT_PROPERTY = "notebook.port";
    public static final String DB_PATH_PROPERTY = "notebook.db.path";
    public static final int DEFAULT_PORT = 8080;
    public static final String DEFAULT_DB_PATH = "./data/notebook";

    /** Reads {@code notebook.port} and {@code notebook.db.path} from the system properties. */
    public static AppConfig fromSystemProperties() {
        return of(System.getProperty(PORT_PROPERTY), System.getProperty(DB_PATH_PROPERTY));
    }

    /**
     * Builds a configuration from optional raw values.
     *
     * @throws IllegalArgumentException for an invalid port or database path
     */
    public static AppConfig of(String portValue, String dbPathValue) {
        return new AppConfig(parsePort(portValue), resolveDbPath(dbPathValue));
    }

    private static int parsePort(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_PORT;
        }
        int port;
        try {
            port = Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(PORT_PROPERTY + " must be a number between 1 and 65535.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(PORT_PROPERTY + " must be a number between 1 and 65535.");
        }
        return port;
    }

    private static Path resolveDbPath(String value) {
        String raw = (value == null || value.isBlank()) ? DEFAULT_DB_PATH : value.strip();
        Path resolved;
        try {
            resolved = Paths.get(raw).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException(DB_PATH_PROPERTY + " is not a valid path.");
        }
        String text = resolved.toString();
        if (text.indexOf(';') >= 0 || text.indexOf('"') >= 0) {
            throw new IllegalArgumentException(DB_PATH_PROPERTY + " must not contain ';' or '\"'.");
        }
        return resolved;
    }
}
