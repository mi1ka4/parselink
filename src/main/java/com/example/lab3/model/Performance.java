package com.example.lab3.model;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Performance {
    private long id;
    private String name;
    private LocalDateTime date;
    private long duration;
    private String age;
    private String imageUrl;

}
