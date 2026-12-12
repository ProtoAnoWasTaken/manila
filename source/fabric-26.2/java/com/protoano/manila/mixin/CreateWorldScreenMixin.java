package com.protoano.manila.mixin;

import com.protoano.manila.client.LayoutTab;
import com.protoano.manila.client.ManilaClient;
import com.protoano.manila.client.ManilaConfigScreen;
import com.protoano.manila.client.VanillaModules;
import com.protoano.manila.config.Layout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.network.chat.Component;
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
    private MenuTabBar tabNavigationBar;
    @Shadow
    public abstract void repositionElements();
    @Unique
    private Button manila$config;
    @Unique
    private int manila$gap = 10;
    @Unique
    private List<LayoutTab> manila$tabs = List.of();
    @Unique
    private int manila$tabPage;
    @Unique
    private Map<String, AbstractWidget> manila$modules = Map.of();
    @Unique
    private final List<Button> manila$arrows = new ArrayList<>();

    protected CreateWorldScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void manila$install(CallbackInfo callback) {
        ManilaClient.STORE.reload();
        try {
            List<Tab> original = tabNavigationBar.getTabs();
            Map<String, AbstractWidget> modules = VanillaModules.collect((CreateWorldScreen) (Object) this, original);
            manila$modules = modules;
            manila$reloadLayout();
        } catch (RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger("Manila").warn("Could not apply world creation layout; using vanilla controls", failure);
        }
        Button config = Button.builder(Component.empty(), button -> {
            minecraft.gui.setScreen(new ManilaConfigScreen((Screen) (Object) this));
        }).bounds(width / 2 - 10, height - 28, 20, 20).createNarration(supplier -> Component.translatable("manila.configure")).build();
        config.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("manila.configure")));
        manila$config = config;
        if (ManilaClient.STORE.error() != null) {
            config.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(ManilaClient.STORE.error())));
        }
        addRenderableWidget(config);
        manila$positionFooter();
    }

    @Override
    public void manila$reloadLayout() {
        ManilaClient.STORE.reload();
        List<LayoutTab> replacement = new ArrayList<>();
        for (Layout.Tab tab : ManilaClient.STORE.current().tabs()) {
            replacement.add(new LayoutTab((CreateWorldScreen) (Object) this, tab, manila$modules));
        }
        for (Button arrow : manila$arrows) {
            removeWidget(arrow);
        }
        manila$arrows.clear();
        manila$tabs = replacement;
        manila$tabPage = 0;
        manila$showTabPage();
        if (manila$tabs.size() > 4) {
            Button previous = Button.builder(Component.literal("<"), pressed -> {
                manila$tabPage = Math.floorMod(manila$tabPage - 1, (manila$tabs.size() + 3) / 4);
                manila$showTabPage();
            }).bounds(6, 28, 24, 20).build();
            Button next = Button.builder(Component.literal(">"), pressed -> {
                manila$tabPage = (manila$tabPage + 1) % ((manila$tabs.size() + 3) / 4);
                manila$showTabPage();
            }).bounds(width - 30, 28, 24, 20).build();
            manila$arrows.add(previous);
            manila$arrows.add(next);
            addRenderableWidget(previous);
            addRenderableWidget(next);
        }
    }

    @Unique
    private void manila$showTabPage() {
        removeWidget(tabNavigationBar);
        int first = manila$tabPage * 4;
        Tab[] page = manila$tabs.subList(first, Math.min(first + 4, manila$tabs.size())).toArray(Tab[]::new);
        MenuTabBar.Builder builder = MenuTabBar.builder(tabManager, width);
        for (Tab tab : page) {
            builder.addTab(tab);
        }
        tabNavigationBar = builder.build();
        addRenderableWidget(tabNavigationBar);
        tabNavigationBar.selectTab(0, false);
        repositionElements();
        setFocused(tabNavigationBar);
    }

    @Inject(method = "extractMenuBackground", at = @At("HEAD"), cancellable = true)
    private void manila$background(GuiGraphicsExtractor context, CallbackInfo callback) {
        if (!(tabManager.getCurrentTab() instanceof LayoutTab current)) {
            return;
        }
        com.protoano.manila.client.TabBackground.draw(context, current.definition(), 0, 0, width, height, 0x70000000);
        context.fill(0, 0, width, 24, 0xFF000000);
        callback.cancel();
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void manila$footerPosition(CallbackInfo callback) {
        manila$positionFooter();
    }

    @Unique
    private void manila$positionFooter() {
        AbstractWidget create = null;
        AbstractWidget cancel = null;
        for (var child : children()) {
            if (child instanceof Button control) {
                if (control.getMessage().getString().equals(Component.translatable("selectWorld.create").getString())) {
                    create = control;
                } else if (control.getMessage().getString().equals(Component.translatable("gui.cancel").getString())) {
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

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void manila$folderIcon(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (manila$config != null) {
            com.protoano.manila.client.TabBackground.icon(context, manila$config.getX() + 2, manila$config.getY() + 4);
        }
    }
}
