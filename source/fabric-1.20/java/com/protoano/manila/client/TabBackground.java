package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public final class TabBackground {
    private TabBackground() {
    }

    public static void draw(DrawContext context, Layout.Tab tab, int x, int y, int width, int height, int shade) {
        Identifier identifier = new Identifier(tab.background());
        String texturePath = identifier.getPath();
        if (texturePath.equals("grass_top")) {
            texturePath = "grass_block_top";
        }
        if (!texturePath.startsWith("textures/")) {
            texturePath = "textures/block/" + texturePath;
        }
        if (!texturePath.endsWith(".png")) {
            texturePath += ".png";
        }
        Identifier texture = new Identifier(identifier.getNamespace(), texturePath);
        if (MinecraftClient.getInstance().getResourceManager().getResource(texture).isEmpty()) {
            texture = new Identifier("minecraft", "textures/block/dirt.png");
        }
        int tint = tab.tint() == null ? 0xFFFFFF : tab.tint();
        if (tab.tint() == null && identifier.getNamespace().equals("minecraft")) {
            if (texturePath.endsWith("grass_block_top.png") || texturePath.endsWith("grass.png") || texturePath.endsWith("fern.png")) {
                tint = 0x91BD59;
            } else if (texturePath.endsWith("oak_leaves.png") || texturePath.endsWith("vine.png")) {
                tint = 0x77AB2F;
            }
        }
        context.setShaderColor(((tint >> 16) & 255) / 255.0F, ((tint >> 8) & 255) / 255.0F, (tint & 255) / 255.0F, 1.0F);
        try {
            context.drawTexture(texture, x, y, 0, (float) x, (float) y, width, height, 32, 32);
        } finally {
            context.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        context.fill(x, y, x + width, y + height, shade);
    }
    public static void icon(DrawContext context, int x, int y) {
        Identifier texture = new Identifier("manila", "folder.png");
        context.drawTexture(texture, x, y, 16, 12, 0.0F, 0.0F, 27, 20, 27, 20);
    }
}
