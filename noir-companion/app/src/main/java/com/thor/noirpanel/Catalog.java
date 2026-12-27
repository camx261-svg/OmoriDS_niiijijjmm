package com.thor.noirpanel;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All that was found in NoirTV's sections. Immutable. */
final class Catalog {
    static final Catalog EMPTY = new Catalog(new EnumMap<>(Section.class));

    private final Map<Section, List<Row>> rows;

    private Catalog(Map<Section, List<Row>> rows) { this.rows = rows; }

    List<Row> of(Section section) { return rows.getOrDefault(section, new ArrayList<>()); }

    Catalog with(Section section, List<Row> found) {
        Map<Section, List<Row>> next = new EnumMap<>(Section.class);
        next.putAll(rows);
        next.put(section, found);
        return new Catalog(next);
    }

    Set<String> keys() {
        Set<String> out = new HashSet<>();
        for (List<Row> all : rows.values()) for (Row r : all) for (Shelf.Card c : r.cards) out.add(c.key());
        return out;
    }

    static Row row(List<Row> rows, String name) {
        for (Row r : rows) if (r.name.equals(name)) return r;
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** What the panel shows of a section; null when nothing is known of it. */
    Shelf shelf(Section section, String name) {
        List<Row> all = of(section);
        if (all.isEmpty()) return null;
        List<String> tabs = new ArrayList<>();
        for (Row r : all) if (!r.name.isEmpty()) tabs.add(r.name);
        Row row = row(all, name);
        return new Shelf(section, row.cards, tabs, row.name, false, false, "", null, 0);
    }

    // ---- In the app's own folder

    void save(File file) throws IOException {
        try {
            JSONObject all = new JSONObject();
            for (Map.Entry<Section, List<Row>> e : rows.entrySet()) {
                JSONArray list = new JSONArray();
                for (Row r : e.getValue()) {
                    JSONArray cards = new JSONArray();
                    for (Shelf.Card c : r.cards) {
                        cards.put(new JSONArray().put(c.title).put(c.detail).put(c.number).put(c.tall));
                    }
                    list.put(new JSONObject().put("name", r.name).put("rail", r.rail).put("cards", cards));
                }
                all.put(e.getKey().name(), list);
            }
            // Never half a file: the old one stays until the new one is complete.
            File next = new File(file.getPath() + ".new");
            Files.write(next.toPath(), all.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    static Catalog load(File file) {
        if (!file.exists()) return EMPTY;
        try {
            JSONObject all = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            Map<Section, List<Row>> rows = new EnumMap<>(Section.class);
            for (Section s : Section.values()) {
                JSONArray list = all.optJSONArray(s.name());
                if (list == null) continue;
                List<Row> found = new ArrayList<>();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject r = list.getJSONObject(i);
                    JSONArray cards = r.getJSONArray("cards");
                    List<Shelf.Card> out = new ArrayList<>();
                    for (int k = 0; k < cards.length(); k++) {
                        JSONArray c = cards.getJSONArray(k);
                        out.add(new Shelf.Card(c.getString(0), c.getString(1), c.getString(2), c.getBoolean(3)));
                    }
                    found.add(new Row(r.getString("name"), r.getBoolean("rail"), out));
                }
                rows.put(s, found);
            }
            return new Catalog(rows);
        } catch (IOException | JSONException e) {
            return EMPTY;
        }
    }
}
