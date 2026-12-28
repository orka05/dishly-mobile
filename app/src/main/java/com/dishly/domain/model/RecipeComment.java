package com.dishly.domain.model;

import java.util.Date;
import java.util.List;

public final class RecipeComment {
    public final String id;
    public final String author, uid;
    public final String parent;
    public final String text;
    public final Date created;
    public final List<byte[]> photos;
    public final boolean own;

    public RecipeComment(String id, String uid, String author, String parent, String text, Date created,
                         List<byte[]> photos, boolean own) {
        this.id = id;
        this.uid = uid;
        this.author = author;
        this.parent = parent;
        this.text = text;
        this.created = created;
        this.photos = photos;
        this.own = own;
    }
}