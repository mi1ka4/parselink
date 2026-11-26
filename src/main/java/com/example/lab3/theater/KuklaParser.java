package com.example.lab3.theater;

import java.io.IOException;
import java.net.URI;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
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

public class KuklaParser implements Parser<ArrayList<Performance>> {
    private static final Logger log = LoggerFactory.getLogger(KuklaParser.class);

    private static final String SITE = "https://kirovkukla.ru/";

    private static final String SHOW_IMAGE = "img.spec-image";

    private static final Pattern TIME = Pattern.compile("(\\d{1,2})[.:](\\d{2})");
    private static final Pattern AGE = Pattern.compile("\\d{1,2}\\+");
    private static final Pattern HOURS = Pattern.compile("(\\d+)\\s*час");
    private static final Pattern MINUTES = Pattern.compile("(\\d+)\\s*мин");

    private static final Map<String, DayOfWeek> WEEKDAYS = Map.of(
            "пн", DayOfWeek.MONDAY, "вт", DayOfWeek.TUESDAY, "ср", DayOfWeek.WEDNESDAY,
            "чт", DayOfWeek.THURSDAY, "пт", DayOfWeek.FRIDAY, "сб", DayOfWeek.SATURDAY,
            "вс", DayOfWeek.SUNDAY);

    private record ShowInfo(long durationMinutes, String imageUrl) {
    }

    private final Map<String, ShowInfo> showCache = new HashMap<>();

    @Override
    public ArrayList<Performance> Parse(Document document) {
        log.error("KuklaParser нужен номер месяца, вызывайте Parse(document, pageId)");
        return new ArrayList<>();
    }

    @Override
    public ArrayList<Performance> Parse(Document document, int pageId) {
        ArrayList<Performance> list = new ArrayList<>();
        if (pageId < 1 || pageId > KuklaSettings.MONTHS.size()) {
            log.warn("Неизвестный номер месяца в таблице: {}", pageId);
            return list;
        }
        int month = KuklaSettings.MONTHS.get(pageId - 1).number();
        int year = guessYear(month);

        Elements items = document.select("div.spec-item");
        
        if (items.isEmpty()) {
            String preview = document.text();
            log.info("Месяц {}: спектаклей нет. Ответ сервера ({} символов): {}",
                    month, preview.length(), preview.substring(0, Math.min(200, preview.length())));
            return list;
        }
        for (Element item : items) {
            try {
                Performance p = parseItem(item, month, year);
                if (p != null)list.add(p);
                
            } catch (Exception e) {
                log.warn("Не удалось разобрать спектакль (месяц {})", month, e);
            }
        }
        log.info("Месяц {}/{}: разобрано {} спектаклей", month, year, list.size());
        return list;
    }

    private int guessYear(int month) {
        LocalDate today = LocalDate.now();
        return month < today.getMonthValue() ? today.getYear() + 1 : today.getYear();
    }

    private Performance parseItem(Element item, int month, int year) {
        Element link = item.selectFirst("div.name a");
        if (link == null) {
            log.warn("Блок спектакля без названия/ссылки");
            return null;
        }
        String name = link.text().trim();
        String href = link.attr("href");
        String url = URI.create(SITE).resolve(href).toString();

        ShowInfo info = getShowInfo(url);

        return Performance.builder()
                .id(Integer.toUnsignedLong(href.hashCode()))
                .name(name)
                .date(parseDate(item, month, year))
                .duration(info.durationMinutes())
                .age(parseAge(text(item, "div.spec-age")))
                .imageUrl(info.imageUrl())
                .build();
    }

    private LocalDateTime parseDate(Element item, int month, int fallbackYear) {
        String dayText = text(item, "div.date");
        String startText = text(item, "div.start");
        if (dayText == null || startText == null) {
            log.warn("Нет даты или времени (день: '{}', время: '{}')", dayText, startText);
            return null;
        }
        Matcher t = TIME.matcher(startText);
        if (!t.find()) {
            log.warn("Не удалось разобрать время '{}'", startText);
            return null;
        }
        try {
            int day = Integer.parseInt(dayText);
            int hour = Integer.parseInt(t.group(1));
            int minute = Integer.parseInt(t.group(2));

            String weekdayText = text(item, "div.spec-date");
            DayOfWeek expected = weekdayText != null
                    ? WEEKDAYS.get(weekdayText.toLowerCase(Locale.ROOT)) : null;

            if (expected != null) {
                int thisYear = LocalDate.now().getYear();
                for (int y : new int[] { thisYear, thisYear + 1, thisYear - 1 }) {
                    try {
                        LocalDateTime d = LocalDateTime.of(y, month, day, hour, minute);
                        if (d.getDayOfWeek() == expected) return d;
                        
                    } catch (DateTimeException ignored) {
                    }
                }
                log.warn("День недели '{}' не подошёл ни к одному году для {}.{}, берём {}",
                        weekdayText, day, month, fallbackYear);
            }
            return LocalDateTime.of(fallbackYear, month, day, hour, minute);
        } catch (DateTimeException | NumberFormatException e) {
            log.warn("Некорректная дата: день '{}', время '{}', месяц {}", dayText, startText, month);
            return null;
        }
    }



    private String parseAge(String raw) {
        if (raw == null)return null;
        
        Matcher m = AGE.matcher(raw);
        return m.find() ? m.group() : null;
    }

    private String text(Element parent, String cssQuery) {
        Element e = parent.selectFirst(cssQuery);
        if (e == null) return null;
        
        String result = e.text().trim();
        return result.isEmpty() ? null : result;
    }

    //  страница спектакля 

    private ShowInfo getShowInfo(String url) {
        ShowInfo cached = showCache.get(url);
        if (cached != null) return cached;
        
        ShowInfo info = loadShowInfo(url);
        showCache.put(url, info);
        return info;
    }

    private ShowInfo loadShowInfo(String url) {
        try {
            Thread.sleep(300);
            log.info("Загрузка страницы спектакля: {}", url);
            Document page = Jsoup.connect(url).userAgent("Mozilla/5.0").timeout(15_000).get();

            long duration = parseDuration(page.text());
            String imageUrl = parseImageUrl(page);
            if (duration == 0) 
                log.warn("Не найдена продолжительность на странице {}", url);
            
            if (imageUrl == null) 
                log.warn("Не найдена афиша на странице {}", url);
            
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
        if (idx < 0) 
            idx = pageText.indexOf("Длительность");
        
        if (idx < 0) return 0;
        
        String tail = pageText.substring(idx, Math.min(pageText.length(), idx + 60));

        int end = tail.indexOf("Премьера");
        if (end > 0) tail = tail.substring(0, end);

        long minutes = 0;
        Matcher h = HOURS.matcher(tail);
        if (h.find())minutes += Long.parseLong(h.group(1)) * 60;
        
        Matcher m = MINUTES.matcher(tail);
        if (m.find())  minutes += Long.parseLong(m.group(1));
        
        return minutes;
    }

    private String parseImageUrl(Document page) {
        Element img = page.selectFirst(SHOW_IMAGE);
        if (img == null) {
            return null;
        }
        String src = img.absUrl("src");
        return src.isEmpty() ? null : src;
    }
}