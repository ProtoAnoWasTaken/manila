package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import com.protoano.manila.editor.EditorModel;
import com.protoano.manila.editor.EditorCanvas;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class ManilaConfigScreen extends Screen {
    private final Screen parent;
    private final EditorModel model;
    private final EditorCanvas canvas;
    private TextFieldWidget search;
    private ButtonWidget undo;
    private ButtonWidget redo;
    private String query = "";

    public ManilaConfigScreen(Screen parent) {
        super(Text.literal("Manila Layout"));
        this.parent = parent;
        model = new EditorModel(ManilaClient.STORE.current());
        canvas = new EditorCanvas(model, this::action);
    }

    public EditorModel model() {
        return model;
    }

    public EditorCanvas canvas() {
        return canvas;
    }

    @Override
    protected void init() {
        String[] names = {"Undo", "Redo", "+ Tab", "Edit", "Copy", "Delete", "Files", "JSON", "Motion"};
        String[] commands = {"undo", "redo", "tab", "properties", "copy", "delete", "files", "json", "motion"};
        int buttonWidth = (width - 20 - 24) / 9;
        for (int i = 0; i < names.length; i++) {
            String command = commands[i];
            ButtonWidget control = ButtonWidget.builder(Text.literal(names[i]), button -> action(command))
                .dimensions(10 + i * (buttonWidth + 3), 27, buttonWidth, 18).build();
            control.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(switch (command) {
                case "properties" -> "Edit the selected tab or module properties (Enter)";
                case "copy" -> "Duplicate selection (Ctrl+D)";
                case "undo" -> "Undo (Ctrl+Z)";
                case "redo" -> "Redo (Ctrl+Y / Ctrl+Shift+Z)";
                case "json" -> "Advanced JSON source editor";
                case "files" -> "Presets, import and export";
                case "motion" -> "Toggle smooth motion / reduced motion";
                default -> namesFor(command);
            })));
            addDrawableChild(control);
            if (command.equals("undo")) {
                undo = control;
            } else if (command.equals("redo")) {
                redo = control;
            }
        }
        int paletteWidth = Math.max(88, Math.min(126, width / 4));
        search = new TextFieldWidget(textRenderer, 14, 73, paletteWidth - 10, 16, Text.literal("Search modules"));
        search.setMaxLength(256);
        search.setPlaceholder(Text.literal("Search modules..."));
        search.setText(query);
        search.setChangedListener(value -> {
            query = value;
            canvas.filter(value);
        });
        addDrawableChild(search);
        addDrawableChild(ButtonWidget.builder(Text.literal("Save & back"), button -> save())
            .dimensions(width / 2 - 105, height - 27, 110, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> close())
            .dimensions(width / 2 + 15, height - 27, 90, 20).build());
    }

    private static String namesFor(String command) {
        return switch (command) {
            case "tab" -> "Add a tab. Drag tabs to reorder them.";
            case "delete" -> "Remove selection (Delete); undo restores it.";
            default -> command;
        };
    }

    private void action(String command) {
        try {
            switch (command) {
                case "undo" -> model.undo();
                case "redo" -> model.redo();
                case "tab" -> model.addTab();
                case "copy" -> model.duplicate();
                case "delete" -> model.delete();
                case "properties" -> client.setScreen(new VisualPropertiesScreen(this, model));
                case "files" -> client.setScreen(new LayoutFilesScreen(this, model));
                case "json" -> client.setScreen(new LayoutEditorScreen(this, model.layout(), model::replace));
                case "motion" -> {
                    canvas.motion(!canvas.motion());
                    canvas.status(canvas.motion() ? "Smooth motion enabled." : "Reduced motion enabled.");
                }
                default -> {
                }
            }
            canvas.revealTab();
        } catch (RuntimeException failure) {
            canvas.status(failure.getMessage());
        }
    }

    private void save() {
        try {
            ManilaClient.STORE.save(model.layout());
            model.markSaved();
            leave();
        } catch (Exception failure) {
            canvas.status(failure.getMessage());
        }
    }

    private void leave() {
        if (parent instanceof LayoutHost host) {
            host.manila$reloadLayout();
        }
        client.setScreen(parent);
    }

    @Override
    public void close() {
        canvas.cancelDrag();
        if (!model.dirty()) {
            leave();
            return;
        }
        client.setScreen(new ConfirmScreen(discard -> {
            if (discard) {
                leave();
            } else {
                client.setScreen(this);
            }
        }, Text.literal("Discard layout changes?"), Text.literal("Your saved layout will stay unchanged.")));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        canvas.render(new EditorCanvas.Paint() {
            @Override
            public void fill(int left, int top, int right, int bottom, int color) {
                context.fill(left, top, right, bottom, color);
            }

            @Override
            public void text(String text, int x, int y, int color, int maximumWidth) {
                context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(text, Math.max(0, maximumWidth)), x, y, color);
            }

            @Override
            public void clip(int left, int top, int right, int bottom) {
                context.enableScissor(left, top, right, bottom);
            }

            @Override
            public void unclip() {
                context.disableScissor();
            }

            @Override
            public void button(String label, int x, int y, int width, int height, boolean selected) {
                if (selected) {
                    context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFFFFFFFF);
                }
                ButtonWidget control = ButtonWidget.builder(Text.literal(label), ignored -> {
                }).dimensions(x, y, width, height).build();
                control.render(context, mouseX, mouseY, delta);
            }

            @Override
            public void centered(String label, int x, int y, int color) {
                context.drawCenteredTextWithShadow(textRenderer, label, x, y, color);
            }

            @Override
            public void background(Layout.Tab tab, int x, int y, int width, int height) {
                TabBackground.draw(context, tab, x, y, width, height, 0x00000000);
            }
        }, width, height, mouseX, mouseY);
        undo.active = model.canUndo();
        redo.active = model.canRedo();
        super.render(context, mouseX, mouseY, delta);
    }

    private boolean shortcut(int key, int modifiers) {
        if (search.isFocused()) {
            return false;
        }
        boolean control = (modifiers & 2) != 0;
        if (control && key == 90) {
            action((modifiers & 1) != 0 ? "redo" : "undo");
        } else if (control && key == 89) {
            action("redo");
        } else if (control && key == 68) {
            action("copy");
        } else if (key == 261) {
            action("delete");
        } else if (key == 257 && getFocused() == null) {
            action("properties");
        } else if ((modifiers & 4) != 0 && (key == 265 || key == 264)) {
            try {
                model.nudge(key == 265 ? -1 : 1);
                canvas.revealTab();
            } catch (RuntimeException failure) {
                canvas.status(failure.getMessage());
            }
        } else {
            return false;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click event, boolean doubleClick) {
        if (canvas.click(event.x(), event.y(), event.button(), doubleClick)) {
            setFocused(null);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.gui.Click event, double dx, double dy) {
        return canvas.drag(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.gui.Click event) {
        return canvas.release(event.x(), event.y()) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return canvas.scroll(x, y, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput event) {
        return shortcut(event.key(), event.modifiers()) || super.keyPressed(event);
    }
}
