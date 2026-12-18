package org.example.notes.browser;

import com.microsoft.playwright.Playwright;

import java.io.File;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prints one line per browser entry, "ran" or "skipped" with the reason, for the verification report (REQ-034, D-13).
 * A skip is never reported as a pass, and the Chromium build is labelled as additional evidence only.
 */
final class BrowserReport {

    private static final Set<String> PRINTED = ConcurrentHashMap.newKeySet();

    private BrowserReport() {
    }

    static String ranLine(BrowserSpec spec, String version) {
        return "BROWSER-REPORT ran name=" + spec.name() + " required=" + spec.required()
                + " evidence=" + spec.evidence() + " version=" + version + " playwright=" + playwrightVersion();
    }

    static String skippedLine(BrowserSpec spec, String reason) {
        return "BROWSER-REPORT skipped name=" + spec.name() + " required=" + spec.required()
                + " evidence=" + spec.evidence() + " reason=" + reason;
    }

    static void ran(BrowserSpec spec, String version) {
        print(ranLine(spec, version));
    }

    static void skipped(BrowserSpec spec, String reason) {
        print(skippedLine(spec, reason));
    }

    private static void print(String line) {
        if (PRINTED.add(line)) {
            System.out.println(line);
        }
    }

    static String playwrightVersion() {
        try {
            File jar = new File(Playwright.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return jar.getName().replace("playwright-", "").replace(".jar", "");
        } catch (URISyntaxException | RuntimeException e) {
            return "unknown";
        }
    }
}
