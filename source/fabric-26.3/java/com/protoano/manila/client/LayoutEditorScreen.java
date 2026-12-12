package com.protoano.manila.client;

import com.protoano.manila.config.LayoutCodec;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;

public final class LayoutEditorScreen extends Screen {
    private final Screen parent;
    private java.util.function.Consumer<com.protoano.manila.config.Layout> apply;
    private MultiLineEditBox editor;
    private String draft;
    private String error = "";

    public LayoutEditorScreen(Screen parent) {
        super(Component.translatable("manila.edit"));
        this.parent = parent;
        draft = LayoutCodec.serialize(ManilaClient.STORE.current());
    }

    public LayoutEditorScreen(Screen parent, com.protoano.manila.config.Layout layout, java.util.function.Consumer<com.protoano.manila.config.Layout> apply) {
        this(parent);
        this.draft = LayoutCodec.serialize(layout);
        this.apply = apply;
    }

    @Override
    protected void init() {
        editor = MultiLineEditBox.builder().build(font, width - 28, Math.max(40, height - 92), title);
        editor.setX(14);
        editor.setY(32);
        editor.setCharacterLimit(1048576);
        editor.setValue(draft);
        editor.setValueListener(value -> draft = value);
        addRenderableWidget(editor);
        addRenderableWidget(Button.builder(Component.translatable("manila.save"), button -> {
            try {
                var parsed = LayoutCodec.parse(editor.getValue());
                if (apply == null) {
                    ManilaClient.STORE.save(parsed);
                } else {
                    apply.accept(parsed);
                }
                minecraft.gui.setScreen(parent);
            } catch (Exception failure) {
                error = failure.getMessage();
            }
        }).bounds(width / 2 - 155, height - 28, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
            .bounds(width / 2 + 5, height - 28, 150, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        context.centeredText(font, font.plainSubstrByWidth(error, width - 24), width / 2, height - 49, 0xFFFF7777);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
