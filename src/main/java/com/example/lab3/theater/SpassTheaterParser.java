package com.example.lab3.theater;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Performance;
import com.example.lab3.parser.Parser;

public class SpassTheaterParser implements Parser<ArrayList<Performance>> {
    private static final Logger log = LoggerFactory.getLogger(SpassTheaterParser.class);

    private static final List<String> MONTHS = List.of("января", "февраля", "марта", "апреля",
            "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря");

    private static final Pattern YEAR = Pattern.compile("\\d{4}");
    private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\s+([а-яё]+)\\s+в\\s+(\\d{1,2}):(\\d{2})");
    private static final Pattern SHOW_ID = Pattern.compile("/show/(\\d+)");
    private static final Pattern AGE = Pattern.compile("\\d{1,2}\\+");
    private static final Pattern HOURS = Pattern.compile("(\\d+)\\s*час");
    private static final Pattern MINUTES = Pattern.compile("(\\d+)\\s*мин");

    private record ShowInfo(long durationMinutes, String imageUrl) {}

    private final Map<Long, ShowInfo> showCache = new HashMap<>();

    @Override
    public ArrayList<Performance> Parse(Document document) {
        ArrayList<Performance> list = new ArrayList<>();
        log.debug("Заголовок: '{}', размер HTML: {}", document.title(), document.html().length());

        Elements items = document.select(
                "table.myafisha h2, table.myafisha tr:has(a[href*=\"/afisha/show/\"])");
        if (items.isEmpty()) {
            log.warn("На странице не найдено ни одной строки афиши");
            return list;
        }

        int year = LocalDate.now().getYear();
        for (Element el : items) {
            if (el.is("h2")) {
                Matcher m = YEAR.matcher(el.text());
                if (m.find()) year = Integer.parseInt(m.group());
                
                continue;
            }
            try {
                Performance p = parseRow(el, year);
                if (p != null) list.add(p);
                
            } catch (Exception e) {
                log.warn("Не удалось разобрать строку афиши", e);
            }
        }
        log.info("Со страницы разобрано {} спектаклей", list.size());
        return list;
    }

    private Performance parseRow(Element row, int year) {
        Element link = row.selectFirst("a[href*=\"/afisha/show/\"]");
        if (link == null) 
            return null;
        
        String url = link.absUrl("href");
        long id = parseId(url);
        String name = link.ownText().trim();
        if (name.isEmpty())log.warn("Спектакль без названия (ссылка: {})", url);
        

        ShowInfo info = id != 0 ? getShowInfo(id, url) : new ShowInfo(0, null);

        return Performance.builder()
                .id(id)
                .name(name)
                .date(parseDate(row.text(), year))
                .duration(info.durationMinutes())
                .age(parseAge(link))
                .imageUrl(info.imageUrl())
                .build();
    }

    private long parseId(String url) {
        Matcher m = SHOW_ID.matcher(url);
        if (m.find()) return Long.parseLong(m.group(1));
        
        log.warn("Не удалось получить id из ссылки '{}'", url);
        return 0;
    }

    private String parseAge(Element link) {
        Element span = link.selectFirst("span.al_s");
        String raw = span != null ? span.text() : link.text();
        Matcher m = AGE.matcher(raw);
        if (m.find()) return m.group();
        
        log.debug("У спектакля не найден возраст: '{}'", link.text());
        return null;
    }

    private LocalDateTime parseDate(String raw, int year) {
        Matcher m = DATE.matcher(raw.toLowerCase(Locale.ROOT));
        if (!m.find()) {
            log.warn("Не удалось найти дату в строке '{}'", raw);
            return null;
        }
        int month = MONTHS.indexOf(m.group(2)) + 1;
        if (month == 0) {
            log.warn("Неизвестный месяц '{}'", m.group(2));
            return null;
        }
        return LocalDateTime.of(year, month, Integer.parseInt(m.group(1)),
                Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)));
    }

    //  страница спектакля 

    private ShowInfo getShowInfo(long id, String url) {
        ShowInfo cached = showCache.get(id);
        if (cached != null) return cached;
        
        ShowInfo info = loadShowInfo(url);
        showCache.put(id, info);
        return info;
    }

    private ShowInfo loadShowInfo(String url) {
        try {
            Thread.sleep(300);
            log.info("Загрузка страницы спектакля: {}", url);
            Document page = Jsoup.connect(url).userAgent("Mozilla/5.0").timeout(15_000).get();

            long duration = parseDuration(page.text());
            String imageUrl = parseImageUrl(page);
            if (duration == 0)log.warn("Не найдена продолжительность на странице {}", url);
            
            if (imageUrl == null) log.warn("Не найдена афиша на странице {}", url);
            
            return new ShowInfo(duration, imageUrl);
        } catch (IOException e) {
            log.warn("Не удалось загрузить страницу спектакля {}", url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Загрузка страницы {} прервана", url);
        }
        return new ShowInfo(0, null);
    }

    private long parseDuration(String pageText) {
        int idx = pageText.indexOf("Продолжительность");
        if (idx < 0)return 0;
        
        String tail = pageText.substring(idx, Math.min(pageText.length(), idx + 80));
        int end = tail.indexOf("Премьера");
        if (end > 0) tail = tail.substring(0, end);
        
        long minutes = 0;
        Matcher h = HOURS.matcher(tail);
        if (h.find()) minutes += Long.parseLong(h.group(1)) * 60;
        
        Matcher m = MINUTES.matcher(tail);
        if (m.find())minutes += Long.parseLong(m.group(1));
        
        return minutes;
    }

    private String parseImageUrl(Document page) {
        Element img = page.selectFirst("img[src*=\"/media/show/\"]");
        if (img == null) return null;
        
        String src = img.absUrl("src");
        return src.isEmpty() ? null : src;
    }
}