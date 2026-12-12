package com.protoano.manila.client;

import com.protoano.manila.config.Layout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.tab.Tab;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;

public final class LayoutTab implements Tab {
    private final Layout.Tab definition;
    private final List<List<ClickableWidget>> rows = new ArrayList<>();
    private final List<ClickableWidget> children = new ArrayList<>();
    private final Map<ClickableWidget, TextWidget> labels = new java.util.IdentityHashMap<>();
    private final ButtonWidget previous;
    private final ButtonWidget next;
    private ScreenRect area;
    private int page;
    private int pageSize = 1;

    public LayoutTab(CreateWorldScreen screen, Layout.Tab definition, Map<String, ClickableWidget> vanilla) {
        this.definition = definition;
        Set<String> used = new HashSet<>();
        for (List<Layout.Module> row : definition.rows()) {
            List<ClickableWidget> widgets = new ArrayList<>();
            for (Layout.Module module : row) {
                if (module.requiresMod() != null && !FabricLoader.getInstance().isModLoaded(module.requiresMod())) {
                    continue;
                }
                ClickableWidget widget;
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
                if (widget instanceof TextFieldWidget) {
                    Text label = widget.getMessage();
                    if (module.label() != null) {
                        label = Text.literal(module.label());
                    } else if (module.translation() != null) {
                        label = Text.translatable(module.translation());
                    }
                    TextWidget text = new TextWidget(label, MinecraftClient.getInstance().textRenderer);
                    labels.put(widget, text);
                    children.add(text);
                }
            }
            if (!widgets.isEmpty()) {
                rows.add(widgets);
            }
        }
        previous = ButtonWidget.builder(Text.literal("<"), button -> turnPage(-1)).width(40).build();
        next = ButtonWidget.builder(Text.literal(">"), button -> turnPage(1)).width(40).build();
        previous.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("manila.previous_rows")));
        next.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("manila.next_rows")));
        children.add(previous);
        children.add(next);
    }

    public Layout.Tab definition() {
        return definition;
    }

    @Override
    public Text getTitle() {
        return Text.literal(definition.name());
    }

    @Override
    public void forEachChild(Consumer<ClickableWidget> consumer) {
        children.forEach(consumer);
    }

    @Override
    public void refreshGrid(ScreenRect rectangle) {
        area = rectangle;
        int header = ManilaClient.STORE.current().tabs().size() > 4 ? 30 : 8;
        int top = rectangle.getTop() + header;
        pageSize = Math.max(1, (rectangle.height() - header - 6) / 36);
        if (rows.size() > pageSize) {
            pageSize = Math.max(1, (rectangle.height() - header - 32) / 36);
        }
        page = Math.min(page, Math.max(0, (rows.size() - 1) / pageSize));
        for (ClickableWidget child : children) {
            child.visible = false;
            child.setFocused(false);
        }
        int contentWidth = Math.max(80, Math.min(360, rectangle.width() - 24));
        int left = rectangle.getLeft() + (rectangle.width() - contentWidth) / 2;
        int end = Math.min(rows.size(), (page + 1) * pageSize);
        for (int index = page * pageSize; index < end; index++) {
            List<ClickableWidget> row = rows.get(index);
            int width = (contentWidth - (row.size() - 1) * 6) / row.size();
            int y = top + (index - page * pageSize) * 36;
            for (int column = 0; column < row.size(); column++) {
                ClickableWidget widget = row.get(column);
                widget.setX(left + column * (width + 6));
                widget.setY(y + 12);
                widget.setWidth(width);
                widget.visible = true;
                TextWidget label = labels.get(widget);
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
        previous.setY(rectangle.getBottom() - 24);
        next.setY(rectangle.getBottom() - 24);
    }

    public void turnPage(int direction) {
        page = Math.max(0, Math.min(Math.max(0, (rows.size() - 1) / pageSize), page + direction));
        if (area != null) {
            refreshGrid(area);
        }
    }

    @Override
    public void tick() {
        for (ClickableWidget child : children) {
            if (child.visible && child instanceof TextFieldWidget field) {
                field.tick();
            }
        }
    }
}
