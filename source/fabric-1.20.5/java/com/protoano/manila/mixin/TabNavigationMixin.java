package com.protoano.manila.mixin;

import com.protoano.manila.client.LayoutTab;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tab.TabManager;
import net.minecraft.client.gui.widget.TabButtonWidget;
import net.minecraft.client.gui.widget.TabNavigationWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TabNavigationWidget.class)
public abstract class TabNavigationMixin {
    @Shadow
    @Final
    private TabManager tabManager;
    @Shadow
    private int tabNavWidth;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void manila$render(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (!(tabManager.getCurrentTab() instanceof LayoutTab current)) {
            return;
        }
        context.fill(0, 0, tabNavWidth, 24, 0xFF000000);
        context.fill(0, 23, tabNavWidth, 24, 0xFF777777);
        TabNavigationWidget navigation = (TabNavigationWidget) (Object) this;
        for (var child : navigation.children()) {
            if (child instanceof TabButtonWidget button) {
                button.render(context, mouseX, mouseY, delta);
            }
        }
        callback.cancel();
    }
}
