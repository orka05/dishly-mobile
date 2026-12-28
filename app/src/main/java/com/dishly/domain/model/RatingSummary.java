package com.dishly.domain.model;

import java.util.Locale;

public final class RatingSummary {
    private int count;
    private long total;
    private int mine;
    private int monthlyCount;
    private long monthlyTotal;

    public void addDated(int stars, boolean own, long timestamp, long since, long now) {
        if (stars < 1 || stars > 5) return;
        add(stars, own);
        if (timestamp >= since && timestamp <= now) {
            monthlyTotal += stars;
            monthlyCount++;
        }
    }

    public double monthlyAverage() {
        return monthlyCount == 0 ? 0 : (double) monthlyTotal / monthlyCount;
    }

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

    public double average() { return count == 0 ? 0 : (double) total / count; }

    public int personalRating() { return mine; }

    public String display(Locale locale) {
        return count == 0 ? "No ratings" :
                String.format(locale, "%.1f (%d)", average(), count);
    }
}
