package com.protoano.manila.editor;

import com.protoano.manila.config.Layout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class EditorCanvas {
    public interface Paint {
        void fill(int left, int top, int right, int bottom, int color);
        void text(String text, int x, int y, int color, int maximumWidth);
        void clip(int left, int top, int right, int bottom);
        void unclip();
        void background(Layout.Tab tab, int x, int y, int width, int height);
        void button(String label, int x, int y, int width, int height, boolean selected);
        void centered(String label, int x, int y, int color);
    }

    private record Tile(String id, String label) {
    }

    private record Hit(String kind, int index, int column, int x, int y, int width, int height) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private static final List<Tile> PALETTE = List.of(
        new Tile("world_name", "World name"), new Tile("seed_prompt", "Seed"), new Tile("game_mode", "Game mode"),
        new Tile("difficulty", "Difficulty"), new Tile("cheats_toggle", "Allow commands"), new Tile("world_type", "World type"),
        new Tile("customize_world", "Customize world"), new Tile("structures_gen", "Structures"), new Tile("bonus_chest", "Bonus chest"),
        new Tile("game_rules_tab", "Game rules"), new Tile("experiments_tab", "Experiments"), new Tile("datapacks_tab", "Data packs"),
        new Tile("gamerules.mob_griefing", "Mob griefing"), new Tile("gamerules.do_fire_tick", "Fire spread"),
        new Tile("gamerules.keep_inventory", "Keep inventory"), new Tile("gamerules.random_tick_speed", "Random tick speed"),
        new Tile("gamerules.do_daylight_cycle", "Daylight cycle"), new Tile("gamerules.do_weather_cycle", "Weather cycle"),
        new Tile("gamerules.do_mob_spawning", "Mob spawning"), new Tile("gamerules.do_immediate_respawn", "Immediate respawn"),
        new Tile("gamerules.custom_rule", "Custom rule / module")
    );
    private final EditorModel model;
    private final Consumer<String> action;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, double[]> motion = new HashMap<>();
    private List<Tile> filtered = PALETTE;
    private int left;
    private int right;
    private int top = 88;
    private int bottom;
    private int paletteWidth;
    private double scroll;
    private double scrollTarget;
    private double paletteScroll;
    private double paletteTarget;
    private int tabOffset;
    private int tabsVisible;
    private int tabWidth;
    private Hit pressed;
    private int sourceTab;
    private Layout.Module draggedModule;
    private boolean dragging;
    private double pressX;
    private double pressY;
    private double mouseX;
    private double mouseY;
    private long lastFrame;
    private long tabHoverStart;
    private int tabHover = -1;
    private boolean animate = true;
    private String status = "Drop inside rows to share, between rows to split; hover tabs to move.";

    public EditorCanvas(EditorModel model, Consumer<String> action) {
        this.model = model;
        this.action = action;
    }

    public void filter(String query) {
        String needle = query.toLowerCase(Locale.ROOT).trim();
        filtered = PALETTE.stream().filter(tile -> tile.label().toLowerCase(Locale.ROOT).contains(needle) || tile.id().contains(needle)).toList();
        paletteTarget = 0;
    }

    public void motion(boolean enabled) {
        animate = enabled;
    }

    public boolean motion() {
        return animate;
    }

    public void status(String message) {
        status = message == null ? "Could not complete that edit." : message;
    }

    public void revealTab() {
        if (model.tab() < tabOffset) {
            tabOffset = model.tab();
        }
        if (model.tab() >= tabOffset + Math.max(1, tabsVisible)) {
            tabOffset = model.tab() - Math.max(1, tabsVisible) + 1;
        }
    }

    public void render(Paint paint, int width, int height, double mx, double my) {
        mouseX = mx;
        mouseY = my;
        long now = System.nanoTime();
        double seconds = lastFrame == 0 ? 0.016 : Math.min(0.05, (now - lastFrame) / 1_000_000_000.0);
        lastFrame = now;
        double blend = animate ? 1 - Math.exp(-seconds * 20) : 1;
        paletteWidth = Math.max(88, Math.min(126, width / 4));
        left = paletteWidth + 20;
        right = width - 10;
        bottom = height - 54;
        paint.background(new Layout.Tab("", "minecraft:dirt", null, List.of()), 0, 0, width, height);
        paint.fill(0, 0, width, height, 0xB0000000);
        paint.centered("Manila Layout" + (model.dirty() ? " *" : ""), width / 2, 10, 0xFFFFFFFF);
        paint.fill(8, 54, paletteWidth + 12, bottom, 0x80000000);
        paint.centered("Modules", (paletteWidth + 20) / 2, 58, 0xFFFFFFFF);
        paint.fill(left, 84, right, bottom, 0x80000000);
        if (right > left && bottom > top) {
            paint.clip(left, top, right, bottom);
            paint.background(model.layout().tabs().get(model.tab()), left, top, right - left, bottom - top);
            paint.fill(left, top, right, bottom, 0x70000000);
            paint.unclip();
        }
        hits.clear();
        tabsVisible = Math.max(1, (right - left - 36) / 78);
        tabsVisible = Math.min(tabsVisible, model.layout().tabs().size());
        revealTab();
        tabOffset = Math.max(0, Math.min(tabOffset, model.layout().tabs().size() - tabsVisible));
        tabWidth = Math.max(30, (right - left - 36) / tabsVisible);
        Map<String, Integer> tabOccurrences = new HashMap<>();
        for (int i = 0; i < tabsVisible; i++) {
            int index = i + tabOffset;
            int x = left + i * tabWidth;
            Hit hit = new Hit("tab", index, 0, x, 58, tabWidth - 3, 22);
            hits.add(hit);
            int color = hit.contains(mx, my) ? 0xFFFFFFFF : 0xFF777777;
            String tabName = model.layout().tabs().get(index).name();
            String tabKey = "tab:" + tabName + ":" + tabOccurrences.merge(tabName, 1, Integer::sum);
            double[] tabMotion = motion.computeIfAbsent(tabKey, ignored -> new double[] {x, 0});
            tabMotion[0] += (x - tabMotion[0]) * blend;
            int tabX = (int) Math.round(tabMotion[0]);
            int tabY = index == model.tab() ? 56 : 59;
            paint.fill(tabX, tabY, tabX + tabWidth - 3, 83, color);
            paint.background(model.layout().tabs().get(index), tabX + 1, tabY + 1, tabWidth - 5, 82 - tabY);
            paint.fill(tabX + 1, tabY + 1, tabX + tabWidth - 4, 83, index == model.tab() ? 0x70000000 : 0x99000000);
            paint.text(tabName, tabX + 7, 65, 0xFFFFFFFF, tabWidth - 16);
            if (index == model.tab()) {
                paint.fill(tabX + 7, 77, tabX + tabWidth - 10, 78, 0xFFFFFFFF);
            }
            if (dragging && pressed.kind().equals("tab") && hit.contains(mx, my)) {
                paint.fill(x, 57, x + 2, 81, 0xFFFFFFFF);
            }
        }
        hits.add(new Hit("previous", 0, 0, right - 34, 58, 16, 22));
        hits.add(new Hit("next", 0, 0, right - 16, 58, 16, 22));
        paint.button("<", right - 34, 59, 16, 20, false);
        paint.button(">", right - 16, 59, 16, 20, false);
        paletteTarget = clamp(paletteTarget, 0, Math.max(0, filtered.size() * 25 - (bottom - 94)));
        paletteScroll += (paletteTarget - paletteScroll) * blend;
        paint.clip(10, 94, paletteWidth + 10, bottom - 2);
        for (int i = 0; i < filtered.size(); i++) {
            int y = 94 + i * 25 - (int) paletteScroll;
            Tile tile = filtered.get(i);
            Hit hit = new Hit("palette", i, 0, 13, y, paletteWidth - 5, 22);
            if (y + 22 > 94 && y < bottom) {
                hits.add(hit);
            }
            paint.button(tile.label(), 13, y, paletteWidth - 5, 22, false);
        }
        paint.unclip();
        double paletteOverflow = Math.max(0, filtered.size() * 25 - (bottom - 94));
        if (paletteOverflow > 0) {
            int thumb = 94 + (int) ((bottom - 110) * paletteScroll / paletteOverflow);
            paint.fill(paletteWidth + 9, thumb, paletteWidth + 11, thumb + 14, 0xFFAAAAAA);
        }
        if (filtered.isEmpty()) {
            paint.text("No matches", 16, 100, 0xFFAAAAAA, paletteWidth - 12);
        }
        List<List<Layout.Module>> rows = model.layout().tabs().get(model.tab()).rows();
        if (dragging && !pressed.kind().equals("tab") && mx >= left && mx < right) {
            if (my > bottom - 15 && my < bottom + 8) {
                scrollTarget += seconds * 170;
            } else if (my < top + 15 && my > top - 8) {
                scrollTarget -= seconds * 170;
            }
        }
        scrollTarget = clamp(scrollTarget, 0, Math.max(0, rows.size() * 40 + 36 - (bottom - top)));
        scroll += (scrollTarget - scroll) * blend;
        paint.clip(left, top, right, bottom);
        Map<String, Integer> occurrences = new HashMap<>();
        for (int r = 0; r < rows.size(); r++) {
            List<Layout.Module> row = rows.get(r);
            int y = top + 8 + r * 40 - (int) scroll;
            int cardWidth = Math.max(12, (right - left - 16 - (row.size() - 1) * 5) / row.size());
            for (int c = 0; c < row.size(); c++) {
                Layout.Module module = row.get(c);
                int x = left + 8 + c * (cardWidth + 5);
                Hit hit = new Hit("module", r, c, x, y, cardWidth, 30);
                if (y + 30 > top && y < bottom) {
                    hits.add(hit);
                }
                String key = model.tab() + ":" + module.id() + ":" + occurrences.merge(module.id(), 1, Integer::sum);
                double[] position = motion.computeIfAbsent(key, ignored -> new double[] {x, y});
                position[0] += (x - position[0]) * blend;
                int lift = hit.contains(mx, my) && !dragging ? 2 : 0;
                position[1] += (y - lift - position[1]) * blend;
                int dx = (int) Math.round(position[0]);
                int dy = (int) Math.round(position[1]);
                boolean selected = model.row() == r && model.column() == c;
                boolean origin = dragging && sourceTab == model.tab() && pressed.kind().equals("module") && pressed.index() == r && pressed.column() == c;
                paint.button(label(module), dx, dy + 4, cardWidth, 22, selected);
                if (origin) {
                    paint.fill(dx, dy + 4, dx + cardWidth, dy + 26, 0x88000000);
                }
            }
        }
        int emptyY = top + 8 + rows.size() * 40 - (int) scroll;
        paint.fill(left + 8, emptyY, right - 8, emptyY + 28, 0x66000000);
        paint.text(rows.isEmpty() ? "Drop a module to start this tab" : "+ Drop here for a new row", left + 16, emptyY + 10, 0xFFAAAAAA, right - left - 32);
        if (dragging && !pressed.kind().equals("tab") && mx >= left && mx < right && my >= top && my < bottom) {
            int[] target = target(mx, my);
            int y = top + 8 + target[0] * 40 - (int) scroll;
            if (target[2] == 1) {
                paint.fill(left + 6, y - 4, right - 6, y - 1, 0xFFFFFFFF);
            } else {
                int count = rows.get(target[0]).size();
                int x = left + 8 + target[1] * (right - left - 16) / Math.max(1, count);
                x = Math.min(right - 9, x);
                paint.fill(x, y, x + 3, y + 30, count < 4 || sourceTab == model.tab() && pressed.kind().equals("module") && pressed.index() == target[0] ? 0xFFFFFFFF : 0xFFFF7777);
            }
        }
        paint.unclip();
        if (dragging && pressed.kind().equals("tab")) {
            paint.button(model.layout().tabs().get(pressed.index()).name(), (int) mx + 8, (int) my + 9, 110, 22, true);
        }
        if (dragging && draggedModule != null) {
            paint.button(label(draggedModule), (int) mx + 8, (int) my + 9, 126, 22, true);
        }
        if (dragging && !pressed.kind().equals("tab")) {
            Hit hoveredTab = hits.stream().filter(hit -> hit.kind().equals("tab") && hit.contains(mx, my)).findFirst().orElse(null);
            int hovered = hoveredTab == null ? -1 : hoveredTab.index();
            if (hovered != tabHover) {
                tabHover = hovered;
                tabHoverStart = now;
            } else if (hovered >= 0 && hovered != model.tab() && now - tabHoverStart > 400_000_000L) {
                model.select(hovered, -1, -1);
                scrollTarget = 0;
                scroll = 0;
            }
        }
        double overflow = Math.max(0, rows.size() * 40 + 36 - (bottom - top));
        if (overflow > 0) {
            int thumb = top + (int) ((bottom - top - 16) * scroll / overflow);
            paint.fill(right - 3, thumb, right - 1, thumb + 16, 0xFFFFFFFF);
        }
        paint.text(status, 10, height - 44, 0xFFAAAAAA, width - 20);
        if (motion.size() > 1024) {
            motion.clear();
        }
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public static String label(Layout.Module module) {
        if (module.label() != null) {
            return module.label();
        }
        return PALETTE.stream().filter(tile -> tile.id().equals(module.id())).map(Tile::label).findFirst().orElse(module.id().replace("gamerules.", "").replace('_', ' '));
    }

    private int[] target(double x, double y) {
        List<List<Layout.Module>> rows = model.layout().tabs().get(model.tab()).rows();
        double local = y - top - 8 + scroll;
        int row = Math.max(0, Math.min((int) Math.floor(local / 40), rows.size()));
        double within = local - row * 40;
        if (row == rows.size() || within < 5) {
            return new int[] {row, 0, 1};
        }
        if (within > 27) {
            return new int[] {row + 1, 0, 1};
        }
        int column = (int) Math.round((x - left - 8) / Math.max(1, right - left - 16) * rows.get(row).size());
        return new int[] {row, Math.max(0, Math.min(column, rows.get(row).size())), 0};
    }

    public boolean click(double x, double y, int button, boolean doubleClick) {
        if (button != 0) {
            return false;
        }
        Hit hit = hits.stream().filter(candidate -> candidate.contains(x, y))
            .filter(candidate -> !candidate.kind().equals("palette") || y >= 94 && y < bottom)
            .filter(candidate -> !candidate.kind().equals("module") || y >= top && y < bottom).findFirst().orElse(null);
        if (hit == null) {
            return false;
        }
        if (hit.kind().equals("previous") || hit.kind().equals("next")) {
            int next = Math.max(0, Math.min(model.tab() + (hit.kind().equals("next") ? 1 : -1), model.layout().tabs().size() - 1));
            model.select(next, -1, -1);
            revealTab();
            return true;
        }
        pressed = hit;
        sourceTab = model.tab();
        pressX = x;
        pressY = y;
        dragging = false;
        if (hit.kind().equals("tab")) {
            model.select(hit.index(), -1, -1);
            scrollTarget = 0;
            scroll = 0;
            draggedModule = null;
        } else if (hit.kind().equals("module")) {
            model.select(model.tab(), hit.index(), hit.column());
            draggedModule = model.selectedModule();
        } else {
            draggedModule = EditorModel.module(filtered.get(hit.index()).id());
        }
        if (doubleClick && !hit.kind().equals("palette")) {
            pressed = null;
            action.accept("properties");
        }
        return true;
    }

    public boolean drag(double x, double y) {
        if (pressed == null) {
            return false;
        }
        if (Math.hypot(x - pressX, y - pressY) > 4) {
            dragging = true;
        }
        return true;
    }

    public boolean release(double x, double y) {
        if (pressed == null) {
            return false;
        }
        try {
            if (dragging && pressed.kind().equals("tab")) {
                Hit tab = hits.stream().filter(hit -> hit.kind().equals("tab") && hit.contains(x, y)).findFirst().orElse(null);
                if (tab != null) {
                    model.moveTab(pressed.index(), tab.index());
                }
            } else if (dragging && x >= left && x < right && y >= top && y < bottom) {
                int[] target = target(x, y);
                model.place(draggedModule, sourceTab, pressed.kind().equals("module") ? pressed.index() : -1, pressed.column(), model.tab(), target[0], target[1], target[2] == 1);
                status = "Moved. Undo is always available.";
            } else if (!dragging && pressed.kind().equals("palette")) {
                int row = model.layout().tabs().get(model.tab()).rows().size();
                model.place(draggedModule, -1, -1, -1, model.tab(), row, 0, true);
                scrollTarget = row * 40;
                status = "Added. Select Properties to customize this module.";
            }
        } catch (RuntimeException failure) {
            status(failure.getMessage());
        }
        pressed = null;
        draggedModule = null;
        dragging = false;
        return true;
    }

    public boolean scroll(double x, double y, double amount) {
        if (y < top || y > bottom) {
            return false;
        }
        if (x < left) {
            paletteTarget -= amount * 40;
        } else {
            scrollTarget -= amount * 40;
        }
        return true;
    }

    public void cancelDrag() {
        pressed = null;
        dragging = false;
        draggedModule = null;
    }
}
