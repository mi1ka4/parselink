package com.example.lab3.bookreviews;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Review;
import com.example.lab3.parser.HttpFetcher;
import com.example.lab3.parser.Parser;

public class IknigiParser implements Parser<ArrayList<Review>> {
    private static final Logger log = LoggerFactory.getLogger(IknigiParser.class);

    private static final Pattern TRAILING_ID = Pattern.compile("(\\d+)$");

    private record BookInfo(String title, List<String> authors, double rating) {}

    private final Map<String, CompletableFuture<BookInfo>> bookCache = new ConcurrentHashMap<>();

    @Override
    public ArrayList<Review> Parse(Document document) {
        ArrayList<Review> list = new ArrayList<>();
        Elements comments = document.select("#dle-comments-list div[id^=comment-id-]");
        if (comments.isEmpty()) {
            log.warn("На странице не найдено ни одного отзыва: возможно, изменилась разметка или сработала защита");
            return list;
        }
        for (Element c : comments) {
            try {
                Review r = parseReview(c);
                if (r != null) list.add(r);
                
            } catch (Exception e) {
                log.warn("Не удалось разобрать отзыв {}", c.id(), e);
            }
        }
        log.info("Со страницы разобрано {} отзывов", list.size());
        return list;
    }

    private BookInfo getBook(String url, String heading) {
        CompletableFuture<BookInfo> mine = new CompletableFuture<>();
        CompletableFuture<BookInfo> existing = bookCache.putIfAbsent(url, mine);
        if (existing != null) return existing.join();
        
        BookInfo info;
        try {
            info = loadBookInfo(url, heading);
        } catch (RuntimeException e) {
            log.warn("Ошибка разбора страницы книги {}", url, e);
            info = new BookInfo(titleFromHeading(heading), authorsFromHeading(heading), 0);
        }
        mine.complete(info);
        return info;
    }

    private Review parseReview(Element c) {
        Element link = c.selectFirst("h4 a");
        if (link == null) {
            log.warn("Отзыв {} без ссылки на книгу", c.id());
            return null;
        }
        String bookUrl = link.absUrl("href");
        String heading = link.text().trim();
        BookInfo book = getBook(bookUrl, heading);

        Element reviewer = c.selectFirst("ul.comment-header [itemprop=author]");
        Element body = c.selectFirst("[itemprop=reviewBody]");

        return Review.builder()
                .id(parseTrailingId(c.id()))
                .bookTitle(book.title())
                .authors(book.authors())
                .text(body != null ? cleanText(body) : null)
                .reviewer(reviewer != null ? reviewer.text().trim() : null)
                .stars(book.rating())
                .build();
    }

    private String cleanText(Element body) {
        Element copy = body.clone();
        for (Element br : copy.select("br")) 
            br.replaceWith(new TextNode("\n"));
        
        String text = copy.wholeText().replace("\u200E", "").replace('\u00A0', ' ');
        return text.replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    //  страница книги 

    private BookInfo loadBookInfo(String url, String heading) {
        try {
            log.info("Загрузка страницы книги: {}", url);
            Document page = HttpFetcher.get(url);
            Element nameEl = page.selectFirst("h1 [itemprop=name]");
            String title = nameEl != null ? nameEl.text().trim() : titleFromHeading(heading);
            return new BookInfo(title, parseAuthors(page, heading), parseRating(page, url));
        } catch (IOException e) {
            log.warn("Не удалось загрузить страницу книги {}", url, e);
            return new BookInfo(titleFromHeading(heading), authorsFromHeading(heading), 0);
        }
    }

    private List<String> parseAuthors(Document page, String heading) {
        List<String> authors = new ArrayList<>();
        for (Element a : page.select("h1 [itemprop=author]")) {
            for (String name : a.text().split(",")) {
                name = name.trim();
                if (!name.isEmpty() && !authors.contains(name)) authors.add(name);
                
            }
        }
        return authors.isEmpty() ? authorsFromHeading(heading) : authors;
    }

    private double parseRating(Document page, String url) {
        Element el = page.selectFirst("div.rating span.rating_digits_1");
        if (el == null) {
            log.warn("Не найден рейтинг на странице {}", url);
            return 0;
        }
        try {
            return Double.parseDouble(el.text().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            log.warn("Не удалось разобрать рейтинг '{}' на странице {}", el.text(), url);
            return 0;
        }
    }

    private String titleFromHeading(String heading) {
        int i = heading.lastIndexOf(" - ");
        return i > 0 ? heading.substring(0, i).trim() : heading;
    }

    private List<String> authorsFromHeading(String heading) {
        int i = heading.lastIndexOf(" - ");
        if (i < 0) return List.of();
        
        return Arrays.stream(heading.substring(i + 3).split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private long parseTrailingId(String id) {
        Matcher m = TRAILING_ID.matcher(id);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }
}