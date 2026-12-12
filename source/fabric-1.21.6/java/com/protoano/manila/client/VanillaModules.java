package com.protoano.manila.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.gui.tab.Tab;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;

public final class VanillaModules {
    private VanillaModules() {
    }

    public static Map<String, ClickableWidget> collect(CreateWorldScreen screen, List<Tab> tabs) {
        Map<String, ClickableWidget> result = new HashMap<>();
        String[][] ids = {
            {"world_name", "game_mode", "difficulty", "cheats_toggle"},
            {"world_type", "customize_world", "seed_prompt", "structures_gen", "bonus_chest"},
            {"game_rules_tab", "experiments_tab", "datapacks_tab"}
        };
        if (tabs.size() != ids.length) {
            throw new IllegalStateException("Unexpected vanilla world-creation tabs");
        }
        for (int index = 0; index < ids.length; index++) {
            List<ClickableWidget> widgets = new ArrayList<>();
            tabs.get(index).forEachChild(widget -> {
                if (!(widget instanceof TextWidget)) {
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
        WorldCreator creator = screen.getWorldCreator();
        result.put("cheats_toggle", toggle("selectWorld.allowCommands", creator::areCheatsEnabled, creator::setCheatsEnabled,
            () -> !creator.isHardcore() && !creator.isDebug(), creator));
        result.put("structures_gen", toggle("selectWorld.mapFeatures", creator::shouldGenerateStructures, creator::setGenerateStructures,
            () -> !creator.isDebug(), creator));
        result.put("bonus_chest", toggle("selectWorld.bonusItems", creator::isBonusChestEnabled, creator::setBonusChestEnabled,
            () -> !creator.isHardcore() && !creator.isDebug(), creator));
        return result;
    }

    private static ClickableWidget toggle(String key, BooleanSupplier read, Consumer<Boolean> write, BooleanSupplier enabled, WorldCreator creator) {
        CyclingButtonWidget<Boolean> button = CyclingButtonWidget.onOffBuilder(read.getAsBoolean())
            .build(0, 0, 200, 20, Text.translatable(key), (widget, value) -> write.accept(value));
        creator.addListener(updated -> {
            button.setValue(read.getAsBoolean());
            button.active = enabled.getAsBoolean();
        });
        button.active = enabled.getAsBoolean();
        return button;
    }
}
