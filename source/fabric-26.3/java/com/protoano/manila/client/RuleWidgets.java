package com.protoano.manila.client;

import com.protoano.manila.api.ManilaRegistry;
import com.protoano.manila.config.Layout;
import com.protoano.manila.config.RuleAliases;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.gamerules.GameRule;
import com.mojang.brigadier.arguments.IntegerArgumentType;

public final class RuleWidgets {
    private RuleWidgets() {
    }

    public static AbstractWidget create(CreateWorldScreen screen, Layout.Module module) {
        List<String> requested = module.rules().isEmpty() ? RuleAliases.group(module.id()) : module.rules();
        GameRules rules = screen.getUiState().getGameRules();
        List<GameRule<?>> keys = new ArrayList<>();
        for (String name : requested) {
            List<GameRule<?>> matches = rules.availableRules().filter(rule -> RuleAliases.matches(name, rule.id())).toList();
            if (matches.size() != 1) {
                return unavailable(module.id(), "One or more gamerules are unavailable or ambiguous in this version");
            }
            keys.add(matches.getFirst());
        }
        boolean booleans = keys.stream().allMatch(key -> key.valueClass() == Boolean.class);
        boolean integers = keys.stream().allMatch(key -> key.valueClass() == Integer.class);
        Component label = label(module, keys.get(0));
        boolean inverted = module.inverted() ^ RuleAliases.inverted(requested.get(0), keys.get(0).id());
        if (booleans && (module.type().equals("auto") || module.type().equals("boolean"))) {
            return toggle(label, () -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRule<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.id());
                    boolean enabled = (Boolean) screen.getUiState().getGameRules().get(key);
                    if (!(enabled ^ reverse)) {
                        return false;
                    }
                }
                return true;
            }, value -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRule<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.id());
                    set(screen.getUiState().getGameRules(), key, Boolean.toString(value ^ reverse));
                }
            });
        }
        if (!integers || keys.size() != 1) {
            return unavailable(label.getString(), "This control requires compatible boolean rules or one integer rule");
        }
        GameRule<?> key = keys.get(0);
        java.util.function.IntSupplier read = () -> (Integer) screen.getUiState().getGameRules().get(key);
        java.util.function.IntConsumer update = value -> set(screen.getUiState().getGameRules(), key, Integer.toString(value));
        if (module.type().equals("boolean")) {
            if (module.onValue() == null) {
                return unavailable(label.getString(), "Numeric toggles require onValue and offValue");
            }
            if (key.deserialize(Integer.toString(module.onValue())).result().isEmpty()
                || key.deserialize(Integer.toString(module.offValue())).result().isEmpty()) {
                return unavailable(label.getString(), "Numeric toggle values violate the gamerule limits");
            }
            return toggle(label, () -> (read.getAsInt() == module.onValue()) ^ inverted,
                enabled -> update.accept((enabled ^ inverted) ? module.onValue() : module.offValue()));
        }
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.id());
        Integer minimum = module.minimum();
        Integer maximum = module.maximum();
        if (minimum == null && presentation != null) {
            minimum = presentation.minimum();
            maximum = presentation.maximum();
        }
        if (key.argument() instanceof IntegerArgumentType argument) {
            minimum = minimum == null ? argument.getMinimum() : Math.max(minimum, argument.getMinimum());
            maximum = maximum == null ? argument.getMaximum() : Math.min(maximum, argument.getMaximum());
        }
        if (minimum != null && minimum >= maximum) {
            return unavailable(label.getString(), "The configured range does not intersect the rule limits");
        }
        if (module.type().equals("slider")) {
            if (minimum == null || maximum == null) {
                return unavailable(label.getString(), "A slider requires known bounds");
            }
            final int min = minimum;
            final int max = maximum;
            return new AbstractSliderButton(0, 0, 200, 20, label, Math.max(0, Math.min(1, (read.getAsInt() - (double) min) / ((double) max - min)))) {
                {
                    updateMessage();
                }

                @Override
                protected void updateMessage() {
                    setMessage(label.copy().append(": " + read.getAsInt()));
                }

                @Override
                public void extractWidgetRenderState(net.minecraft.client.gui.GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
                    value = Math.max(0, Math.min(1, (read.getAsInt() - (double) min) / ((double) max - min)));
                    updateMessage();
                    super.extractWidgetRenderState(context, mouseX, mouseY, delta);
                }

                @Override
                protected void applyValue() {
                    update.accept((int) Math.round(min + value * ((double) max - min)));
                }
            };
        }
        final Integer min = minimum;
        final Integer max = maximum;
        EditBox input = new EditBox(Minecraft.getInstance().font, 0, 0, 200, 20, label) {
            @Override
            public void extractWidgetRenderState(net.minecraft.client.gui.GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
                String current = Integer.toString(read.getAsInt());
                if (!isFocused() && !getValue().equals(current)) {
                    setValue(current);
                }
                super.extractWidgetRenderState(context, mouseX, mouseY, delta);
            }
        };
        input.setValue(Integer.toString(read.getAsInt()));
        input.setMaxLength(11);
        input.setTooltip(Tooltip.create(label));
        input.setResponder(value -> {
            try {
                int parsed = Integer.parseInt(value);
                if (min != null && (parsed < min || parsed > max)) {
                    throw new IllegalArgumentException("Outside bounds");
                }
                update.accept(parsed);
                input.setTextColor(0xFFFFFFFF);
            } catch (RuntimeException failure) {
                input.setTextColor(0xFFFF5555);
            }
        });
        return input;
    }

    private static <T> void set(GameRules rules, GameRule<T> key, String serialized) {
        T value = key.deserialize(serialized).getOrThrow();
        rules.set(key, value, null);
    }

    private static AbstractWidget toggle(Component label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
        Button button = new LiveToggle(label, read, update);
        button.setTooltip(Tooltip.create(label));
        return button;
    }

    private static final class LiveToggle extends Button.Plain {
        private final Component label;
        private final java.util.function.BooleanSupplier read;

        private LiveToggle(Component label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
            super(0, 0, 200, 20, toggleText(label, read.getAsBoolean()), pressed -> {
                update.accept(!read.getAsBoolean());
                pressed.setMessage(toggleText(label, read.getAsBoolean()));
            }, DEFAULT_NARRATION);
            this.label = label;
            this.read = read;
        }

        @Override
        protected void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            setMessage(toggleText(label, read.getAsBoolean()));
            super.extractContents(context, mouseX, mouseY, delta);
        }
    }

    private static Component toggleText(Component label, boolean value) {
        return label.copy().append(": ").append(Component.translatable(value ? "options.on" : "options.off"));
    }

    public static Component label(Layout.Module module, GameRule<?> key) {
        if (module.label() != null) {
            return Component.literal(module.label());
        }
        if (module.translation() != null) {
            return Component.translatable(module.translation());
        }
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.id());
        if (presentation != null && presentation.translation() != null) {
            return Component.translatable(presentation.translation());
        }
        String normalized = RuleAliases.normalize(module.id());
        if (normalized.equals("elytra_movement_check")) {
            return Component.translatable("manila.rule.elytra_movement_check");
        }
        if (normalized.equals("explosion_drop_decay")) {
            return Component.translatable("manila.rule.explosion_drop_decay");
        }
        if (normalized.equals("require_recipes")) {
            return Component.translatable("manila.rule.require_recipes");
        }
        return Component.translatable(key.getDescriptionId());
    }

    public static AbstractWidget unavailable(String label, String reason) {
        Button button = Button.builder(Component.literal(label), pressed -> {
        }).build();
        button.active = false;
        button.setTooltip(Tooltip.create(Component.literal(reason)));
        return button;
    }
}
