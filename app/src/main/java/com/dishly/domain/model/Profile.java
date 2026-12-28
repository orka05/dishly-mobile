package com.dishly.domain.model;

import java.util.Locale;

public final class Profile {
    public final String username;
    public final String location;
    public final String bio;
    public final String photoUrl;
    public final byte[] photo;
    public final int recipeCount;

    public Profile(String username, String location, String bio, String photoUrl, long recipeCount) {
        this(username, location, bio, photoUrl, recipeCount, null);
    }

    public Profile(String username, String location, String bio, String photoUrl, long recipeCount, byte[] photo) {
        this.photo = photo;
        this.username = username.trim();
        this.location = location == null ? "" : location.trim();
        this.bio = bio == null ? "" : bio.trim();
        this.photoUrl = photoUrl != null && photoUrl.startsWith("https://") ? photoUrl : "";
        this.recipeCount = (int) Math.max(0, Math.min(Integer.MAX_VALUE, recipeCount));
    }

    public String initial() {
        return username.isEmpty() ? "" : username.substring(0, 1).toUpperCase(Locale.ROOT);
    }
}