package com.example.lab3.parser;

import org.jsoup.nodes.Document;

public interface Parser<T> {
    T Parse(Document document);


    default T Parse(Document document, int pageId) {
        return Parse(document);
    }
}

