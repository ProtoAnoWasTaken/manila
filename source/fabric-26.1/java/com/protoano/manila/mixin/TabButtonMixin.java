package com.protoano.manila.mixin;

import com.protoano.manila.client.LayoutTab;
import com.protoano.manila.client.TabBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.components.TabButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TabButton.class)
public abstract class TabButtonMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void manila$render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        TabButton button = (TabButton) (Object) this;
        if (!(button.tab() instanceof LayoutTab tab)) {
            return;
        }
        int x = button.getX();
        int y = button.getY() + (button.isSelected() ? 0 : 3);
        int bottom = button.getBottom();
        int border = button.isHovered() || button.isFocused() ? 0xFFE0E0E0 : 0xFF777777;
        context.fill(x, y, button.getRight(), bottom, border);
        TabBackground.draw(context, tab.definition(), x + 1, y + 1, button.getWidth() - 2, bottom - y - 1, button.isSelected() ? 0x70000000 : 0x99000000);
        context.textRendererForWidget(button, GuiGraphicsExtractor.HoveredTextEffects.NONE).acceptScrollingWithDefaultCenter(button.getMessage(), x + 1, button.getRight() - 1, y, bottom);
        if (button.isSelected()) {
            int lineWidth = Math.min(Minecraft.getInstance().font.width(button.getMessage()), button.getWidth() - 4);
            int lineX = x + (button.getWidth() - lineWidth) / 2;
            context.fill(lineX, bottom - 2, lineX + lineWidth, bottom - 1, button.active ? 0xFFFFFFFF : 0xFFA0A0A0);
        }
        callback.cancel();
    }
}
