package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A fresh browser context and page with listeners that collect console errors, page errors and requests (REQ-031: a
 * console error fails a test; REQ-034).
 */
final class BrowserSession implements AutoCloseable {

    final BrowserContext context;
    final Page page;
    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> failedRequests = Collections.synchronizedList(new ArrayList<>());
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());

    BrowserSession(Browser browser) {
        this.context = browser.newContext();
        this.page = context.newPage();
        page.onConsoleMessage(message -> {
            if ("error".equals(message.type())) {
                consoleErrors.add(message.text());
            }
        });
        page.onPageError(pageErrors::add);
        page.onRequestFailed(request -> failedRequests.add(request.method() + " " + request.url() + " "
                + request.failure()));
        page.onRequest(request -> requests.add(request.method() + " " + request.url()));
    }

    /** Number of requests seen so far with this method whose URL contains the fragment. */
    long requestCount(String method, String urlFragment) {
        synchronized (requests) {
            return requests.stream().filter(r -> r.startsWith(method + " ") && r.contains(urlFragment)).count();
        }
    }

    /**
     * Fails when the page logged a console error (a CSP violation appears here), raised a page error or had a failed
     * request. The browser's own "Failed to load resource" line for an HTTP status is ignored for the given statuses,
     * because scenarios that provoke a 400 or 404 on purpose make some browsers log it.
     */
    void assertNoBrowserErrors(int... expectedHttpStatuses) {
        List<String> unexpected = new ArrayList<>();
        synchronized (consoleErrors) {
            for (String text : consoleErrors) {
                if (!isExpectedStatusLine(text, expectedHttpStatuses)) {
                    unexpected.add(text);
                }
            }
        }
        assertThat(unexpected).as("console errors").isEmpty();
        assertThat(List.copyOf(pageErrors)).as("page errors").isEmpty();
        assertThat(List.copyOf(failedRequests)).as("failed requests").isEmpty();
    }

    private static boolean isExpectedStatusLine(String text, int[] statuses) {
        for (int status : statuses) {
            if (Pattern.compile("Failed to load resource.*\\b" + status + "\\b").matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        context.close();
    }
}
