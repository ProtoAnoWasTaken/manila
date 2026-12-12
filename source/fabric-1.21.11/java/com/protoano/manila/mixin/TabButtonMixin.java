package com.protoano.manila.mixin;

import com.protoano.manila.client.LayoutTab;
import com.protoano.manila.client.TabBackground;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TabButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TabButtonWidget.class)
public abstract class TabButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void manila$render(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        TabButtonWidget button = (TabButtonWidget) (Object) this;
        if (!(button.getTab() instanceof LayoutTab tab)) {
            return;
        }
        int x = button.getX();
        int y = button.getY() + (button.isCurrentTab() ? 0 : 3);
        int bottom = button.getY() + button.getHeight();
        int border = button.isHovered() || button.isFocused() ? 0xFFE0E0E0 : 0xFF777777;
        context.fill(x, y, x + button.getWidth(), bottom, border);
        TabBackground.draw(context, tab.definition(), x + 1, y + 1, button.getWidth() - 2, bottom - y - 1, button.isCurrentTab() ? 0x70000000 : 0x99000000);
        int color = button.active ? 0xFFFFFFFF : 0xFFA0A0A0;
        context.getHoverListener(button, DrawContext.HoverType.NONE)
            .text(button.getMessage(), x + 1, x + button.getWidth() - 1, y, bottom);
        if (button.isCurrentTab()) {
            int lineWidth = Math.min(MinecraftClient.getInstance().textRenderer.getWidth(button.getMessage()), button.getWidth() - 4);
            int lineX = x + (button.getWidth() - lineWidth) / 2;
            context.fill(lineX, bottom - 2, lineX + lineWidth, bottom - 1, color);
        }
        callback.cancel();
    }
}
