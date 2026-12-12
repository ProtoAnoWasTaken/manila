package com.protoano.manila.mixin;

import com.protoano.manila.client.LayoutTab;
import com.protoano.manila.client.ManilaClient;
import com.protoano.manila.client.ManilaConfigScreen;
import com.protoano.manila.client.VanillaModules;
import com.protoano.manila.config.Layout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.tab.Tab;
import net.minecraft.client.gui.tab.TabManager;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TabNavigationWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen implements com.protoano.manila.client.LayoutHost {
    @Shadow
    @Final
    private TabManager tabManager;
    @Shadow
    private TabNavigationWidget tabNavigation;
    @Shadow
    public abstract void refreshWidgetPositions();
    @Unique
    private ButtonWidget manila$config;
    @Unique
    private int manila$gap = 10;
    @Unique
    private List<LayoutTab> manila$tabs = List.of();
    @Unique
    private int manila$tabPage;
    @Unique
    private Map<String, ClickableWidget> manila$modules = Map.of();
    @Unique
    private final List<ButtonWidget> manila$arrows = new ArrayList<>();

    protected CreateWorldScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void manila$install(CallbackInfo callback) {
        ManilaClient.STORE.reload();
        try {
            List<Tab> original = ((TabNavigationAccessor) tabNavigation).manila$getTabs();
            Map<String, ClickableWidget> modules = VanillaModules.collect((CreateWorldScreen) (Object) this, original);
            manila$modules = modules;
            manila$reloadLayout();
        } catch (RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger("Manila").warn("Could not apply world creation layout; using vanilla controls", failure);
        }
        ButtonWidget config = ButtonWidget.builder(Text.empty(), button -> {
            client.setScreen(new ManilaConfigScreen((Screen) (Object) this));
        }).dimensions(width / 2 - 10, height - 28, 20, 20).narrationSupplier(supplier -> Text.translatable("manila.configure")).build();
        config.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("manila.configure")));
        manila$config = config;
        if (ManilaClient.STORE.error() != null) {
            config.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(ManilaClient.STORE.error())));
        }
        addDrawableChild(config);
        manila$positionFooter();
    }

    @Override
    public void manila$reloadLayout() {
        ManilaClient.STORE.reload();
        List<LayoutTab> replacement = new ArrayList<>();
        for (Layout.Tab tab : ManilaClient.STORE.current().tabs()) {
            replacement.add(new LayoutTab((CreateWorldScreen) (Object) this, tab, manila$modules));
        }
        for (ButtonWidget arrow : manila$arrows) {
            remove(arrow);
        }
        manila$arrows.clear();
        manila$tabs = replacement;
        manila$tabPage = 0;
        manila$showTabPage();
        if (manila$tabs.size() > 4) {
            ButtonWidget previous = ButtonWidget.builder(Text.literal("<"), pressed -> {
                manila$tabPage = Math.floorMod(manila$tabPage - 1, (manila$tabs.size() + 3) / 4);
                manila$showTabPage();
            }).dimensions(6, 28, 24, 20).build();
            ButtonWidget next = ButtonWidget.builder(Text.literal(">"), pressed -> {
                manila$tabPage = (manila$tabPage + 1) % ((manila$tabs.size() + 3) / 4);
                manila$showTabPage();
            }).dimensions(width - 30, 28, 24, 20).build();
            manila$arrows.add(previous);
            manila$arrows.add(next);
            addDrawableChild(previous);
            addDrawableChild(next);
        }
    }

    @Unique
    private void manila$showTabPage() {
        remove(tabNavigation);
        int first = manila$tabPage * 4;
        Tab[] page = manila$tabs.subList(first, Math.min(first + 4, manila$tabs.size())).toArray(Tab[]::new);
        tabNavigation = TabNavigationWidget.builder(tabManager, width).tabs(page).build();
        addDrawableChild(tabNavigation);
        tabNavigation.selectTab(0, false);
        refreshWidgetPositions();
        setFocused(tabNavigation);
    }

    @Inject(method = "renderDarkening", at = @At("HEAD"), cancellable = true)
    private void manila$background(DrawContext context, CallbackInfo callback) {
        if (!(tabManager.getCurrentTab() instanceof LayoutTab current)) {
            return;
        }
        com.protoano.manila.client.TabBackground.draw(context, current.definition(), 0, 0, width, height, 0x70000000);
        callback.cancel();
    }

    @Inject(method = "refreshWidgetPositions", at = @At("TAIL"))
    private void manila$footerPosition(CallbackInfo callback) {
        manila$positionFooter();
    }

    @Unique
    private void manila$positionFooter() {
        ClickableWidget create = null;
        ClickableWidget cancel = null;
        for (var child : children()) {
            if (child instanceof ButtonWidget control) {
                if (control.getMessage().getString().equals(Text.translatable("selectWorld.create").getString())) {
                    create = control;
                } else if (control.getMessage().getString().equals(Text.translatable("gui.cancel").getString())) {
                    cancel = control;
                }
            }
        }
        if (create == null || cancel == null) {
            return;
        }
        int nativeGap = cancel.getX() - create.getX() - create.getWidth();
        if (nativeGap >= 0 && nativeGap <= 16) {
            manila$gap = nativeGap;
        }
        if (manila$config == null) {
            return;
        }
        int actionWidth = Math.min(150, Math.max(40, (width - 40 - 2 * manila$gap) / 2));
        create.setWidth(actionWidth);
        cancel.setWidth(actionWidth);
        create.setX(width / 2 - 10 - manila$gap - actionWidth);
        cancel.setX(width / 2 + 10 + manila$gap);
        manila$config.setX(width / 2 - 10);
        manila$config.setY(create.getY());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void manila$folderIcon(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (manila$config != null) {
            com.protoano.manila.client.TabBackground.icon(context, manila$config.getX() + 2, manila$config.getY() + 4);
        }
    }
}
