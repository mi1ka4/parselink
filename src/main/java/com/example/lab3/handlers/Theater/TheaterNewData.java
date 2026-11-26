package com.example.lab3.handlers.Theater;

import java.util.ArrayList;
import java.util.Map;

import com.example.lab3.habr.ImageSave;
import com.example.lab3.model.Performance;
import com.example.lab3.model.Publication;
import com.example.lab3.parser.ParserWorker;

public class TheaterNewData implements ParserWorker.OnNewDataHandler<ArrayList<Performance>> {
    private final Map<Long, Performance> all;

    public TheaterNewData(Map<Long, Performance> all) {
        this.all = all;
    }

    @Override
    public void OnNewData(Object sender, ArrayList<Performance> args) {
        for (Performance p : args) {
            // ImageSave.DownloadImage(p);
            // all.put(p.getId(), p);
            System.out.print(p.toString());
            all.put(p.getId(), p);
        }
    }
}