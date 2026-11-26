package com.example.lab3.handlers.habr;

import java.nio.file.Path;
import java.util.Map;

import com.example.lab3.json.JsonSaver;
import com.example.lab3.model.Publication;
import com.example.lab3.parser.ParserWorker;

public class HabrCompleted implements ParserWorker.OnCompleted {
    private final Map<Long, Publication> all;

    public HabrCompleted(Map<Long, Publication> all) {
        this.all = all;
    }

    @Override
    public void OnCompleted(Object sender) {
        JsonSaver.save(all.values(), Path.of("output", "publications_habr.json"));
    }
}
