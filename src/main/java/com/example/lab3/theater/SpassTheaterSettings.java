package com.example.lab3.theater;

import com.example.lab3.parser.ParserSettings;

public class SpassTheaterSettings extends ParserSettings {
    public SpassTheaterSettings(int start, int end) {
        startPoint = start;
        endPoint = end;
        BASE_URL = "https://ekvus-kirov.ru/afisha/";
        PREFIX = "";
    }
}
