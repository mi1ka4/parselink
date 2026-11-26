package com.example.lab3.handlers.bookreview;

import java.util.ArrayList;
import java.util.Map;

import com.example.lab3.model.Review;
import com.example.lab3.parser.ParserWorker;

public class ReviewNewData implements ParserWorker.OnNewDataHandler<ArrayList<Review>>{
    private final Map<Long, Review> all;
    public ReviewNewData(Map<Long, Review> all) { this.all = all; }

    @Override
    public void OnNewData(Object sender, ArrayList<Review> args) {
        for (Review r : args) all.put(r.getId(), r);
        
    }
}
