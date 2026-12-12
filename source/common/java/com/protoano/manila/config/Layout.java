package com.protoano.manila.config;

import java.util.List;

public record Layout(int schemaVersion, String name, List<Tab> tabs) {
    public record Tab(String name, String background, Integer tint, List<List<Module>> rows) {
    }

    public record Module(String id, String label, String translation, String type, List<String> rules,
                         Integer minimum, Integer maximum, Integer onValue, Integer offValue,
                         boolean inverted, String requiresMod) {
    }
}
