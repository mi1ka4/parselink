package com.example.lab3.habr;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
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

import com.example.lab3.model.Author;
import com.example.lab3.model.Comment;
import com.example.lab3.model.Hub;
import com.example.lab3.model.Publication;
import com.example.lab3.parser.HttpFetcher;
import com.example.lab3.parser.Parser;

public class HabrParser implements Parser<ArrayList<Publication>> {
    private static final Logger log = LoggerFactory.getLogger(HabrParser.class);

    @Override
    public ArrayList<Publication> Parse(Document document) {
        ArrayList<Publication> list = new ArrayList<Publication>();
        // получение списка названий статей

        
        Elements articles = document.select("article.tm-articles-list__item");

        if (articles.isEmpty()) log.error("articles.isEmpty() На странице не найдено ни одной статьи, возможно изменилась разметка или сработала защита");
        for (Element article : articles) {
            Element titleLink = article.selectFirst("a.tm-title__link");
            Element authorEl  = article.selectFirst("a.tm-user-info__username");
            LocalDateTime publishDate = parseDate(attr(article, "time[datetime]", "datetime"));
            String url = titleLink != null ? titleLink.absUrl("href") : null;
            // 
            int readTime = parseReadingTime(text(article,"span.tm-article-reading-time__label"));
            Element counter = article.selectFirst(".tm-icon-counter__value");
            int views = parseViews(counter.attr("title"));
            // int views = parseViews(text(article,"span.tm-icon-counter__value"));
            String prevText = text(article,"div.article-formatted-body");

            Publication p = Publication.builder()
                    .id(Long.parseLong(article.id()))
                    .url(url)
                    .readingTimeMinutes(readTime)
                    .title(titleLink != null ? titleLink.text().trim() : null)
                    .author(loadAuthor(authorEl))
                    .publishedAt(publishDate)
                    .views(views)
                    .previewText(prevText)
                    .hubs(parseHubs(article))
                    .imageUrl(parseImageUrl(article))
                    .comments(loadComments(url))
                    .build();
            list.add(p);
        }
        log.info("Со страницы разобрано {} публикаций",list.size());
        // System.out.println("Размер HTML: " + document.html().length());
        // System.out.println(document.title());
        return list;
    }


    private final Map<String, CompletableFuture<Author>> authorCache = new ConcurrentHashMap<>();

    private Author loadAuthor(Element link) {
        if (link == null) return null;
        
        String listNickname = link.text().trim();
        String url = link.absUrl("href");
        if (url.isEmpty()) 
            return new Author(listNickname, null, null, null);
        

        CompletableFuture<Author> mine = new CompletableFuture<>();
        CompletableFuture<Author> existing = authorCache.putIfAbsent(url, mine);
        if (existing != null) return existing.join();
        
        Author author;
        try {
            author = fetchAuthor(url, listNickname);
        } catch (RuntimeException e) {
            log.warn("Ошибка разбора профиля {}", url, e);
            author = new Author(listNickname, null, null, null);
        }
        mine.complete(author);
        return author;
    }

    private Author fetchAuthor(String url, String fallbackNickname) {
        try {
            Document page = HttpFetcher.get(url);
            Element card = page.selectFirst("div.user-card");
            if (card == null) {
                log.warn("На странице {} не найдена карточка автора", url);
                return new Author(fallbackNickname, null, null, null);
            }
            String nickname = text(card, "a.nickname");
            nickname = nickname != null ? nickname.replaceFirst("^@", "") : fallbackNickname;

            Double rating = parseNumber(statValue(card, "Рейтинг"));
            Double followers = parseNumber(statValue(card, "Подписчики"));
            return new Author(nickname, text(card, "span.name"), rating,
                    followers != null ? (int) Math.round(followers) : null);
        } catch (IOException e) {
            log.warn("Не удалось загрузить профиль {}: {}", url, e.getMessage());
            return new Author(fallbackNickname, null, null, null);
        }
    }

    private String statValue(Element card, String label) {
        for (Element stat : card.select("div.stat")) {
            Element l = stat.selectFirst("div.label");
            if (l != null && l.text().trim().equalsIgnoreCase(label)) {
                Element counter = stat.selectFirst("div.counter");
                return counter != null ? counter.text().trim() : null;
            }
        }
        return null;
    }

