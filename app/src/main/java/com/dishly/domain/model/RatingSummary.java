package com.dishly.domain.model;

import java.util.Locale;

public final class RatingSummary {
    private int count;
    private long total;
    private int mine;

    public void add(int stars, boolean own) {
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

    public int personalRating() { return mine; }

    public String display(Locale locale) {
        return count == 0 ? "No ratings" :
                String.format(locale, "%.1f (%d)", (double)total / count, count);
    }
}
