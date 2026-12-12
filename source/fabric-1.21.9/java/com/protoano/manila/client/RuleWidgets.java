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
import net.minecraft.world.GameRules;

public final class RuleWidgets {
    private RuleWidgets() {
    }

    public static ClickableWidget create(CreateWorldScreen screen, Layout.Module module) {
        List<String> requested = module.rules().isEmpty() ? RuleAliases.group(module.id()) : module.rules();
        List<GameRules.Key<?>> keys = new ArrayList<>();
        for (String name : requested) {
            List<GameRules.Key<?>> matches = new ArrayList<>();
            screen.getWorldCreator().getGameRules().accept(new GameRules.Visitor() {
                @Override
                public <T extends GameRules.Rule<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) {
                    if (RuleAliases.matches(name, key.getName())) {
                        matches.add(key);
                    }
                }
            });
            if (matches.size() != 1) {
                return unavailable(module.id(), "Gamerule is unavailable or ambiguous in this version");
            }
            keys.add(matches.get(0));
        }
        if (keys.size() != requested.size()) {
            return unavailable(module.id(), "One or more gamerules are unavailable in this version");
        }
        GameRules rules = screen.getWorldCreator().getGameRules();
        boolean booleans = keys.stream().allMatch(key -> rules.get(key) instanceof GameRules.BooleanRule);
        boolean integers = keys.stream().allMatch(key -> rules.get(key) instanceof GameRules.IntRule);
        Text label = label(module, keys.get(0));
        boolean inverted = module.inverted() ^ RuleAliases.inverted(requested.get(0), keys.get(0).getName());
        if (booleans && (module.type().equals("auto") || module.type().equals("boolean"))) {
            return toggle(label, () -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRules.Key<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.getName());
                    boolean enabled = ((GameRules.BooleanRule) screen.getWorldCreator().getGameRules().get(key)).get();
                    if (!(enabled ^ reverse)) {
                        return false;
                    }
                }
                return true;
            }, value -> {
                for (int index = 0; index < keys.size(); index++) {
                    GameRules.Key<?> key = keys.get(index);
                    boolean reverse = module.inverted() ^ RuleAliases.inverted(requested.get(index), key.getName());
                    ((GameRules.BooleanRule) screen.getWorldCreator().getGameRules().get(key)).set(value ^ reverse, null);
                }
            });
        }
        if (!integers || keys.size() != 1) {
            return unavailable(label.getString(), "This control requires compatible boolean rules or one integer rule");
        }
        GameRules.Key<?> key = keys.get(0);
        java.util.function.IntSupplier read = () -> ((GameRules.IntRule) screen.getWorldCreator().getGameRules().get(key)).get();
        java.util.function.IntConsumer update = value -> ((GameRules.IntRule) screen.getWorldCreator().getGameRules().get(key)).set(value, null);
        if (module.type().equals("boolean")) {
            if (module.onValue() == null) {
                return unavailable(label.getString(), "Numeric toggles require onValue and offValue");
            }
            return toggle(label, () -> (read.getAsInt() == module.onValue()) ^ inverted,
                enabled -> update.accept((enabled ^ inverted) ? module.onValue() : module.offValue()));
        }
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.getName());
        Integer minimum = module.minimum();
        Integer maximum = module.maximum();
        if (minimum == null && presentation != null) {
            minimum = presentation.minimum();
            maximum = presentation.maximum();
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
            } catch (IllegalArgumentException failure) {
                input.setEditableColor(0xFFFF5555);
            }
        });
        return input;
    }

    private static ClickableWidget toggle(Text label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
        ButtonWidget button = new LiveToggle(label, read, update);
        button.setTooltip(Tooltip.of(label));
        return button;
    }

    private static final class LiveToggle extends ButtonWidget {
        private final Text label;
        private final java.util.function.BooleanSupplier read;

        private LiveToggle(Text label, java.util.function.BooleanSupplier read, java.util.function.Consumer<Boolean> update) {
            super(0, 0, 200, 20, toggleText(label, read.getAsBoolean()), pressed -> {
                update.accept(!read.getAsBoolean());
                pressed.setMessage(toggleText(label, read.getAsBoolean()));
            }, DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.read = read;
        }

        @Override
        public void renderWidget(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
            setMessage(toggleText(label, read.getAsBoolean()));
            super.renderWidget(context, mouseX, mouseY, delta);
        }
    }

    private static Text toggleText(Text label, boolean value) {
        return label.copy().append(": ").append(Text.translatable(value ? "options.on" : "options.off"));
    }

    public static Text label(Layout.Module module, GameRules.Key<?> key) {
        if (module.label() != null) {
            return Text.literal(module.label());
        }
        if (module.translation() != null) {
            return Text.translatable(module.translation());
        }
        ManilaRegistry.RulePresentation presentation = ManilaClient.REGISTRY.rule(key.getName());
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
