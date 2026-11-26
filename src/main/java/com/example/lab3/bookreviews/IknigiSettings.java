package com.example.lab3.bookreviews;

import com.example.lab3.parser.ParserSettings;

public class IknigiSettings extends ParserSettings {
    public IknigiSettings(int start, int end) {
        startPoint = start;
        endPoint = end;
        BASE_URL = "https://iknigi.net/otzivi-na-knigi";
    }

    @Override
    public String getPageUrl(int pageId) {
        return pageId == 1 ? BASE_URL + "/" : BASE_URL + "/page/" + pageId + "/";
    }
}