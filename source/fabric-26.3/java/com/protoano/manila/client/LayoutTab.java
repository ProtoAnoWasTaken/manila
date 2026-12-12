package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;

public final class LayoutTab implements Tab {
    private final Layout.Tab definition;
    private final List<List<AbstractWidget>> rows = new ArrayList<>();
    private final List<AbstractWidget> children = new ArrayList<>();
    private final Map<AbstractWidget, StringWidget> labels = new java.util.IdentityHashMap<>();
    private final Button previous;
    private final Button next;
    private ScreenRectangle area;
    private int page;
    private int pageSize = 1;
    private final net.minecraft.client.gui.layouts.FrameLayout layout = new net.minecraft.client.gui.layouts.FrameLayout();

    public LayoutTab(CreateWorldScreen screen, Layout.Tab definition, Map<String, AbstractWidget> vanilla) {
        this.definition = definition;
        Set<String> used = new HashSet<>();
        for (List<Layout.Module> row : definition.rows()) {
            List<AbstractWidget> widgets = new ArrayList<>();
            for (Layout.Module module : row) {
                if (module.requiresMod() != null && !FabricLoader.getInstance().isModLoaded(module.requiresMod())) {
                    continue;
                }
                AbstractWidget widget;
                if (vanilla.containsKey(module.id()) && !used.add(module.id())) {
                    widget = RuleWidgets.unavailable(module.id(), "A vanilla control can appear only once in each tab");
                } else if (vanilla.containsKey(module.id())) {
                    widget = vanilla.get(module.id());
                } else if (module.id().startsWith("gamerules.") || !module.rules().isEmpty()) {
                    widget = RuleWidgets.create(screen, module);
                } else if (ManilaClient.REGISTRY.module(module.id()) != null) {
                    widget = ManilaClient.REGISTRY.module(module.id()).create(screen, module);
                } else {
                    widget = RuleWidgets.unavailable(module.id(), "Unknown module");
                }
                widgets.add(widget);
                children.add(widget);
                if (widget instanceof EditBox) {
                    Component label = widget.getMessage();
                    if (module.label() != null) {
                        label = Component.literal(module.label());
                    } else if (module.translation() != null) {
                        label = Component.translatable(module.translation());
                    }
                    StringWidget text = new StringWidget(label, Minecraft.getInstance().font);
                    labels.put(widget, text);
                    children.add(text);
                }
            }
            if (!widgets.isEmpty()) {
                rows.add(widgets);
            }
        }
        previous = Button.builder(Component.literal("<"), button -> turnPage(-1)).width(40).build();
        next = Button.builder(Component.literal(">"), button -> turnPage(1)).width(40).build();
        previous.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("manila.previous_rows")));
        next.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("manila.next_rows")));
        children.add(previous);
        children.add(next);
        for (AbstractWidget child : children) {
            layout.addChild(child);
        }
    }

    @Override
    public Component getTabExtraNarration() {
        return Component.empty();
    }

    @Override
    public net.minecraft.client.gui.layouts.Layout getLayout() {
        return layout;
    }

    public Layout.Tab definition() {
        return definition;
    }

    public Component getTabTitle() {
        return Component.literal(definition.name());
    }

    @Override
    public void visitChildren(Consumer<AbstractWidget> consumer) {
        children.forEach(consumer);
    }

    @Override
    public void doLayout(ScreenRectangle rectangle) {
        area = rectangle;
        int header = ManilaClient.STORE.current().tabs().size() > 4 ? 30 : 8;
        int top = rectangle.top() + header;
        pageSize = Math.max(1, (rectangle.height() - header - 6) / 36);
        if (rows.size() > pageSize) {
            pageSize = Math.max(1, (rectangle.height() - header - 32) / 36);
        }
        page = Math.min(page, Math.max(0, (rows.size() - 1) / pageSize));
        for (AbstractWidget child : children) {
            child.visible = false;
            child.setFocused(false);
        }
        int contentWidth = Math.max(80, Math.min(360, rectangle.width() - 24));
        int left = rectangle.left() + (rectangle.width() - contentWidth) / 2;
        int end = Math.min(rows.size(), (page + 1) * pageSize);
        for (int index = page * pageSize; index < end; index++) {
            List<AbstractWidget> row = rows.get(index);
            int width = (contentWidth - (row.size() - 1) * 6) / row.size();
            int y = top + (index - page * pageSize) * 36;
            for (int column = 0; column < row.size(); column++) {
                AbstractWidget widget = row.get(column);
                widget.setX(left + column * (width + 6));
                widget.setY(y + 12);
                widget.setWidth(width);
                widget.visible = true;
                StringWidget label = labels.get(widget);
                if (label != null) {
                    label.setX(widget.getX());
                    label.setY(y);
                    label.setWidth(width);
                    label.visible = true;
                }
            }
        }
        boolean paged = rows.size() > pageSize;
        previous.visible = paged;
        next.visible = paged;
        previous.active = page > 0;
        next.active = end < rows.size();
        previous.setX(left);
        next.setX(left + contentWidth - 40);
        previous.setY(rectangle.bottom() - 24);
        next.setY(rectangle.bottom() - 24);
    }

    public void turnPage(int direction) {
        page = Math.max(0, Math.min(Math.max(0, (rows.size() - 1) / pageSize), page + direction));
        if (area != null) {
            doLayout(area);
        }
    }

}

