package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;

/**
 * One entry of the browser matrix (REQ-034, D-13, architecture 11.3). The Playwright Chromium and Firefox builds are
 * required; the {@code msedge} and {@code chrome} channels use an installed browser and are optional.
 */
public record BrowserSpec(String name, Engine engine, String channel, boolean required) {

    public enum Engine { CHROMIUM, FIREFOX }

    /** The browser an entry counts as evidence for. Chromium is additional evidence only (D-13). */
    public enum Evidence { FIREFOX, CHROME, EDGE, CHROMIUM_ENGINE_ONLY }

    public static final BrowserSpec CHROMIUM = new BrowserSpec("chromium", Engine.CHROMIUM, null, true);
    public static final BrowserSpec FIREFOX = new BrowserSpec("firefox", Engine.FIREFOX, null, true);
    public static final BrowserSpec EDGE = new BrowserSpec("msedge", Engine.CHROMIUM, "msedge", false);
    public static final BrowserSpec CHROME = new BrowserSpec("chrome", Engine.CHROMIUM, "chrome", false);

    /**
     * What a run of this entry is evidence for. Only the installed {@code chrome} and {@code msedge} channels count as
     * Chrome or Edge evidence; the Playwright Chromium build never does.
     */
    public Evidence evidence() {
        if (engine == Engine.FIREFOX) {
            return Evidence.FIREFOX;
        }
        if ("chrome".equals(channel)) {
            return Evidence.CHROME;
        }
        if ("msedge".equals(channel)) {
            return Evidence.EDGE;
        }
        return Evidence.CHROMIUM_ENGINE_ONLY;
    }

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
