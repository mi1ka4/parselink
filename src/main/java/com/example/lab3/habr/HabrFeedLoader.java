package com.example.lab3.habr;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.lab3.model.Publication;
import com.example.lab3.parser.ParserWorker;

public final class HabrFeedLoader {
    private HabrFeedLoader() {}

    public static List<Publication> load(int fromPage, int toPage, int threads) {

        Map<String, Publication> byUrl = new LinkedHashMap<>();

        ParserWorker<ArrayList<Publication>> worker = new ParserWorker<>(new HabrParser());
        worker.setThreads(threads);
        worker.setParserSettings(new HabrSettings(fromPage, toPage));
        worker.onNewDataList.add((ParserWorker.OnNewDataHandler<ArrayList<Publication>>)
                (sender, items) -> items.forEach(p -> {
                    if (p.getUrl() != null) {
                        byUrl.put(p.getUrl(), p);
                    }
                }));
        try {
            worker.Start();
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось загрузить ленту Хабра", e);
        }
        return new ArrayList<>(byUrl.values());
    }
}