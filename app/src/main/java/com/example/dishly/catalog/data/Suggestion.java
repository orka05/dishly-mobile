package com.example.dishly.catalog.data;

public final class Suggestion {
    public final String id;
    public final CatalogItem.Group group;
    public final String name;
    public final String detail;

    public Suggestion(String id, CatalogItem.Group group, String name, String detail) {
        this.id = id;
        this.group = group;
        this.name = name;
        this.detail = detail;
    }
}
