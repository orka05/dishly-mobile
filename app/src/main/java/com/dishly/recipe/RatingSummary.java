package com.dishly.recipe;

import java.util.Locale;

final class RatingSummary {
    private int count;
    private long total;
    private int mine;

    void add(int stars, boolean own) {
        if (stars < 1 || stars > 5) return;
        if (own) {
            if (mine != 0) {
                total -= mine;
                count--;
            }
            mine = stars;
        }
        count++;
        total += stars;
    }

    int personalRating() { return mine; }

    String display(Locale locale) {
        return count == 0 ? "No ratings" :
                String.format(locale, "%.1f (%d)", (double)total / count, count);
    }
}
