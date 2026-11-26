package com.example.lab3.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Publication {
    private long id;
    private String url;
    private String title;
    private Author author;
    private LocalDateTime publishedAt;
    private int readingTimeMinutes;
    private int views;
    private String imageUrl;
    private String imagePath;
    @Builder.Default
    private List<Hub> hubs = new ArrayList<>();
    private String previewText;
    @Builder.Default
    private List<Comment> comments = new ArrayList<>();
}