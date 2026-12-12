package com.protoano.manila.client;

import com.protoano.manila.config.LayoutStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class LayoutFilesScreen extends Screen {
    private final Screen parent;
    private final com.protoano.manila.editor.EditorModel model;
    private TextFieldWidget filename;
    private String status = "";

    public LayoutFilesScreen(Screen parent, com.protoano.manila.editor.EditorModel model) {
        super(Text.translatable("manila.configure"));
        this.parent = parent;
        this.model = model;
    }

    @Override
    protected void init() {
        int left = width / 2 - 155;
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.preset.default"), button -> perform(() -> model.replace(LayoutStore.preset("default"))))
            .dimensions(left, 45, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.preset.chariot"), button -> perform(() -> model.replace(LayoutStore.preset("chariot"))))
            .dimensions(left + 160, 45, 150, 20).build());
        filename = new TextFieldWidget(textRenderer, left, 82, 310, 20, Text.translatable("manila.filename"));
        filename.setMaxLength(64);
        filename.setText("my-layout");
        addDrawableChild(filename);
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.import"), button -> perform(() -> model.replace(ManilaClient.STORE.loadNamed(filename.getText()))))
            .dimensions(left, 110, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.export"), button -> perform(() -> ManilaClient.STORE.exportLayout(filename.getText(), model.layout())))
            .dimensions(left + 160, 110, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.open_folder"), button -> net.minecraft.util.Util.getOperatingSystem().open(ManilaClient.STORE.directory().toFile()))
            .dimensions(left, 140, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.reload"), button -> {
            ManilaClient.STORE.reload();
            model.replace(ManilaClient.STORE.current());
            status = ManilaClient.STORE.error() == null ? "Layout reloaded" : ManilaClient.STORE.error();
        }).dimensions(left + 160, 140, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("manila.edit"), button -> client.setScreen(new LayoutEditorScreen(this, model.layout(), model::replace)))
            .dimensions(width / 2 - 75, 180, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
            .dimensions(width / 2 - 75, height - 28, 150, 20).build());
    }

    private void perform(Action action) {
        try {
            action.run();
            status = "Draft: " + model.layout().name();
        } catch (Exception failure) {
            status = failure.getMessage();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF181E28);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.translatable("manila.filename"), width / 2 - 155, 71, 0xFFCCCCCC);
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(status, width - 20), width / 2, 169, 0xFFFFFFAA);
    }

    @Override
    public void close() {
        if (parent instanceof LayoutHost host) {
            host.manila$reloadLayout();
        }
        client.setScreen(parent);
    }

    private interface Action {
        void run() throws Exception;
    }
}
