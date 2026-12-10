package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;

/**
 * One entry of the browser matrix (18.3). Chromium and Firefox are the Playwright builds and are required; the
 * {@code msedge} and {@code chrome} channels use an installed browser and are optional.
 */
public record BrowserSpec(String name, Engine engine, String channel, boolean required) {

    public enum Engine { CHROMIUM, FIREFOX }

    public static final BrowserSpec CHROMIUM = new BrowserSpec("chromium", Engine.CHROMIUM, null, true);
    public static final BrowserSpec FIREFOX = new BrowserSpec("firefox", Engine.FIREFOX, null, true);
    public static final BrowserSpec EDGE = new BrowserSpec("msedge", Engine.CHROMIUM, "msedge", false);
    public static final BrowserSpec CHROME = new BrowserSpec("chrome", Engine.CHROMIUM, "chrome", false);

    /** Launches the browser headless. Throws when it cannot be launched. */
    public Browser launch(Playwright playwright) {
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions().setHeadless(true);
        if (channel != null) {
            options.setChannel(channel);
        }
        BrowserType type = engine == Engine.FIREFOX ? playwright.firefox() : playwright.chromium();
        return type.launch(options);
    }

    @Override
    public String toString() {
        return name + (required ? " (required)" : " (optional)");
    }
}
