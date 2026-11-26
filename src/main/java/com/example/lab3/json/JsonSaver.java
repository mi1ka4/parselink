package com.example.lab3.json;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.model.Publication;
import com.example.lab3.model.Review;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

public class JsonSaver {
    private static final Logger log = LoggerFactory.getLogger(JsonSaver.class);

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();

    public static <T> void save(Collection<T> publications, Path file) {
        log.info("Сохранение {} записей в {}", publications.size(), file);
        try {
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            
            MAPPER.writerWithView(Views.Public.class).writeValue(file.toFile(), publications);
            log.info("JSON сохранён: {}", file);
        } catch (IOException e) {
            log.error("Не удалось записать JSON {}", file, e);
        }
    }

    public static <T> void save_map(Map<Long, T> map, Path path) throws IOException {
        Files.createDirectories(path.getParent());
        MAPPER.writerWithView(Views.Internal.class)
            .forType(new TypeReference<LinkedHashMap<Long, T>>() {})
            .writeValue(path.toFile(), map);
    }

    public static <T> Map<Long, T> load_map(Path path, Class<T> valueType) throws IOException {
        if (!Files.exists(path)) return new LinkedHashMap<>();
        
        JavaType mapType = MAPPER.getTypeFactory().constructMapType(LinkedHashMap.class, Long.class, valueType);
        
        return MAPPER.readValue(path.toFile(), mapType);
    }
} 
