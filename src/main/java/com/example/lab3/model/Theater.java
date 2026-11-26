package com.example.lab3.model;

import java.util.ArrayList;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Theater {
    private String nameTheather;
    private ArrayList<Performance> poster;
}
