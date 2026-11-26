package com.example.lab3.parser;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;

import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HttpFetcher {
    private static final Logger log = LoggerFactory.getLogger(HttpFetcher.class);

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final int MAX_ATTEMPTS = 4;
    private static final int TIMEOUT_MS = 30_000;

    public static volatile long delayMs = 0;

    private static final LongAdder requests = new LongAdder();
    private static final LongAdder failedFinally = new LongAdder();
    private static final Map<String, LongAdder> errors = new ConcurrentHashMap<>();

    private HttpFetcher() {}

    public static void resetStats() { requests.reset(); failedFinally.reset(); errors.clear(); }
    public static long requests() { return requests.sum(); }
    public static long failedFinally() { return failedFinally.sum(); }
    public static long totalErrors() { return errors.values().stream().mapToLong(LongAdder::sum).sum(); }

    public static Map<String, Long> errorsByType() {
        Map<String, Long> result = new TreeMap<>();
        errors.forEach((k, v) -> result.put(k, v.sum()));
        return result;
    }

    public static Document get(String url) throws IOException {
        IOException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            long pauseMs = 500L * (1L << (attempt - 1));
            delayMs = ThreadLocalRandom.current().nextInt(2000, 3001);
            if (delayMs > 0) pause(delayMs);
            
            try {
                requests.increment();
                Connection.Response res = Jsoup.connect(url)
                        .userAgent(USER_AGENT).timeout(TIMEOUT_MS)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                        .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                        .ignoreHttpErrors(true)
                        .maxBodySize(0)
                        .execute();
                int code = res.statusCode();
                if (code == 200) return res.parse();
                
                String kind = code + " - " + reason(code);
                countError(kind, url, attempt);
                last = new HttpStatusException(kind, code, url);
                if (!isRetryable(code)) break;
                
                pauseMs = Math.max(pauseMs, retryAfterMs(res));
            } catch (IOException e) {
                countError(e.getClass().getSimpleName() + ": " + e.getMessage(), url, attempt);
                last = e;
            }
            if (attempt < MAX_ATTEMPTS) pause(pauseMs);
            
        }
        failedFinally.increment();
        log.error("Не удалось загрузить {}: {}", url, last.getMessage());
        throw last;
    }

    private static void countError(String kind, String url, int attempt) {
        errors.computeIfAbsent(kind, k -> new LongAdder()).increment();
        log.warn("Ошибка {} (попытка {}/{}): {}", kind, attempt, MAX_ATTEMPTS, url);
    }

    private static boolean isRetryable(int code) {
        return code == 408 || code == 425 || code == 429 || code >= 500;
    }

    private static long retryAfterMs(Connection.Response res) {
        String h = res.header("Retry-After");
        if (h == null) return 0;
        
        try {
            return Math.min(Long.parseLong(h.trim()), 30) * 1000;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String reason(int code) {
        return switch (code) {
            case 400 -> "Bad Request";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            case 408 -> "Request Timeout";
            case 429 -> "Too Many Requests";
            case 500 -> "Internal Server Error";
            case 502 -> "Bad Gateway";
            case 503 -> "Service Temporarily Unavailable";
            case 504 -> "Gateway Timeout";
            default -> "HTTP error";
        };
    }


    private static void pause(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Загрузка прервана");
        }
    }
}
