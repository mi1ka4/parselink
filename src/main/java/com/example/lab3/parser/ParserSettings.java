package com.example.lab3.parser;

import java.util.Map;

public abstract class ParserSettings {
    // Адрес сайта
    public String BASE_URL;
    // префикс страницы
    public String PREFIX;
    // начало пагинации
    protected int startPoint;
    // конец пагинации
    protected int endPoint;

    int getStartPoint(){ return startPoint;}
    int getEndPoint(){ return endPoint;}

    public boolean isPost() { return false; }
    public Map<String, String> getFormData(int pageId) { return Map.of(); }
    public Map<String, String> getHeaders() { return Map.of(); }
    public String getWarmUpUrl() { return null; }
    public String extractHtml(String responseBody) {return responseBody;}
    
    public String getPageUrl(int pageId) {
        String url = (PREFIX == null || PREFIX.isEmpty()) ? BASE_URL : BASE_URL + "/" + PREFIX;
        return url.replace("{CurrentId}", Integer.toString(pageId));
    }
}

