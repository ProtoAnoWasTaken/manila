package com.protoano.manila.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class LayoutCodec {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Set<String> TYPES = Set.of("auto", "boolean", "input", "slider");

    private LayoutCodec() {
    }

    public static Layout parse(String text) {
        if (text.length() > 1048576) {
            throw new IllegalArgumentException("Layout exceeds 1 MiB");
        }
        JsonObject root = JsonParser.parseString(text).getAsJsonObject();
        if (!Integer.valueOf(1).equals(integer(root, "schemaVersion"))) {
            throw new IllegalArgumentException("Unsupported layout schemaVersion");
        }
        List<Layout.Tab> tabs = new ArrayList<>();
        for (JsonElement entry : root.getAsJsonArray("tabs")) {
            JsonObject tab = entry.getAsJsonObject();
            List<List<Layout.Module>> rows = new ArrayList<>();
            for (JsonElement row : tab.getAsJsonArray("rows")) {
                List<Layout.Module> modules = new ArrayList<>();
                if (row.isJsonPrimitive()) {
                    for (String id : row.getAsString().split("\\|", -1)) {
                        modules.add(module(id.trim()));
                    }
                } else if (row.isJsonArray()) {
                    for (JsonElement value : row.getAsJsonArray()) {
                        modules.add(readModule(value));
                    }
                } else {
                    modules.add(readModule(row));
                }
                require(!modules.isEmpty() && modules.size() <= 4, "Rows must contain 1 to 4 modules");
                rows.add(List.copyOf(modules));
            }
            require(rows.size() <= 128, "A tab may have at most 128 rows");
            String background = string(tab, "background", "minecraft:dirt");
            require(background.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") && !background.contains(".."), "Invalid background texture");
            Integer tint = null;
            if (tab.has("tint")) {
                String color = tab.get("tint").getAsString();
                require(color.matches("#[0-9a-fA-F]{6}"), "Tint must use #RRGGBB");
                tint = Integer.parseInt(color.substring(1), 16);
            }
            tabs.add(new Layout.Tab(nonempty(string(tab, "name", "Tab")), background, tint, List.copyOf(rows)));
        }
        require(!tabs.isEmpty() && tabs.size() <= 32, "A layout must contain 1 to 32 tabs");
        return new Layout(1, nonempty(string(root, "name", "Custom")), List.copyOf(tabs));
    }

    private static Layout.Module readModule(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return module(element.getAsString());
        }
        JsonObject json = element.getAsJsonObject();
        String id = nonempty(string(json, "id", ""));
        String type = string(json, "type", "auto");
        require(TYPES.contains(type), "Unknown module type: " + type);
        List<String> rules = new ArrayList<>();
        if (json.has("rules")) {
            for (JsonElement rule : json.getAsJsonArray("rules")) {
                rules.add(nonempty(rule.getAsString()));
            }
        }
        Integer minimum = integer(json, "minimum");
        Integer maximum = integer(json, "maximum");
        require((minimum == null) == (maximum == null), "Specify both minimum and maximum");
        require(minimum == null || minimum < maximum, "Minimum must be less than maximum");
        Integer on = integer(json, "onValue");
        Integer off = integer(json, "offValue");
        require((on == null) == (off == null), "Specify both onValue and offValue");
        require(on == null || !on.equals(off), "Boolean numeric values must differ");
        return new Layout.Module(id, string(json, "label", null), string(json, "translation", null),
            type, List.copyOf(rules), minimum, maximum, on, off,
            json.has("inverted") && json.get("inverted").getAsBoolean(), string(json, "requiresMod", null));
    }

    private static Layout.Module module(String id) {
        return new Layout.Module(nonempty(id), null, null, "auto", List.of(), null, null, null, null, false, null);
    }

    private static Integer integer(JsonObject json, String key) {
        if (!json.has(key)) {
            return null;
        }
        return json.get(key).getAsBigDecimal().intValueExact();
    }

    private static String string(JsonObject json, String key, String fallback) {
        if (!json.has(key)) {
            return fallback;
        }
        return json.get(key).getAsString();
    }

    private static String nonempty(String value) {
        require(value != null && !value.isBlank() && value.length() <= 256, "Expected text of 1 to 256 characters");
        return value;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    public static String serialize(Layout layout) {
        JsonObject root = GSON.toJsonTree(layout).getAsJsonObject();
        for (JsonElement entry : root.getAsJsonArray("tabs")) {
            JsonObject tab = entry.getAsJsonObject();
            if (tab.has("tint")) {
                tab.addProperty("tint", String.format("#%06X", tab.get("tint").getAsInt()));
            }
        }
        return GSON.toJson(root) + "\n";
    }
}
