package com.example.lab3.theater;

import com.example.lab3.parser.ParserSettings;

public class DramaticTheaterSettings extends ParserSettings {
    public DramaticTheaterSettings(int start, int end) {
        startPoint = start;
        endPoint = end;
        BASE_URL = "https://kirovdramteatr.ru/afisha";
        PREFIX = "";
    }
}
