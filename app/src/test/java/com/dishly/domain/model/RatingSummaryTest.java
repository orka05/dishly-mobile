package com.dishly.domain.model;

import org.junit.Test;
import java.util.Locale;
import static org.junit.Assert.assertEquals;

public class RatingSummaryTest {
    @Test public void emptyAndInvalidScoresDoNotCreateRatings() {
        RatingSummary scores = new RatingSummary();
        scores.add(0, true);
        scores.add(6, false);
        assertEquals("No ratings", scores.display(Locale.US));
        assertEquals(0, scores.personalRating());
    }

    @Test public void changingPersonalRatingKeepsCountAndUpdatesMean() {
        RatingSummary scores = new RatingSummary();
        scores.add(1, true);
        scores.add(4, false);
        assertEquals("2.5 (2)", scores.display(Locale.US));
        scores.add(5, true);
        assertEquals("4.5 (2)", scores.display(Locale.US));
        assertEquals(5, scores.personalRating());
    }
}
