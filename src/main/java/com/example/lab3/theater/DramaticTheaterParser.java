package com.example.lab3.theater;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Performance;
import com.example.lab3.parser.Parser;

public class DramaticTheaterParser implements Parser<ArrayList<Performance>> {
    private static final Logger log = LoggerFactory.getLogger(DramaticTheaterParser.class);

    private static final List<String> MONTHS = List.of("января", "февраля", "марта", "апреля",
            "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря");

    private static final Pattern YEAR = Pattern.compile("\\d{4}");
    private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\s+([а-яё]+)\\s+в\\s+(\\d{1,2}):(\\d{2})");
    private static final Pattern SHOW_ID = Pattern.compile("/shows/(\\d+)");
    private static final Pattern HOURS = Pattern.compile("(\\d+)\\s*час");
    private static final Pattern MINUTES = Pattern.compile("(\\d+)\\s*мин");

    @Override
    public ArrayList<Performance> Parse(Document document) {
        ArrayList<Performance> list = new ArrayList<>();
        log.debug("Заголовок: '{}', размер HTML: {}", document.title(), document.html().length());

        Elements items = document.select("#list_afisha p.h2, #list_afisha div.t_afisha");
        if (items.isEmpty()) {
            log.warn("На странице не найдено ни одного блока афиши: возможно, изменилась разметка или сработала защита");
            return list;
        }

        int year = LocalDate.now().getYear();
        for (Element el : items) {
            if (el.is("p.h2")) {
                Matcher m = YEAR.matcher(el.text());
                if (m.find()) year = Integer.parseInt(m.group());
                
                continue;
            }
            try {
                list.add(parsePerformance(el, year));
            } catch (Exception e) {
                log.warn("Не удалось разобрать блок спектакля", e);
            }
        }
        log.info("Со страницы разобрано {} спектаклей", list.size());
        return list;
    }

    private Performance parsePerformance(Element el, int year) {
        Element link = el.selectFirst("h3 a"); 
        String href = link != null ? link.attr("href") : null;
        String name = link != null ? link.ownText().trim() : null;
        if (name == null || name.isEmpty()) 
            log.warn("Спектакль без названия (href: {})", href);
        

        String age = text(el, "div.value_limit");
        if (age == null) {
            age = text(el, "span.value_limit_m");
        }

        return Performance.builder()
                .id(parseId(href))
                .name(name)
                .date(parseDate(text(el, "div.date_afisha"), year))
                .duration(parseDuration(durationText(el)))
                .age(age)
                .imageUrl(parseImageUrl(el))
                .build();
    }

    private long parseId(String href) {
        if (href == null) return 0;
        
        Matcher m = SHOW_ID.matcher(href);
        if (m.find()) 
            return Long.parseLong(m.group(1));
    
        log.warn("Не удалось получить id из ссылки '{}'", href);
        return 0;
    }

    private LocalDateTime parseDate(String raw, int year) {
        if (raw == null)  return null;
        
        Matcher m = DATE.matcher(raw.toLowerCase(Locale.ROOT));
        if (!m.find()) {
            log.warn("Не удалось разобрать дату '{}'", raw);
            return null;
        }
        int month = MONTHS.indexOf(m.group(2)) + 1;
        if (month == 0) {
            log.warn("Неизвестный месяц в дате '{}'", raw);
            return null;
        }
        return LocalDateTime.of(year, month, Integer.parseInt(m.group(1)),
                Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)));
    }

    private String durationText(Element el) {
        Element label = el.selectFirst("span.name_hrono");
        if (label == null || label.parent() == null)return null;
        
        return label.parent().ownText().trim();
    }

    private long parseDuration(String raw) {
        if (raw == null || raw.isEmpty()) return 0;
        
        long minutes = 0;
        Matcher h = HOURS.matcher(raw);
        if (h.find()) minutes += Long.parseLong(h.group(1)) * 60;
        
        Matcher m = MINUTES.matcher(raw);
        if (m.find()) minutes += Long.parseLong(m.group(1));
        
        if (minutes == 0) log.warn("Не удалось разобрать продолжительность '{}'", raw);
        
        return minutes;
    }

    private String parseImageUrl(Element el) {
        Element img = el.selectFirst("img");
        if (img == null) return null;
        
        String src = img.absUrl("src");
        if (src.isEmpty()) src = img.absUrl("data-src");
        
        return src.isEmpty() ? null : src;
    }

    private String text(Element parent, String cssQuery) {
        Element e = parent.selectFirst(cssQuery);
        if (e == null) return null;
        
        String result = e.text().trim();
        return result.isEmpty() ? null : result;
    }
}