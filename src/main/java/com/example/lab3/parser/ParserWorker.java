package com.example.lab3.parser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.jsoup.HttpStatusException;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ParserWorker<T> {
    private static final Logger log = LoggerFactory.getLogger(ParserWorker.class);

    Parser<T> parser;
    ParserSettings parserSettings;
    HtmlLoader loader;
    private volatile boolean isActive;
    private int threads = 1;
    private final Object handlerLock = new Object();

    public ArrayList<OnNewDataHandler> onNewDataList = new ArrayList<>();
    public ArrayList<OnCompleted> onCompletedList = new ArrayList<>();

    Parser<T> getParser() { return parser; }
    void setParser(Parser<T> p) { parser = p; }

    ParserSettings getParserSettings() { return parserSettings; }
    public void setParserSettings(ParserSettings p) {
        parserSettings = p;
        loader = new HtmlLoader(parserSettings);
    }

    public void setThreads(int threads) { this.threads = Math.max(1, threads); }

    public ParserWorker(Parser<T> parser) { this.parser = parser; }

    public void Start() throws IOException {
        isActive = true;
        Worker();
    }

    public void Abort() { isActive = false; }

    private void Worker() {
        int first = parserSettings.getStartPoint();
        int last = parserSettings.getEndPoint();
        log.info("Старт парсинга: страницы {}–{}, потоков: {}", first, last, threads);
        long started = System.nanoTime();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int i = first; i <= last; i++) {
            final int page = i;
            pool.submit(() -> processPage(page));
        }
        pool.shutdown();
        try {
            pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        synchronized (handlerLock) {
            for (OnCompleted h : onCompletedList) h.OnCompleted(this);
            
        }
        isActive = false;
        log.info("Парсинг завершён за {} мс", (System.nanoTime() - started) / 1_000_000);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void processPage(int page) {
        if (!isActive) {
            log.warn("Страница {} пропущена: парсинг прерван", page);
            return;
        }
        try {
            Document document = loader.GetSourceByPageId(page);
            T result = parser.Parse(document, page);
            synchronized (handlerLock) {
                for (OnNewDataHandler h : onNewDataList) 
                    h.OnNewData(this, result);
                
            }
            log.info("Страница {} обработана", page);
        } catch (IOException e) {
            log.error("Страница {} не загружена: {}", page, e.getMessage());
        } catch (Exception e) {
            log.error("Ошибка при обработке страницы {}", page, e);
        }
    }

    public interface OnNewDataHandler<T> {
        void OnNewData(Object sender, T e);
    }

    public interface OnCompleted {
        void OnCompleted(Object sender);
    }
}