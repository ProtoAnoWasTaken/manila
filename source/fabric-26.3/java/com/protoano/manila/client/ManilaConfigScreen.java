package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import com.protoano.manila.editor.EditorModel;
import com.protoano.manila.editor.EditorCanvas;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class ManilaConfigScreen extends Screen {
    private final Screen parent;
    private final EditorModel model;
    private final EditorCanvas canvas;
    private EditBox search;
    private Button undo;
    private Button redo;
    private String query = "";

    public ManilaConfigScreen(Screen parent) {
        super(Component.literal("Manila Layout"));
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
            Button control = Button.builder(Component.literal(names[i]), button -> action(command))
                .bounds(10 + i * (buttonWidth + 3), 27, buttonWidth, 18).build();
            control.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(switch (command) {
                case "properties" -> "Edit the selected tab or module properties (Enter)";
                case "copy" -> "Duplicate selection (Ctrl+D)";
                case "undo" -> "Undo (Ctrl+Z)";
                case "redo" -> "Redo (Ctrl+Y / Ctrl+Shift+Z)";
                case "json" -> "Advanced JSON source editor";
                case "files" -> "Presets, import and export";
                case "motion" -> "Toggle smooth motion / reduced motion";
                default -> namesFor(command);
            })));
            addRenderableWidget(control);
            if (command.equals("undo")) {
                undo = control;
            } else if (command.equals("redo")) {
                redo = control;
            }
        }
        int paletteWidth = Math.max(88, Math.min(126, width / 4));
        search = new EditBox(font, 14, 73, paletteWidth - 10, 16, Component.literal("Search modules"));
        search.setMaxLength(256);
        search.setHint(Component.literal("Search modules..."));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            canvas.filter(value);
        });
        addRenderableWidget(search);
        addRenderableWidget(Button.builder(Component.literal("Save & back"), button -> save())
            .bounds(width / 2 - 105, height - 27, 110, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
            .bounds(width / 2 + 15, height - 27, 90, 20).build());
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
                case "properties" -> minecraft.gui.setScreen(new VisualPropertiesScreen(this, model));
                case "files" -> minecraft.gui.setScreen(new LayoutFilesScreen(this, model));
                case "json" -> minecraft.gui.setScreen(new LayoutEditorScreen(this, model.layout(), model::replace));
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
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void onClose() {
        canvas.cancelDrag();
        if (!model.dirty()) {
            leave();
            return;
        }
        minecraft.gui.setScreen(new ConfirmScreen(discard -> {
            if (discard) {
                leave();
            } else {
                minecraft.gui.setScreen(this);
            }
        }, Component.literal("Discard layout changes?"), Component.literal("Your saved layout will stay unchanged.")));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        canvas.render(new EditorCanvas.Paint() {
            @Override
            public void fill(int left, int top, int right, int bottom, int color) {
                context.fill(left, top, right, bottom, color);
            }

            @Override
            public void text(String text, int x, int y, int color, int maximumWidth) {
                context.text(font, font.plainSubstrByWidth(text, Math.max(0, maximumWidth)), x, y, color);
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
                Button control = Button.builder(Component.literal(label), ignored -> {
                }).bounds(x, y, width, height).build();
                control.extractRenderState(context, mouseX, mouseY, delta);
            }

            @Override
            public void centered(String label, int x, int y, int color) {
                context.centeredText(font, label, x, y, color);
            }

            @Override
            public void background(Layout.Tab tab, int x, int y, int width, int height) {
                TabBackground.draw(context, tab, x, y, width, height, 0x00000000);
            }
        }, width, height, mouseX, mouseY);
        undo.active = model.canUndo();
        redo.active = model.canRedo();
        super.extractRenderState(context, mouseX, mouseY, delta);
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
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (canvas.click(event.x(), event.y(), event.button() == 1 ? 0 : -1, doubleClick)) {
            setFocused(null);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        return canvas.drag(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        return canvas.release(event.x(), event.y()) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return canvas.scroll(x, y, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.shortcutKey();
        if (key >= 97 && key <= 122) {
            key -= 32;
        }
        if (event.isConfirmation()) {
            key = 257;
        } else if (event.isUp()) {
            key = 265;
        } else if (event.isDown()) {
            key = 264;
        } else if (key == 127) {
            key = 261;
        }
        int modifiers = (event.hasControlDownWithQuirk() ? 2 : 0) | (event.hasShiftDown() ? 1 : 0) | (event.hasAltDown() ? 4 : 0);
        return shortcut(key, modifiers) || super.keyPressed(event);
    }
}
