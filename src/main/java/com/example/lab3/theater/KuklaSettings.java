package com.example.lab3.theater;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.lab3.parser.ParserSettings;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class KuklaSettings extends ParserSettings {
    public record Month(int number, int resourceId) {}

    public static final List<Month> MONTHS = List.of(
            new Month(1, 252), new Month(2, 253), new Month(3, 255), new Month(4, 257),
            new Month(5, 259), new Month(6, 261), new Month(7, 263), new Month(8, 264),
            new Month(9, 265), new Month(10, 266), new Month(11, 267), new Month(12, 268));

    public KuklaSettings() {
        startPoint = 1;
        endPoint = MONTHS.size();
        BASE_URL = "https://kirovkukla.ru/assets/components/ajaxchunk/connector.php";
        PREFIX = "";
    }

    private static final Logger log = LoggerFactory.getLogger(KuklaSettings.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String extractHtml(String body) {
        try {
            JsonNode root = MAPPER.readTree(body);
            if (!root.path("success").asBoolean(false)) {
                log.warn("Сервер вернул ошибку: {}", root.path("error").asText(body));
                return "";
            }
            return root.path("content").asText("");
        } catch (JsonProcessingException e) {
            log.error("Ответ сервера не является JSON", e);
            return "";
        }
    }

    @Override
    public boolean isPost() {
        return true;
    }

    @Override
    public Map<String, String> getHeaders() {
        return Map.of("X-Requested-With", "XMLHttpRequest",
                      "Referer", "https://kirovkukla.ru/afisha");
    }

    @Override
    public Map<String, String> getFormData(int page) {
        return Map.of(
                "resource", "239",
                "id_res", String.valueOf(MONTHS.get(page - 1).resourceId()),
                "ajaxchunk_name", "spectacles",
                "timestamp", String.valueOf(System.currentTimeMillis()));
    }

    @Override
    public String getWarmUpUrl() {
        return "https://kirovkukla.ru/afisha";
    }
}