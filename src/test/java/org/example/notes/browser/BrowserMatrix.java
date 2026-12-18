package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import org.opentest4j.TestAbortedException;

import java.util.concurrent.Callable;
import java.util.stream.Stream;

/**
 * The browsers every UI test runs on, and the launch policy (REQ-034, D-13, Q-010): a required browser that cannot
 * launch fails loudly, an optional one is a recorded skip.
 */
public final class BrowserMatrix {

    private BrowserMatrix() {
    }

    /** Source for {@code @MethodSource}. */
    public static Stream<BrowserSpec> browsers() {
        return Stream.of(BrowserSpec.CHROMIUM, BrowserSpec.FIREFOX, BrowserSpec.EDGE, BrowserSpec.CHROME);
    }

    /**
     * Launches a browser. A required browser that cannot be launched is a test failure (never a skip). An optional
     * browser that cannot be launched aborts the test, which JUnit reports as skipped, and the reason is recorded.
     */
    public static Browser launchOrSkip(BrowserSpec spec, Callable<Browser> launcher) {
        try {
            return launcher.call();
        } catch (Exception | LinkageError e) {
            String reason = firstLine(e.getMessage());
            if (spec.required()) {
                throw new IllegalStateException("Required browser '" + spec.name() + "' failed to launch: " + reason,
                        e);
            }
            throw new TestAbortedException("Optional browser '" + spec.name() + "' is not available: " + reason);
        }
    }

    private static String firstLine(String message) {
        if (message == null || message.isBlank()) {
            return "no message";
        }
        return message.strip().lines().findFirst().orElse("no message");
    }
}
