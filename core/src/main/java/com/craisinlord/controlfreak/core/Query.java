package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Query {
    private final List<String> words = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private final List<String> mods = new ArrayList<>();
    private final List<String> cats = new ArrayList<>();

    private static final Pattern JUNK = Pattern.compile("[\\s_'\"]");

    private Query() {
    }

    public static String norm(String text) {
        return JUNK.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    public static Query parse(String text) {
        Query query = new Query();
        for (String token : text.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (token.startsWith("key:") && token.length() > 4) {
                query.keys.add(norm(token.substring(4)));
            } else if (token.startsWith("@") && token.length() > 1) {
                query.mods.add(norm(token.substring(1)));
            } else if (token.startsWith("#") && token.length() > 1) {
                query.cats.add(norm(token.substring(1)));
            } else {
                query.words.add(token);
            }
        }
        return query;
    }

    public boolean isEmpty() {
        return this.words.isEmpty() && this.keys.isEmpty() && this.mods.isEmpty() && this.cats.isEmpty();
    }

    public boolean matches(Bind bind, String categoryLabel) {
        String name = bind.name.toLowerCase(Locale.ROOT);
        String mod = bind.modName.toLowerCase(Locale.ROOT);
        String cat = categoryLabel.toLowerCase(Locale.ROOT);
        for (String word : this.words) {
            if (!name.contains(word) && !mod.contains(word) && !cat.contains(word) && !bind.id.toLowerCase(Locale.ROOT).contains(word)) {
                return false;
            }
        }
        for (String key : this.keys) {
            if (bind.current.isNone() || !(norm(bind.keyLabel).equals(key) || norm(bind.keyOnlyLabel).equals(key))) {
                return false;
            }
        }
        for (String m : this.mods) {
            if (!norm(mod).contains(m)) {
                return false;
            }
        }
        for (String c : this.cats) {
            if (!norm(cat).contains(c)) {
                return false;
            }
        }
        return true;
    }
}
