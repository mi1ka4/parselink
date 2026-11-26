package com.example.lab3.handlers.bookreview;

import java.nio.file.Path;
import java.util.Map;

import com.example.lab3.json.JsonSaver;
import com.example.lab3.model.Review;
import com.example.lab3.parser.ParserWorker;

public class ReviewCompleted implements ParserWorker.OnCompleted {
    private final Map<Long, Review> all;
    private final String fileName;
    public ReviewCompleted(Map<Long, Review> all,String filename) { this.all = all; this.fileName = filename; }

    @Override
    public void OnCompleted(Object sender) {
        JsonSaver.save(all.values(), Path.of("output", "reviews"+fileName+".json"));
    }
}
