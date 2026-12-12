package com.protoano.manila.api;

import com.protoano.manila.config.Layout;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.components.AbstractWidget;

public final class ManilaRegistry {
    public interface ModuleFactory {
        AbstractWidget create(CreateWorldScreen screen, Layout.Module module);
    }

    public record RulePresentation(String translation, Integer minimum, Integer maximum) {
        public RulePresentation {
            if ((minimum == null) != (maximum == null) || minimum != null && minimum >= maximum) {
                throw new IllegalArgumentException("Invalid rule bounds");
            }
        }
    }

    private final Map<String, ModuleFactory> modules = new HashMap<>();
    private final Map<String, RulePresentation> rules = new HashMap<>();

    public void registerModule(String id, ModuleFactory factory) {
        java.util.Objects.requireNonNull(factory, "factory");
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || modules.putIfAbsent(id, factory) != null) {
            throw new IllegalArgumentException("Invalid or duplicate module ID: " + id);
        }
    }

    public void registerRule(String id, RulePresentation presentation) {
        java.util.Objects.requireNonNull(id, "id");
        java.util.Objects.requireNonNull(presentation, "presentation");
        if (rules.putIfAbsent(id, presentation) != null) {
            throw new IllegalArgumentException("Duplicate rule presentation: " + id);
        }
    }

    public ModuleFactory module(String id) {
        return modules.get(id);
    }

    public RulePresentation rule(String id) {
        return rules.get(id);
    }
}
