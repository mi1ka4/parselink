package com.example.lab3.handlers.habr;

import java.util.ArrayList;
import java.util.Map;

import com.example.lab3.habr.ImageSave;
import com.example.lab3.model.Publication;
import com.example.lab3.parser.ParserWorker;

public class HabrNewData implements ParserWorker.OnNewDataHandler<ArrayList<Publication>> {
    private final Map<Long, Publication> all;

    public HabrNewData(Map<Long, Publication> all) {
        this.all = all;
    }

    @Override
    public void OnNewData(Object sender, ArrayList<Publication> args) {
        for (Publication p : args) {
            ImageSave.DownloadImage(p);
            all.put(p.getId(), p);
        }
    }
}