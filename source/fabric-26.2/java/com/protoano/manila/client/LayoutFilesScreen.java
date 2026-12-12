package com.protoano.manila.client;

import com.protoano.manila.config.LayoutStore;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class LayoutFilesScreen extends Screen {
    private final Screen parent;
    private final com.protoano.manila.editor.EditorModel model;
    private EditBox filename;
    private String status = "";

    public LayoutFilesScreen(Screen parent, com.protoano.manila.editor.EditorModel model) {
        super(Component.translatable("manila.configure"));
        this.parent = parent;
        this.model = model;
    }

    @Override
    protected void init() {
        int left = width / 2 - 155;
        addRenderableWidget(Button.builder(Component.translatable("manila.preset.default"), button -> perform(() -> model.replace(LayoutStore.preset("default"))))
            .bounds(left, 45, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("manila.preset.chariot"), button -> perform(() -> model.replace(LayoutStore.preset("chariot"))))
            .bounds(left + 160, 45, 150, 20).build());
        filename = new EditBox(font, left, 82, 310, 20, Component.translatable("manila.filename"));
        filename.setMaxLength(64);
        filename.setValue("my-layout");
        addRenderableWidget(filename);
        addRenderableWidget(Button.builder(Component.translatable("manila.import"), button -> perform(() -> model.replace(ManilaClient.STORE.loadNamed(filename.getValue()))))
            .bounds(left, 110, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("manila.export"), button -> perform(() -> ManilaClient.STORE.exportLayout(filename.getValue(), model.layout())))
            .bounds(left + 160, 110, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("manila.open_folder"), button -> net.minecraft.util.Util.getPlatform().openPath(ManilaClient.STORE.directory()))
            .bounds(left, 140, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("manila.reload"), button -> {
            ManilaClient.STORE.reload();
            model.replace(ManilaClient.STORE.current());
            status = ManilaClient.STORE.error() == null ? "Layout reloaded" : ManilaClient.STORE.error();
        }).bounds(left + 160, 140, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("manila.edit"), button -> minecraft.gui.setScreen(new LayoutEditorScreen(this, model.layout(), model::replace)))
            .bounds(width / 2 - 75, 180, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
            .bounds(width / 2 - 75, height - 28, 150, 20).build());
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
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 15, 0xFFFFFFFF);
        context.text(font, Component.translatable("manila.filename"), width / 2 - 155, 71, 0xFFCCCCCC);
        context.centeredText(font, font.plainSubstrByWidth(status, width - 20), width / 2, 169, 0xFFFFFFAA);
    }

    @Override
    public void onClose() {
        if (parent instanceof LayoutHost host) {
            host.manila$reloadLayout();
        }
        minecraft.gui.setScreen(parent);
    }

    private interface Action {
        void run() throws Exception;
    }
}
