package com.example.lab3.model;


import java.util.List;

import com.example.lab3.json.Views;
import com.fasterxml.jackson.annotation.JsonView;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Review {
    @JsonView(Views.Public.class) private long id;
    @JsonView(Views.Public.class) private String bookTitle;
    @JsonView(Views.Public.class) private List<String> authors;
    @JsonView(Views.Public.class) private String text;
    @JsonView(Views.Public.class) private String reviewer;
    @JsonView(Views.Public.class) private double stars;

    @JsonView(Views.Internal.class) private String discussionUrl;
    @JsonView(Views.Internal.class) private boolean truncated;      

}