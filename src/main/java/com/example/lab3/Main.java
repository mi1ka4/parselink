package com.example.lab3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.bookreviews.BookmixParser;
import com.example.lab3.bookreviews.BookmixSettings;
import com.example.lab3.bookreviews.IknigiParser;
import com.example.lab3.bookreviews.IknigiSettings;
import com.example.lab3.bookreviews.Bookmix_previews_addon.FullTextLoader;
import com.example.lab3.habr.HabrParser;
import com.example.lab3.habr.HabrSettings;
import com.example.lab3.habr.ImageSave;
import com.example.lab3.handlers.Theater.TheaterCompleted;
import com.example.lab3.handlers.Theater.TheaterNewData;
import com.example.lab3.handlers.bookreview.ReviewCompleted;
import com.example.lab3.handlers.bookreview.ReviewNewData;
import com.example.lab3.handlers.habr.HabrCompleted;
import com.example.lab3.handlers.habr.HabrNewData;
import com.example.lab3.json.JsonSaver;
import com.example.lab3.model.Performance;
import com.example.lab3.model.Publication;
import com.example.lab3.model.Review;
import com.example.lab3.parser.HttpFetcher;
import com.example.lab3.parser.ParserWorker;
import com.example.lab3.theater.DramaticTheaterParser;
import com.example.lab3.theater.DramaticTheaterSettings;
import com.example.lab3.theater.KuklaParser;
import com.example.lab3.theater.KuklaSettings;
import com.example.lab3.theater.SpassTheaterParser;
import com.example.lab3.theater.SpassTheaterSettings;

//mvn clean compile exec:java "-Dexec.mainClass=com.example.lab3.Main"
public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    public static void main(String[] args) throws Exception{
        habr();
        // DramTheather();
        // SpassTheather();
        // KuklaTheather();
        // Iknigi();
        // BookMix();
    }

    static void BookMix() throws Exception{
        int start = 1; int end = 262;
        int threads = 4;
        Map<Long, Review> all = collectBookmix(start, end, threads);

        JsonSaver.save(all.values(), Path.of("output", "bookmix.json"));
    }

    static Map<Long, Review> collectBookmix(int fromPage, int toPage, int threads) throws Exception {
        Path p = Path.of("parselink", "cache", "BookMix.json");

        Map<Long, Review> all = new LinkedHashMap<>();

        if (Files.isRegularFile(p))
            all = JsonSaver.load_map(p,Review.class);
        
        else{
            log.info("Файл с данными не найден, запуск процесса парсинга");
            ParserWorker<ArrayList<Review>> parser = new ParserWorker<>(new BookmixParser());
            parser.setThreads(threads);
            parser.setParserSettings(new BookmixSettings(fromPage, toPage));
            parser.onNewDataList.add(new ReviewNewData(all));
            parser.Start();

            JsonSaver.save_map(all, p);
        }
        

        FullTextLoader.load(all.values(), threads);
        return all;
    }


    static void Iknigi() throws Exception{

        int from = 1, to = 362;
        int n = 362;

        HttpFetcher.resetStats();
        Map<Long, Review> all = new LinkedHashMap<>();
        ParserWorker<ArrayList<Review>> parser = new ParserWorker<>(new IknigiParser());
        parser.setThreads(n);
        parser.setParserSettings(new IknigiSettings(from, to));
        parser.onNewDataList.add(new ReviewNewData(all));
        parser.onCompletedList.add(new ReviewCompleted(all, "_iknigi"));

        long t0 = System.nanoTime();
        parser.Start();
        double sec = (System.nanoTime() - t0) / 1e9;

        
        String line = String.format(
                "РЕЗУЛЬТАТ потоков=%d время=%.1f с отзывов=%d запросов=%d ошибок=%d не загружено=%d по типам=%s",
                n, sec, all.size(), HttpFetcher.requests(),
                HttpFetcher.totalErrors(), HttpFetcher.failedFinally(), HttpFetcher.errorsByType());
        log.info("{}", line); 
    }



    static void DramTheather() throws Exception{
        ParserWorker<ArrayList<Performance>> parser = new ParserWorker<>(new DramaticTheaterParser());
        
        int startPage = 1;
        int endPage = 1;

        Map<Long, Performance> all = new LinkedHashMap<>();

        
        parser.setParserSettings(new DramaticTheaterSettings(startPage,endPage));
        parser.onNewDataList.add(new TheaterNewData(all));
        parser.onCompletedList.add(new TheaterCompleted(all,"Dram"));
        log.info("Запуск парсера, страницы {}–{}",startPage,endPage);
        parser.Start();
        // Thread.sleep(10000);
        parser.Abort();
    }

    static void SpassTheather() throws Exception{
        ParserWorker<ArrayList<Performance>> parser = new ParserWorker<>(new SpassTheaterParser());
        
        int startPage = 1;
        int endPage = 1;

        Map<Long, Performance> all = new LinkedHashMap<>();

        
        parser.setParserSettings(new SpassTheaterSettings(startPage,endPage));
        parser.onNewDataList.add(new TheaterNewData(all));
        parser.onCompletedList.add(new TheaterCompleted(all,"Spass"));
        log.info("Запуск парсера, страницы {}–{}",startPage,endPage);
        parser.Start();
        // Thread.sleep(10000);
        parser.Abort();
    }

    static void KuklaTheather() throws Exception{
        ParserWorker<ArrayList<Performance>> parser = new ParserWorker<>(new KuklaParser());


        Map<Long, Performance> all = new LinkedHashMap<>();

        
        parser.setParserSettings(new KuklaSettings());
        parser.onNewDataList.add(new TheaterNewData(all));
        parser.onCompletedList.add(new TheaterCompleted(all,"Kukla"));
        log.info("Запуск парсера, страницы");
        parser.Start();
        // Thread.sleep(10000);
        parser.Abort();
    }

    static void habr() throws Exception{
        ParserWorker<ArrayList<Publication>> parser = new ParserWorker<>(new HabrParser());
        
        int startPage = 1;
        int endPage = 1;

        Map<Long, Publication> all = new LinkedHashMap<>();

        
        parser.setParserSettings(new HabrSettings(startPage, endPage));
        parser.onNewDataList.add(new HabrNewData(all));
        parser.onCompletedList.add(new HabrCompleted(all));
        log.info("Запуск парсера, страницы {}–{}",startPage,endPage);
        parser.Start();
        // Thread.sleep(10000);
        parser.Abort();
    }

    
}