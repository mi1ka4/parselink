package com.example.lab3.bookreviews.Bookmix_previews_addon;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;

public final class DiscussionParser {
    private static final Pattern COMMENT_ID = Pattern.compile("^comment(\\d+)$");
    private DiscussionParser() {}

    private static final String NL = "\uE000";

    public static Map<Long, String> parseTexts(Document page) {
        Map<Long, String> texts = new HashMap<>();
        for (Element c : page.select("div.item-comment[id^=comment]")) {
            Matcher m = COMMENT_ID.matcher(c.id());
            Element content = c.selectFirst("div.comment-content");
            if (m.matches() && content != null) 
                texts.put(Long.parseLong(m.group(1)), cleanText(content));
        }
        return texts;
    }


    public static String cleanText(Element source) {
        Element copy = source.clone();
        for (Element br : copy.select("br")) 
            br.replaceWith(new TextNode(NL));
        
        return copy.text().replace(NL, "\n")
                .replace("\u200E", "").replace('\u00A0', ' ')
                .replaceAll("[ \\t]*\\n[ \\t]*", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

}
