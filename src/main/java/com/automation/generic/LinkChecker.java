package com.automation.generic;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

/**
 * GEN-03: no link on the page returns 4xx/5xx. Statuses in {@code generic.links.not.broken.statuses}
 * (default 401 auth required, 403 often bot protection, 429 rate limit, 999 LinkedIn) are notes only.
 * Only http(s) links are checked; fragments are ignored; each URL is requested once (HEAD, GET fallback)
 * with a small thread pool so the target server is not flooded.
 */
public final class LinkChecker {

    private static final String COLLECT_LINKS = "return Array.from(document.querySelectorAll('a[href]'), a => a.href);";

    private LinkChecker() {
    }

    public static CheckResult check(WebDriver driver, HttpProbe probe, GenericConfig config) {
        CheckResult result = CheckResult.of("GEN-03", "No broken links (4xx/5xx)");
        String pageHost = URI.create(driver.getCurrentUrl()).getHost();

        @SuppressWarnings("unchecked")
        List<Object> raw = (List<Object>) ((JavascriptExecutor) driver).executeScript(COLLECT_LINKS);
        Set<String> links = normalize(raw, pageHost, config.linksIncludeExternal(), config.linksIgnore(), result);

        int max = config.linksMax();
        List<String> toCheck = links.stream().limit(max).toList();
        if (links.size() > max) {
            result.note("Page has %d unique links; checked the first %d (generic.links.max)", links.size(), max);
        }
        if (toCheck.isEmpty()) {
            return result.note("No http(s) links found on the page");
        }

        Map<String, HttpProbe.Response> responses = probeAll(toCheck, probe, config.linksThreads());
        Set<Integer> notBroken = config.linksNotBrokenStatuses();
        int internal = 0;
        for (Map.Entry<String, HttpProbe.Response> entry : responses.entrySet()) {
            String link = entry.getKey();
            HttpProbe.Response response = entry.getValue();
            if (pageHost.equalsIgnoreCase(URI.create(link).getHost())) {
                internal++;
            }
            if (response.hasError()) {
                result.problem("%s -> no response (%s)", link, response.error());
            } else if (notBroken.contains(response.status())) {
                result.note("%s -> HTTP %d (in generic.links.not.broken.statuses, not counted as broken)", link,
                        response.status());
            } else if (response.status() >= 400) {
                result.problem("%s -> HTTP %d", link, response.status());
            }
        }
        result.note("Checked %d links (%d internal, %d external)", responses.size(), internal,
                responses.size() - internal);
        return result;
    }

    private static Set<String> normalize(List<Object> raw, String pageHost, boolean includeExternal,
                                         Optional<Pattern> ignore, CheckResult result) {
        Set<String> links = new LinkedHashSet<>();
        int ignored = 0;
        for (Object item : raw) {
            if (item == null) {
                continue;
            }
            String href = item.toString().trim();
            String lower = href.toLowerCase(Locale.ROOT);
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                continue;
            }
            int hash = href.indexOf('#');
            String url = hash >= 0 ? href.substring(0, hash) : href;
            String host;
            try {
                host = URI.create(url).getHost();
            } catch (IllegalArgumentException e) {
                result.problem("Malformed link href: %s", href);
                continue;
            }
            boolean external = host == null || !host.equalsIgnoreCase(pageHost);
            if ((external && !includeExternal) || (ignore.isPresent() && ignore.get().matcher(url).find())) {
                ignored++;
                continue;
            }
            links.add(url);
        }
        if (ignored > 0) {
            result.note("Skipped %d links (external disabled or generic.links.ignore)", ignored);
        }
        return links;
    }

    private static Map<String, HttpProbe.Response> probeAll(List<String> links, HttpProbe probe, int threads) {
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(threads, links.size()));
        try {
            List<Future<HttpProbe.Response>> futures = new ArrayList<>();
            for (String link : links) {
                futures.add(pool.submit(() -> probe.headOrGet(link)));
            }
            Map<String, HttpProbe.Response> responses = new LinkedHashMap<>();
            for (int i = 0; i < links.size(); i++) {
                responses.put(links.get(i), futures.get(i).get());
            }
            return responses;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Link check interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Link check failed", e.getCause());
        } finally {
            pool.shutdownNow();
        }
    }
}
