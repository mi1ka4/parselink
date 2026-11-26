package com.example.lab3.habr;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Publication;

public class ImageSave {

    private static final Logger log = LoggerFactory.getLogger(ImageSave.class);
    

    static private String extension(String url) {
        String path = URI.create(url).getPath();
        int dot = path.lastIndexOf('.');
        return dot >= 0 ? path.substring(dot) : ".jpg";
    }

    static public void DownloadImage(Publication p){
        if (p.getImageUrl() == null) return;
        try {
            log.info("Загрузка картинки {}",p.getImageUrl());
            byte[] bytes = Jsoup.connect(p.getImageUrl())
            .ignoreContentType(true)
            .maxBodySize(0)
            .execute()
            .bodyAsBytes();

            Files.createDirectories(Path.of("images"));
            Path file = Path.of("images", p.getId() + extension(p.getImageUrl()));
            Files.write(file, bytes);
            p.setImagePath(file.toString());
        } catch (Exception e) {
            log.error("Не удалось скачать картинку {} для публикации {}",p.getImageUrl(),p.getId());
        }
        

        
    }

}
