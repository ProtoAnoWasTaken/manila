package com.protoano.manila.client;

import com.protoano.manila.config.LayoutCodec;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.text.Text;

public final class LayoutEditorScreen extends Screen {
    private final Screen parent;
    private java.util.function.Consumer<com.protoano.manila.config.Layout> apply;
    private EditBoxWidget editor;
    private String draft;
    private String error = "";

    public LayoutEditorScreen(Screen parent) {
        super(Text.translatable("manila.edit"));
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
        editor = new EditBoxWidget(textRenderer, 14, 32, width - 28, Math.max(40, height - 92), Text.empty(), title);
        editor.setMaxLength(1048576);
        editor.setText(draft);
        editor.setChangeListener(value -> draft = value);
        addDrawableChild(editor);
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.save"), button -> {
            try {
                var parsed = LayoutCodec.parse(editor.getText());
                if (apply == null) {
                    ManilaClient.STORE.save(parsed);
                } else {
                    apply.accept(parsed);
                }
                client.setScreen(parent);
            } catch (Exception failure) {
                error = failure.getMessage();
            }
        }).dimensions(width / 2 - 155, height - 28, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> close())
            .dimensions(width / 2 + 5, height - 28, 150, 20).build());
    }

    @Override
    public void tick() {
        editor.tick();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(error, width - 24), width / 2, height - 49, 0xFF7777);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
