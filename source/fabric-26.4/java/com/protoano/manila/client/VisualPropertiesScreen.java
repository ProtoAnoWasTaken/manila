package com.protoano.manila.client;

import com.protoano.manila.editor.EditorModel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class VisualPropertiesScreen extends Screen {
    private final Screen parent;
    private final EditorModel model;
    private final String[] labels;
    private final String[] values;
    private int page;
    private int pageSize;
    private String error = "";

    public VisualPropertiesScreen(Screen parent, EditorModel model) {
        super(Component.literal(model.row() < 0 ? "Tab properties" : "Module properties"));
        this.parent = parent;
        this.model = model;
        labels = model.propertyNames();
        values = model.properties();
    }

    @Override
    protected void init() {
        pageSize = Math.max(1, Math.min(4, (height - 100) / 34));
        page = Math.min(page, (values.length - 1) / pageSize);
        int fieldWidth = Math.min(340, width - 30);
        int x = (width - fieldWidth) / 2;
        for (int i = page * pageSize; i < Math.min(values.length, (page + 1) * pageSize); i++) {
            int index = i;
            EditBox field = new EditBox(font, x, 44 + (i % pageSize) * 34, fieldWidth, 18, Component.literal(labels[i]));
            field.setMaxLength(4096);
            field.setValue(values[i]);
            field.setResponder(value -> values[index] = value);
            addRenderableWidget(field);
        }
        addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(x, height - 62, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            page = Math.min((values.length - 1) / pageSize, page + 1);
            rebuildWidgets();
        }).bounds(x + fieldWidth - 24, height - 62, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Apply"), button -> {
            try {
                model.properties(values);
                minecraft.gui.setScreen(parent);
            } catch (RuntimeException failure) {
                error = failure.getMessage();
            }
        }).bounds(width / 2 - 105, height - 27, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
            .bounds(width / 2 + 5, height - 27, 100, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        TabBackground.draw(context, new com.protoano.manila.config.Layout.Tab("", "minecraft:dirt", null, java.util.List.of()), 0, 0, width, height, 0xB0000000);
        super.extractRenderState(context);
        context.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        int x = (width - Math.min(340, width - 30)) / 2;
        for (int i = page * pageSize; i < Math.min(values.length, (page + 1) * pageSize); i++) {
            context.text(font, labels[i], x, 33 + (i % pageSize) * 34, 0xFFFFFFFF);
        }
        context.centeredText(font, "Page " + (page + 1) + " / " + ((values.length - 1) / pageSize + 1), width / 2, height - 56, 0xFFAAAAAA);
        context.centeredText(font, font.plainSubstrByWidth(error == null ? "Invalid value" : error, width - 24), width / 2, height - 39, 0xFFFF9999);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
