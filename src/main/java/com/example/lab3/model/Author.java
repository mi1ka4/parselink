package com.example.lab3.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Author {
    private String nickname;
    private String name;
    private Double rating;
    private Integer followersCount;
}