    private Double parseNumber(String raw) {
        if (raw == null || raw.isBlank()) return null;
        
        String s = raw.trim().toUpperCase()
            .replaceAll("[\\p{Z}\\s]+", "")
            .replace('\u2212', '-')
            .replace("+", "")
            .replace(',', '.');
        double multiplier = 1;
        if (s.endsWith("K") || s.endsWith("К")) {
            multiplier = 1_000;
            s = s.substring(0, s.length() - 1);
        } else if (s.endsWith("M") || s.endsWith("М")) {
            multiplier = 1_000_000;
            s = s.substring(0, s.length() - 1);
        }
        try {
            return Double.parseDouble(s) * multiplier;
        } catch (NumberFormatException e) {
            log.warn("Не удалось разобрать число '{}'", raw);
            return null;
        }
    }

    private static final Pattern HUB_SLUG = Pattern.compile("/hubs/([^/?#]+)");

    private List<Hub> parseHubs(Element article) {
        List<Hub> hubs = new ArrayList<>();
        for (Element link : article.select("a.tm-publication-hub__link[href*=\"/hubs/\"]")) {
            Element titleEl = link.selectFirst("span:not(.tm-article-snippet__profiled-hub)");
            String title = titleEl != null ? titleEl.text().trim() : "";
            if (title.isEmpty()) {
                log.warn("Рубрика без названия (ссылка: {})", link.attr("href"));
                continue;
            }
            hubs.add(new Hub(title, parseHubSlug(link.attr("href"))));
        }
        return hubs;
    }

    private String parseHubSlug(String href) {
        Matcher m = HUB_SLUG.matcher(href);
        if (m.find()) {
            return m.group(1);
        }
        log.warn("Не удалось получить slug рубрики из ссылки '{}'", href);
        return null;
    }

    private static final String NL = "\uE000";

    private List<Comment> loadComments(String articleUrl) {
        if (articleUrl == null || articleUrl.isBlank()) 
            return new ArrayList<>();
        
        String url = articleUrl.endsWith("/") ? articleUrl + "comments/" : articleUrl + "/comments/";
        try {
            Document page = HttpFetcher.get(url);
            List<Comment> comments = new ArrayList<>();
            for (Element thread : page.select("div.tm-comments__tree > section.tm-comment-thread")) {
                Element root = thread.selectFirst("article.tm-comment-thread__comment");
                if (root == null) continue;
                
                Comment c = parseComment(root);
                if (c != null) comments.add(c);
                
            }
            log.debug("Комментарии {}: найдено веток {}", url, comments.size());
            return comments;
        } catch (IOException e) {
            log.warn("Не удалось загрузить комментарии {}: {}", url, e.getMessage());
            return new ArrayList<>();
        }
    }

    private Comment parseComment(Element article) {
        String author = text(article, "a.tm-user-info__username");
        Element body = article.selectFirst("div.tm-comment__body-content");
        String text = body != null ? commentText(body) : null;
        if (author == null && text == null) return null;
        
        return new Comment(author, parseDate(attr(article, "time[datetime]", "datetime")), text);
    }

    private String commentText(Element body) {
        Element copy = body.clone();
        for (Element br : copy.select("br")) {
            br.replaceWith(new TextNode(NL));
        }
        for (Element block : copy.select("p, li, pre, blockquote")) {
            block.appendText(NL);
        }
        return copy.text().replace(NL, "\n")
                .replace("\u200E", "").replace('\u00A0', ' ')
                .replaceAll("[ \\t]*\\n[ \\t]*", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private int parseViews(String raw) {
        Double value = parseNumber(raw);
        return value == null ? 0 : (int) Math.round(value);
    }

    private String parseImageUrl(Element article) {
        Element img = article.selectFirst("img.lead-image");
        if (img == null)return null;
        
        String src = img.absUrl("src");
        if (src.isEmpty())src = img.absUrl("data-src");
        
        return src.isEmpty() ? null : src;
    }

    private String text(Element parent, String cssQuery) {
        Element el = parent.selectFirst(cssQuery);
        if (el == null) return null;
        
        String result = el.text().trim();
        return result.isEmpty() ? null : result;
    }

    private int parseReadingTime(String raw) {
        if (raw == null) return 0;
        
        String digits = raw.replaceAll("\\D", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    private LocalDateTime parseDate(String iso) {
        if (iso == null) return null;
        try {
            return OffsetDateTime.parse(iso)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDateTime();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    // Значение атрибута первого элемента по селектору или null
    private String attr(Element parent, String cssQuery, String attribute) {
        Element el = parent.selectFirst(cssQuery);
        if (el == null || !el.hasAttr(attribute))return null;
        
        return el.attr(attribute);
    }


    
    
}

