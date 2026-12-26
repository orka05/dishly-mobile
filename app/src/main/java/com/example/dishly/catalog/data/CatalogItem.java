package com.example.dishly.catalog.data;

import java.text.Normalizer;
import java.util.Date;
import java.util.Locale;

public final class CatalogItem {
    public enum Group { MEAL, DISH, DIET, INGREDIENT, ALLERGEN;
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final String id;
    public final Group group;
    public final String name;
    public final boolean active;
    public final Date updatedAt;
    public final Long usageCount;
    public final String examples;

    public CatalogItem(String id, Group group, String name, boolean active, Date updatedAt,
                       Long usageCount, String examples) {
        this.id = id;
        this.group = group;
        this.name = name;
        this.active = active;
        this.updatedAt = updatedAt;
        this.usageCount = usageCount;
        this.examples = examples;
    }

    public static String normalize(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFC)
                .replaceAll("[\\s\\p{Z}]+", " ").trim();
    }

    public static boolean validName(String name) {
        return name.length() <= 60 && name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} '&(),.-]*")
                && normalize(name).equals(name)
                && name.toLowerCase(Locale.ROOT).matches("[\\p{Ll}\\p{Lo}\\p{N} '&(),.-]+");
    }

    public static String key(Group group, String name) {
        return group.key() + ":" + normalize(name).toLowerCase(Locale.ROOT);
    }
}
