package org.example.notes.browser;

import com.microsoft.playwright.Playwright;

import java.io.File;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Prints one line per browser run or skipped, for the verification report (REQ-013 reporting rule). */
final class BrowserReport {

    private static final Set<String> PRINTED = ConcurrentHashMap.newKeySet();

    private BrowserReport() {
    }

    static void ran(BrowserSpec spec, String version) {
        print("BROWSER-REPORT run name=" + spec.name() + " required=" + spec.required() + " version=" + version
                + " playwright=" + playwrightVersion());
    }

    static void skipped(BrowserSpec spec, String reason) {
        print("BROWSER-REPORT skipped name=" + spec.name() + " required=" + spec.required() + " reason=" + reason);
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
