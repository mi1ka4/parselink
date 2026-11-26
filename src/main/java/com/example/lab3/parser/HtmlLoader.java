package com.example.lab3.parser;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HtmlLoader {
    private static final Logger log = LoggerFactory.getLogger(HtmlLoader.class);

    private final ParserSettings settings;

    private final Map<String, String> cookies = new ConcurrentHashMap<>();


    public HtmlLoader(ParserSettings settings){
        this.settings = settings;

    }


    public Document GetSourceByPageId(int id) throws IOException {
        
        initSession();
        String currentUrl = settings.getPageUrl(id);
        log.info("Загрузка страницы id = {}, {}",id, currentUrl);
        log.debug("Cookie для запроса: {}", cookies.keySet());
        Connection connection = Jsoup.connect(currentUrl)
                .userAgent("Mozilla/5.0")
                .timeout(15_000)
                .cookies(cookies)
                .headers(settings.getHeaders());

        if (settings.isPost()) {
            Connection.Response response = connection
                    .data(settings.getFormData(id))
                    .ignoreContentType(true)
                    .method(Connection.Method.POST)
                    .execute();
            return Jsoup.parse(settings.extractHtml(response.body()), currentUrl);
        }
        return HttpFetcher.get(currentUrl);
    }


    private void initSession() throws IOException {
        String warmUp = settings.getWarmUpUrl();
        if (warmUp == null || !cookies.isEmpty()) {
            return;
        }
        log.info("Получение сессии: {}", warmUp);
        cookies.putAll(Jsoup.connect(warmUp).userAgent("Mozilla/5.0").timeout(15_000).execute().cookies());
        log.info("Сессия получена, cookie: {}", cookies.keySet());
    }
}
