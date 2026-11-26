package com.example.lab3.bookreviews.Bookmix_previews_addon;

import org.slf4j.LoggerFactory;

import com.example.lab3.model.Review;
import com.example.lab3.parser.HttpFetcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;

public final class FullTextLoader {
    private static final Logger log = LoggerFactory.getLogger(FullTextLoader.class);
    private static final Pattern BOOK_ID = Pattern.compile("[?&]id=(\\d+)");

    private static int book_count = 0;

    private FullTextLoader() {}


    public static void load(Collection<Review> reviews, int threads) {
        Map<Long, List<Review>> byBook = new LinkedHashMap<>();
        int needed = 0;
        for (Review r : reviews) {
            if (!r.isTruncated()) continue;
            
            Matcher m = BOOK_ID.matcher(r.getDiscussionUrl());
            if (m.find()) {
                byBook.computeIfAbsent(Long.parseLong(m.group(1)), k -> new ArrayList<>()).add(r);
                needed++;
            }
        }
        log.info("Полный текст нужен для {} отзывов из {} книг, потоков: {}", needed, byBook.size(), threads);

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (Map.Entry<Long, List<Review>> e : byBook.entrySet()) 
            pool.submit(() -> loadBook(e.getKey(), e.getValue()));
        
        pool.shutdown();
        try {
            pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException ex) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static void loadBook(long bookId, List<Review> needed) {
        String url = "https://bookmix.ru/discussion.phtml?id=" + bookId;
        book_count++;
        log.info("Обработка книги {}",book_count);
        try {
            Map<Long, String> texts = DiscussionParser.parseTexts(HttpFetcher.get(url));
            for (Review r : needed) {
                String full = texts.get(r.getId());
                if (full != null && !full.isBlank()) {
                    r.setText(full);
                    r.setTruncated(false);
                }
                else log.warn("Полный текст отзыва {} не найден на странице {}", r.getId(), url);
                
            }
        } catch (IOException e) {
            log.error("Не удалось загрузить обсуждение книги {}: {}", bookId, e.getMessage());
        } catch (Exception e) {
            log.error("Ошибка при обработке обсуждения книги {}", bookId, e);
        }
    }
}

