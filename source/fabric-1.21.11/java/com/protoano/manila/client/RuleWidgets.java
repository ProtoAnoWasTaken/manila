package com.protoano.manila.client;

import com.protoano.manila.api.ManilaRegistry;
import com.protoano.manila.config.Layout;
import com.protoano.manila.config.RuleAliases;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.world.rule.GameRules;
import net.minecraft.world.rule.GameRule;
import com.mojang.brigadier.arguments.IntegerArgumentType;

public final class RuleWidgets {
    private RuleWidgets() {
    }

    public static ClickableWidget create(CreateWorldScreen screen, Layout.Module module) {
        List<String> requested = module.rules().isEmpty() ? RuleAliases.group(module.id()) : module.rules();
        GameRules rules = screen.getWorldCreator().getGameRules();
        List<GameRule<?>> keys = new ArrayList<>();
        for (String name : requested) {
            List<GameRule<?>> matches = rules.streamRules().filter(rule -> RuleAliases.matches(name, rule.getId().toString())).toList();
            if (matches.size() != 1) {
                return unavailable(module.id(), "One or more gamerules are unavailable or ambiguous in this version");
            }
            keys.add(matches.get(0));
        }
        boolean booleans = keys.stream().allMatch(key -> key.getValueClass() == Boolean.class);
        boolean integers = keys.stream().allMatch(key -> key.getValueClass() == Integer.class);
        Text label = label(module, keys.get(0));
        boolean inverted = module.inverted() ^ RuleAliases.inverted(requested.get(0), keys.get(0).getId().toString());
        if (booleans && (module.type().equals("auto") || module.type().equals("boolean"))) {
            return toggle(label, () -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRule<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.getId().toString());
                    boolean enabled = (Boolean) screen.getWorldCreator().getGameRules().getValue(key);
                    if (!(enabled ^ reverse)) {
                        return false;
                    }
                }
                return true;
            }, value -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRule<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.getId().toString());
                    set(screen.getWorldCreator().getGameRules(), key, Boolean.toString(value ^ reverse));
                }
            });
        }
        if (!integers || keys.size() != 1) {
            return unavailable(label.getString(), "This control requires compatible boolean rules or one integer rule");
        }
        GameRule<?> key = keys.get(0);
        java.util.function.IntSupplier read = () -> (Integer) screen.getWorldCreator().getGameRules().getValue(key);
        java.util.function.IntConsumer update = value -> set(screen.getWorldCreator().getGameRules(), key, Integer.toString(value));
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
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.getId().toString());
        Integer minimum = module.minimum();
        Integer maximum = module.maximum();
        if (minimum == null && presentation != null) {
            minimum = presentation.minimum();
            maximum = presentation.maximum();
        }
        if (key.getArgumentType() instanceof IntegerArgumentType argument) {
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
            return new SliderWidget(0, 0, 200, 20, label, Math.max(0, Math.min(1, (read.getAsInt() - (double) min) / ((double) max - min)))) {
                {
                    updateMessage();
                }

                @Override
                protected void updateMessage() {
                    setMessage(label.copy().append(": " + read.getAsInt()));
                }

                @Override
                public void renderWidget(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
                    value = Math.max(0, Math.min(1, (read.getAsInt() - (double) min) / ((double) max - min)));
                    updateMessage();
                    super.renderWidget(context, mouseX, mouseY, delta);
                }

                @Override
                protected void applyValue() {
                    update.accept((int) Math.round(min + value * ((double) max - min)));
                }
            };
        }
        final Integer min = minimum;
        final Integer max = maximum;
        TextFieldWidget input = new TextFieldWidget(MinecraftClient.getInstance().textRenderer, 0, 0, 200, 20, label) {
            @Override
            public void renderWidget(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
                String current = Integer.toString(read.getAsInt());
                if (!isFocused() && !getText().equals(current)) {
                    setText(current);
                }
                super.renderWidget(context, mouseX, mouseY, delta);
            }
        };
        input.setText(Integer.toString(read.getAsInt()));
        input.setMaxLength(11);
        input.setTooltip(Tooltip.of(label));
        input.setChangedListener(value -> {
            try {
                int parsed = Integer.parseInt(value);
                if (min != null && (parsed < min || parsed > max)) {
                    throw new IllegalArgumentException("Outside bounds");
                }
                update.accept(parsed);
                input.setEditableColor(0xFFFFFFFF);
            } catch (RuntimeException failure) {
                input.setEditableColor(0xFFFF5555);
            }
        });
        return input;
    }

    private static <T> void set(GameRules rules, GameRule<T> key, String serialized) {
        T value = key.deserialize(serialized).getOrThrow();
        rules.setValue(key, value, null);
    }

    private static ClickableWidget toggle(Text label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
        ButtonWidget button = new LiveToggle(label, read, update);
        button.setTooltip(Tooltip.of(label));
        return button;
    }

    private static final class LiveToggle extends ButtonWidget.Text {
        private final net.minecraft.text.Text label;
        private final java.util.function.BooleanSupplier read;

        private LiveToggle(net.minecraft.text.Text label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
            super(0, 0, 200, 20, toggleText(label, read.getAsBoolean()), pressed -> {
                update.accept(!read.getAsBoolean());
                pressed.setMessage(toggleText(label, read.getAsBoolean()));
            }, DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.read = read;
        }

        @Override
        protected void drawIcon(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
            setMessage(toggleText(label, read.getAsBoolean()));
            super.drawIcon(context, mouseX, mouseY, delta);
        }
    }

    private static Text toggleText(Text label, boolean value) {
        return label.copy().append(": ").append(Text.translatable(value ? "options.on" : "options.off"));
    }

    public static Text label(Layout.Module module, GameRule<?> key) {
        if (module.label() != null) {
            return Text.literal(module.label());
        }
        if (module.translation() != null) {
            return Text.translatable(module.translation());
        }
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.getId().toString());
        if (presentation != null && presentation.translation() != null) {
            return Text.translatable(presentation.translation());
        }
        String normalized = RuleAliases.normalize(module.id());
        if (normalized.equals("elytra_movement_check")) {
            return Text.translatable("manila.rule.elytra_movement_check");
        }
        if (normalized.equals("explosion_drop_decay")) {
            return Text.translatable("manila.rule.explosion_drop_decay");
        }
        if (normalized.equals("require_recipes")) {
            return Text.translatable("manila.rule.require_recipes");
        }
        return Text.translatable(key.getTranslationKey());
    }

    public static ClickableWidget unavailable(String label, String reason) {
        ButtonWidget button = ButtonWidget.builder(Text.literal(label), pressed -> {
        }).build();
        button.active = false;
        button.setTooltip(Tooltip.of(Text.literal(reason)));
        return button;
    }
}
