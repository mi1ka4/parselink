package com.example.lab3.handlers.Theater;

import java.nio.file.Path;
import java.util.Map;

import com.example.lab3.json.JsonSaver;
import com.example.lab3.model.Performance;
import com.example.lab3.parser.ParserWorker;

public class TheaterCompleted implements ParserWorker.OnCompleted {
    private final Map<Long, Performance> all;
    private final String fileName;

    public TheaterCompleted(Map<Long, Performance> all, String filename) {
        this.all = all;
        this.fileName = filename;
    }

    @Override
    public void OnCompleted(Object sender) {
        JsonSaver.save(all.values(), Path.of("output", "publications_theater"+fileName+".json"));
        
    }
}
