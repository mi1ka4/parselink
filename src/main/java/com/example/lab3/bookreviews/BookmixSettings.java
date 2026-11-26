package com.example.lab3.bookreviews;

import com.example.lab3.parser.ParserSettings;

public class BookmixSettings extends ParserSettings {
    public static final int PAGE_SIZE = 500;

    public BookmixSettings(int start, int end) {
        startPoint = start;
        endPoint = end;
        BASE_URL = "https://bookmix.ru/comments/index.phtml";
    }

    @Override
    public String getPageUrl(int pageId) {
        return BASE_URL + "?begin=" + (pageId - 1) * PAGE_SIZE + "&num_point=" + PAGE_SIZE + "&num_points=" + PAGE_SIZE;
    }
}

