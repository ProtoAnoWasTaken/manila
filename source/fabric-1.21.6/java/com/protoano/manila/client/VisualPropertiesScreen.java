package com.protoano.manila.client;

import com.protoano.manila.editor.EditorModel;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class VisualPropertiesScreen extends Screen {
    private final Screen parent;
    private final EditorModel model;
    private final String[] labels;
    private final String[] values;
    private int page;
    private int pageSize;
    private String error = "";

    public VisualPropertiesScreen(Screen parent, EditorModel model) {
        super(Text.literal(model.row() < 0 ? "Tab properties" : "Module properties"));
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
            TextFieldWidget field = new TextFieldWidget(textRenderer, x, 44 + (i % pageSize) * 34, fieldWidth, 18, Text.literal(labels[i]));
            field.setMaxLength(4096);
            field.setText(values[i]);
            field.setChangedListener(value -> values[index] = value);
            addDrawableChild(field);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), button -> {
            page = Math.max(0, page - 1);
            clearAndInit();
        }).dimensions(x, height - 62, 24, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), button -> {
            page = Math.min((values.length - 1) / pageSize, page + 1);
            clearAndInit();
        }).dimensions(x + fieldWidth - 24, height - 62, 24, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Apply"), button -> {
            try {
                model.properties(values);
                client.setScreen(parent);
            } catch (RuntimeException failure) {
                error = failure.getMessage();
            }
        }).dimensions(width / 2 - 105, height - 27, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> close())
            .dimensions(width / 2 + 5, height - 27, 100, 20).build());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        TabBackground.draw(context, new com.protoano.manila.config.Layout.Tab("", "minecraft:dirt", null, java.util.List.of()), 0, 0, width, height, 0xB0000000);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        int x = (width - Math.min(340, width - 30)) / 2;
        for (int i = page * pageSize; i < Math.min(values.length, (page + 1) * pageSize); i++) {
            context.drawTextWithShadow(textRenderer, labels[i], x, 33 + (i % pageSize) * 34, 0xFFFFFFFF);
        }
        context.drawCenteredTextWithShadow(textRenderer, "Page " + (page + 1) + " / " + ((values.length - 1) / pageSize + 1), width / 2, height - 56, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(error == null ? "Invalid value" : error, width - 24), width / 2, height - 39, 0xFFFF9999);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
