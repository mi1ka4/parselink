package com.example.lab3.bookreviews;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Review;
import com.example.lab3.parser.Parser;

public class BookmixParser implements Parser<ArrayList<Review>> {
    private static final Logger log = LoggerFactory.getLogger(BookmixParser.class);

    private static final Pattern STARS = Pattern.compile("^star(\\d)$");
    private static final Pattern COMMENT_ID = Pattern.compile("#comment(\\d+)");

    @Override
    public ArrayList<Review> Parse(Document document) {
        ArrayList<Review> list = new ArrayList<>();
        Elements blocks = document.select("div.universal-blocks:has(a[href*=\"discussion.phtml\"])");
        if (blocks.isEmpty()) {
            log.warn("На странице не найдено ни одного отзыва: возможно, изменилась разметка или сработала защита");
            return list;
        }
        for (Element block : blocks) {
            try {
                Review r = parseBlock(block);
                if (r != null) list.add(r);
                
            } catch (Exception e) {
                log.warn("Не удалось разобрать отзыв", e);
            }
        }
        log.info("Со страницы разобрано {} отзывов", list.size());
        return list;
    }

    private Review parseBlock(Element block) {
        Element link = block.selectFirst("div.universal-blocks-title a[href*=\"discussion.phtml\"]");
        if (link == null)return null;
        
        String url = link.absUrl("href");

        Element description = block.selectFirst("p.universal-blocks-description");
        String title = null;
        List<String> authors = new ArrayList<>();
        if (description != null) {
            Element book = description.selectFirst("a[href*=\"/book.phtml\"]");
            title = book != null ? book.text().trim() : null;
            for (Element a : description.select("a[href*=\"/bookauthor.phtml\"]")) {
                String name = a.text().trim();
                if (!name.isEmpty())authors.add(name);
                
            }
        }

        String snippet = snippet(block);
        boolean truncated = snippet != null && (snippet.endsWith("... Читать далее") || snippet.endsWith("… Читать далее"));
        Element reviewer = block.selectFirst("div.universal-blocks-user a.link");

        return Review.builder()
                .id(commentId(url))
                .bookTitle(title)
                .authors(authors)
                .text(snippet)
                .reviewer(reviewer != null ? reviewer.text().trim() : null)
                .stars(stars(block))
                .discussionUrl(url)
                .truncated(truncated)
                .build();
    }

    private String snippet(Element block) {
        Element content = block.selectFirst("div.universal-blocks-content");
        if (content == null) return null;
        
        for (Element p : content.children()) {
            if (p.tagName().equals("p") && !p.hasClass("universal-blocks-description") && !p.text().isBlank())
                return p.text().trim();
            
        }
        return null;
    }

    private double stars(Element block) {
        Element rating = block.selectFirst("div.rating");
        if (rating != null) {
            for (String cls : rating.classNames()) {
                Matcher m = STARS.matcher(cls);
                if (m.matches()) return Integer.parseInt(m.group(1));
                
            }
        }
        log.debug("У отзыва не найдена оценка");
        return 0;
    }

    private long commentId(String url) {
        Matcher m = COMMENT_ID.matcher(url);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }
}

