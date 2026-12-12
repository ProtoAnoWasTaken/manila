package com.protoano.manila.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;

public final class VanillaModules {
    private VanillaModules() {
    }

    public static Map<String, AbstractWidget> collect(CreateWorldScreen screen, List<Tab> tabs) {
        Map<String, AbstractWidget> result = new HashMap<>();
        String[][] ids = {
            {"world_name", "game_mode", "difficulty", "cheats_toggle"},
            {"world_type", "customize_world", "seed_prompt", "structures_gen", "bonus_chest"},
            {"game_rules_tab", "experiments_tab", "datapacks_tab"}
        };
        if (tabs.size() != ids.length) {
            throw new IllegalStateException("Unexpected vanilla world-creation tabs");
        }
        for (int index = 0; index < ids.length; index++) {
            List<AbstractWidget> widgets = new ArrayList<>();
            tabs.get(index).visitChildren(widget -> {
                if (!(widget instanceof StringWidget)) {
                    widgets.add(widget);
                }
            });
            if (widgets.size() != ids[index].length) {
                throw new IllegalStateException("Unexpected vanilla controls in tab " + index);
            }
            for (int position = 0; position < widgets.size(); position++) {
                result.put(ids[index][position], widgets.get(position));
            }
        }
        WorldCreationUiState creator = screen.getUiState();
        result.put("cheats_toggle", toggle("selectWorld.allowCommands", creator::isAllowCommands, creator::setAllowCommands,
            () -> !creator.isHardcore() && !creator.isDebug(), creator));
        result.put("structures_gen", toggle("selectWorld.mapFeatures", creator::isGenerateStructures, creator::setGenerateStructures,
            () -> !creator.isDebug(), creator));
        result.put("bonus_chest", toggle("selectWorld.bonusItems", creator::isBonusChest, creator::setBonusChest,
            () -> !creator.isHardcore() && !creator.isDebug(), creator));
        return result;
    }

    private static AbstractWidget toggle(String key, BooleanSupplier read, Consumer<Boolean> write, BooleanSupplier enabled, WorldCreationUiState creator) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(read.getAsBoolean())
            .create(0, 0, 200, 20, Component.translatable(key), (widget, value) -> write.accept(value));
        creator.addListener(updated -> {
            button.setValue(read.getAsBoolean());
            button.active = enabled.getAsBoolean();
        });
        button.active = enabled.getAsBoolean();
        return button;
    }
}
