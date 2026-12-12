package com.protoano.manila.editor;

import com.protoano.manila.config.Layout;
import com.protoano.manila.config.LayoutCodec;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public final class EditorModel {
    private Layout layout;
    private Layout saved;
    private final Deque<Layout> undo = new ArrayDeque<>();
    private final Deque<Layout> redo = new ArrayDeque<>();
    private int tab;
    private int row = -1;
    private int column = -1;

    public EditorModel(Layout initial) {
        layout = initial;
        saved = initial;
    }

    public Layout layout() {
        return layout;
    }

    public boolean dirty() {
        return !layout.equals(saved);
    }

    public void markSaved() {
        saved = layout;
    }

    public int tab() {
        return tab;
    }

    public int row() {
        return row;
    }

    public int column() {
        return column;
    }

    public void select(int selectedTab, int selectedRow, int selectedColumn) {
        tab = Math.max(0, Math.min(selectedTab, layout.tabs().size() - 1));
        row = selectedRow;
        column = selectedColumn;
        normalizeSelection();
    }

    private void normalizeSelection() {
        tab = Math.min(tab, layout.tabs().size() - 1);
        if (row < 0 || row >= layout.tabs().get(tab).rows().size()) {
            row = -1;
            column = -1;
        } else {
            column = Math.max(0, Math.min(column, layout.tabs().get(tab).rows().get(row).size() - 1));
        }
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void replace(Layout replacement) {
        Layout validated = LayoutCodec.parse(LayoutCodec.serialize(replacement));
        if (validated.equals(layout)) {
            return;
        }
        undo.push(layout);
        while (undo.size() > 100) {
            undo.removeLast();
        }
        redo.clear();
        layout = validated;
        normalizeSelection();
    }

    public void undo() {
        if (canUndo()) {
            redo.push(layout);
            layout = undo.pop();
            normalizeSelection();
        }
    }

    public void redo() {
        if (canRedo()) {
            undo.push(layout);
            layout = redo.pop();
            normalizeSelection();
        }
    }

    private void tabs(List<Layout.Tab> tabs) {
        replace(new Layout(1, layout.name(), List.copyOf(tabs)));
    }

    public void addTab() {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        tabs.add(new Layout.Tab("New tab", "minecraft:dirt", null, List.of()));
        tabs(tabs);
        select(tabs.size() - 1, -1, -1);
    }

    public void moveTab(int from, int to) {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        Layout.Tab moving = tabs.remove(from);
        int target = Math.max(0, Math.min(to, tabs.size()));
        tabs.add(target, moving);
        tabs(tabs);
        select(target, -1, -1);
    }

    public void delete() {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        if (row < 0) {
            if (tabs.size() == 1) {
                throw new IllegalArgumentException("Keep at least one tab.");
            }
            tabs.remove(tab);
        } else {
            List<List<Layout.Module>> rows = mutableRows(tabs.get(tab));
            rows.get(row).remove(column);
            if (rows.get(row).isEmpty()) {
                rows.remove(row);
            }
            tabs.set(tab, withRows(tabs.get(tab), rows));
        }
        tabs(tabs);
        select(tab, -1, -1);
    }

    public void duplicate() {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        Layout.Tab selected = tabs.get(tab);
        if (row < 0) {
            tabs.add(tab + 1, new Layout.Tab(selected.name() + " copy", selected.background(), selected.tint(), selected.rows()));
            tabs(tabs);
            select(tab + 1, -1, -1);
        } else {
            List<List<Layout.Module>> rows = mutableRows(selected);
            rows.add(row + 1, new ArrayList<>(List.of(rows.get(row).get(column))));
            tabs.set(tab, withRows(selected, rows));
            tabs(tabs);
            select(tab, row + 1, 0);
        }
    }

    public void place(Layout.Module addition, int fromTab, int fromRow, int fromColumn,
                      int toTab, int toRow, int toColumn, boolean newRow) {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        List<List<Layout.Module>> destination = mutableRows(tabs.get(toTab));
        Layout.Module moving = addition;
        if (fromRow >= 0) {
            List<List<Layout.Module>> source = fromTab == toTab ? destination : mutableRows(tabs.get(fromTab));
            moving = source.get(fromRow).remove(fromColumn);
            if (fromTab == toTab && fromRow == toRow && !newRow && fromColumn < toColumn) {
                toColumn--;
            }
            if (source.get(fromRow).isEmpty()) {
                source.remove(fromRow);
                if (fromTab == toTab) {
                    if (fromRow == toRow && !newRow) {
                        newRow = true;
                    } else if (fromRow < toRow) {
                        toRow--;
                    }
                }
            }
            if (fromTab != toTab) {
                tabs.set(fromTab, withRows(tabs.get(fromTab), source));
            }
        }
        toRow = Math.max(0, Math.min(toRow, destination.size()));
        if (newRow || toRow == destination.size()) {
            destination.add(toRow, new ArrayList<>(List.of(moving)));
            toColumn = 0;
        } else {
            List<Layout.Module> target = destination.get(toRow);
            if (target.size() >= 4) {
                throw new IllegalArgumentException("A row can contain up to four modules. Drop between rows instead.");
            }
            toColumn = Math.max(0, Math.min(toColumn, target.size()));
            target.add(toColumn, moving);
        }
        tabs.set(toTab, withRows(tabs.get(toTab), destination));
        tabs(tabs);
        select(toTab, toRow, toColumn);
    }

    public void nudge(int direction) {
        if (row < 0) {
            moveTab(tab, Math.max(0, Math.min(tab + direction, layout.tabs().size() - 1)));
        } else {
            int target = direction < 0 ? row - 1 : row + 2;
            place(null, tab, row, column, tab, target, 0, true);
        }
    }

    public Layout.Module selectedModule() {
        return row < 0 ? null : layout.tabs().get(tab).rows().get(row).get(column);
    }

    public String[] propertyNames() {
        if (row < 0) {
            return new String[] {"Tab name", "Background texture", "Tint (#RRGGBB, blank = automatic)"};
        }
        return new String[] {"Module / gamerule ID", "Display label (optional)", "Type: auto, boolean, input, slider", "Translation key (optional)",
            "Grouped rule IDs (comma separated)", "Minimum (optional)", "Maximum (optional)", "Inverted: true / false",
            "On value (optional)", "Off value (optional)", "Required mod ID (optional)"};
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    public String[] properties() {
        Layout.Tab selected = layout.tabs().get(tab);
        Layout.Module module = selectedModule();
        if (module == null) {
            return new String[] {selected.name(), selected.background(), selected.tint() == null ? "" : String.format("#%06X", selected.tint())};
        }
        return new String[] {module.id(), text(module.label()), module.type(), text(module.translation()), String.join(", ", module.rules()),
            text(module.minimum()), text(module.maximum()), Boolean.toString(module.inverted()), text(module.onValue()), text(module.offValue()), text(module.requiresMod())};
    }

    private static String optional(String text) {
        return text.isBlank() ? null : text.trim();
    }

    private static Integer number(String text) {
        return text.isBlank() ? null : Integer.valueOf(text.trim());
    }

    public void properties(String[] values) {
        List<Layout.Tab> tabs = new ArrayList<>(layout.tabs());
        Layout.Tab selected = tabs.get(tab);
        if (row < 0) {
            Integer tint = null;
            if (!values[2].isBlank()) {
                if (!values[2].matches("#[0-9a-fA-F]{6}")) {
                    throw new IllegalArgumentException("Tint must be blank or #RRGGBB.");
                }
                tint = Integer.parseInt(values[2].substring(1), 16);
            }
            tabs.set(tab, new Layout.Tab(values[0].trim(), values[1].trim(), tint, selected.rows()));
        } else {
            if (!values[7].equalsIgnoreCase("true") && !values[7].equalsIgnoreCase("false")) {
                throw new IllegalArgumentException("Inverted must be true or false.");
            }
            List<String> rules = values[4].isBlank() ? List.of() : java.util.Arrays.stream(values[4].split(",")).map(String::trim).toList();
            Layout.Module module = new Layout.Module(values[0].trim(), optional(values[1]), optional(values[3]), values[2].trim(), rules,
                number(values[5]), number(values[6]), number(values[8]), number(values[9]), Boolean.parseBoolean(values[7]), optional(values[10]));
            List<List<Layout.Module>> rows = mutableRows(selected);
            rows.get(row).set(column, module);
            tabs.set(tab, withRows(selected, rows));
        }
        tabs(tabs);
    }

    private static List<List<Layout.Module>> mutableRows(Layout.Tab tab) {
        List<List<Layout.Module>> rows = new ArrayList<>();
        for (List<Layout.Module> row : tab.rows()) {
            rows.add(new ArrayList<>(row));
        }
        return rows;
    }

    private static Layout.Tab withRows(Layout.Tab tab, List<List<Layout.Module>> rows) {
        return new Layout.Tab(tab.name(), tab.background(), tab.tint(), rows.stream().map(List::copyOf).toList());
    }

    public static Layout.Module module(String id) {
        return new Layout.Module(id, null, null, "auto", List.of(), null, null, null, null, false, null);
    }
}
