package org.example.notes.web;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.example.notes.config.AppConfig;
import org.example.notes.service.NoteService;

/** The local HTTP server: bound to IPv4 loopback only, small fixed thread pool. */
public final class NotesServer {

    private static final int THREADS = 8;

    private final HttpServer server;
    private final ExecutorService executor;
    private final int port;
    private boolean stopped;

    /**
     * Binds the server (port 0 picks a free port) but does not start serving.
     *
     * @throws IOException when the port cannot be bound
     */
    public NotesServer(int port, NoteService service) throws IOException {
        InetAddress loopback = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});
        this.server = HttpServer.create(new InetSocketAddress(loopback, port), 0);
        this.port = server.getAddress().getPort();
        AtomicInteger counter = new AtomicInteger();
        this.executor = Executors.newFixedThreadPool(THREADS, task -> {
            Thread thread = new Thread(task, "notes-http-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        Json json = new Json();
        ErrorMapper errors = new ErrorMapper(json);
        RequestGuard guard = new RequestGuard(this.port, AppConfig.MAX_BODY_BYTES);
        server.createContext("/api/notes", new NotesApiHandler(service, guard, json, errors));
        server.createContext("/", new StaticResourceHandler(guard, errors));
        server.setExecutor(executor);
    }

    /** The bound port (the real one when constructed with port 0). */
    public int port() {
        return port;
    }

    public void start() {
        server.start();
    }

    /**
     * Stops accepting requests, waits up to the grace period for in-flight requests, then shuts the
     * executor down. Idempotent. The caller closes the database afterwards.
     */
    public synchronized void stop(int graceSeconds) {
        if (stopped) {
            return;
        }
        stopped = true;
        server.stop(graceSeconds);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(graceSeconds, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
