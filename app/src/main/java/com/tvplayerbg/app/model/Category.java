package com.tvplayerbg.app.model;

import java.util.ArrayList;
import java.util.List;

/** A channel category built from provider genres or M3U group titles. */
public class Category {
    public static final String ALL = "__all__";
    public static final String FAVOURITES = "__favourites__";

    public final String id;
    public final String name;
    public int count;

    public Category(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public static List<Category> empty() {
        return new ArrayList<>();
    }
}
