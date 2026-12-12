package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class TabBackground {
    private TabBackground() {
    }

    public static void draw(GuiGraphicsExtractor context, Layout.Tab tab, int x, int y, int width, int height, int shade) {
        Identifier identifier = Identifier.parse(tab.background());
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
        Identifier texture = Identifier.fromNamespaceAndPath(identifier.getNamespace(), texturePath);
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) {
            texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/dirt.png");
        }
        int tint = tab.tint() == null ? 0xFFFFFF : tab.tint();
        if (tab.tint() == null && identifier.getNamespace().equals("minecraft")) {
            if (texturePath.endsWith("grass_block_top.png") || texturePath.endsWith("grass.png") || texturePath.endsWith("fern.png")) {
                tint = 0x91BD59;
            } else if (texturePath.endsWith("oak_leaves.png") || texturePath.endsWith("vine.png")) {
                tint = 0x77AB2F;
            }
        }
        context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, (float) x, (float) y, width, height, 32, 32, 0xFF000000 | tint);
        context.fill(x, y, x + width, y + height, shade);
    }
    public static void icon(GuiGraphicsExtractor context, int x, int y) {
        Identifier texture = Identifier.fromNamespaceAndPath("manila", "folder.png");
        context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, 16, 12, 27, 20, 27, 20);
    }
}
