package org.example;

import java.time.Clock;
import org.example.notes.NotesApplication;
import org.example.notes.config.AppConfig;
import org.example.notes.persistence.Database;

/** Starts the Notes application on 127.0.0.1. */
public class Main {

    private static final System.Logger LOG = System.getLogger(Main.class.getName());

    public static void main(String[] args) {
        // JDK HttpServer has no default request timeout; bound slow clients (seconds).
        setIfAbsent("sun.net.httpserver.maxReqTime", "30");
        setIfAbsent("sun.net.httpserver.maxRspTime", "30");
        try {
            AppConfig config = AppConfig.fromSystemProperties();
            LOG.log(System.Logger.Level.INFO, "Database file: {0}.mv.db", config.dbPath());
            Database database = Database.file(config.dbPath());
            NotesApplication application = NotesApplication.start(database, config.port(), Clock.systemUTC());
            Runtime.getRuntime().addShutdownHook(new Thread(application::stop, "notes-shutdown"));
            LOG.log(System.Logger.Level.INFO, "Notes available at http://localhost:{0}/", String.valueOf(application.port()));
        } catch (Exception e) {
            // Cause chain (class and message) only: no request has been served yet, so no note content
            // can be in these messages, and no credentials exist.
            LOG.log(System.Logger.Level.ERROR, "Startup failed: {0}", describe(e));
            System.exit(1);
        }
    }

    private static String describe(Throwable error) {
        StringBuilder text = new StringBuilder();
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (text.length() > 0) {
                text.append(" <- caused by ");
            }
            text.append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
        }
        return text.toString();
    }

    private static void setIfAbsent(String name, String value) {
        if (System.getProperty(name) == null) {
            System.setProperty(name, value);
        }
    }
}
