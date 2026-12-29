package com.dishly.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HomeRecipe {
    public final String id;
    public final String name;
    public final int minutes;
    public final long publishedAt;
    public final Object photo;
    public final Map<String, String> ingredients = new LinkedHashMap<>();
    public final Map<String, String> amounts = new LinkedHashMap<>();
    public final Map<String, String> steps = new LinkedHashMap<>();
    public final List<String> allergens = new ArrayList<>();
    public final List<String> preparations = new ArrayList<>();
    public String author;
    public String authorId;
    public String story;
    public String meal;
    public String dish;
    public String diet;
    public int servings;

    public HomeRecipe(String id, String name, int minutes, long publishedAt, Object photo) {
        this.id = id;
        this.name = name;
        this.minutes = minutes;
        this.publishedAt = publishedAt;
        this.photo = photo;
    }
}
