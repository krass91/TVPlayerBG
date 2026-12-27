package com.tvplayerbg.app.model;

import java.util.ArrayList;
import java.util.List;

public class SourceData {
    public Profile profile;
    public final List<Channel> channels = new ArrayList<>();
    public final List<Category> categories = new ArrayList<>();
    public long updatedAt;
    public String subscription;
    public boolean fromCache;

    public SourceData() {
    }

    public SourceData(Profile profile) {
        this.profile = profile;
    }
}
