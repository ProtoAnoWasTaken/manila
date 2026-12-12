package com.protoano.manila.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class LayoutStore {
    private final Path directory;
    private Layout current;
    private String error;

    public LayoutStore(Path directory) {
        this.directory = directory;
        this.current = preset("default");
    }

    public Layout current() {
        return current;
    }

    public String error() {
        return error;
    }

    public Path directory() {
        return directory;
    }

    public void reload() {
        try {
            Files.createDirectories(directory.resolve("layouts"));
            Path active = directory.resolve("layout.json");
            if (!Files.exists(active)) {
                save(current);
            }
            current = read(active);
            error = null;
        } catch (IOException | RuntimeException failure) {
            error = "Layout not loaded: " + failure.getMessage();
        }
    }

    public void save(Layout layout) throws IOException {
        String serialized = LayoutCodec.serialize(layout);
        Layout validated = LayoutCodec.parse(serialized);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "layout-", ".tmp");
        try {
            Files.writeString(temporary, serialized, StandardCharsets.UTF_8);
            Path destination = directory.resolve("layout.json");
            if (Files.exists(destination)) {
                Files.copy(destination, directory.resolve("layout.previous.json"), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException failure) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            current = validated;
            error = null;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public void importLayout(String name) throws IOException {
        save(read(namedFile(name)));
    }

    public Layout loadNamed(String name) throws IOException {
        return read(namedFile(name));
    }

    public void exportLayout(String name) throws IOException {
        exportLayout(name, current);
    }

    public void exportLayout(String name, Layout layout) throws IOException {
        LayoutCodec.parse(LayoutCodec.serialize(layout));
        Files.createDirectories(directory.resolve("layouts"));
        Files.writeString(namedFile(name), LayoutCodec.serialize(layout), StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE_NEW);
    }

    private Path namedFile(String name) {
        if (!name.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Use 1 to 64 letters, numbers, underscores or hyphens");
        }
        return directory.resolve("layouts").resolve(name + ".json");
    }

    private static Layout read(Path file) throws IOException {
        if (Files.size(file) > 1048576) {
            throw new IllegalArgumentException("Layout exceeds 1 MiB");
        }
        return LayoutCodec.parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static Layout preset(String name) {
        if (!name.equals("default") && !name.equals("chariot")) {
            throw new IllegalArgumentException("Unknown preset");
        }
        try (InputStream input = LayoutStore.class.getResourceAsStream("/assets/manila/layouts/" + name + ".json")) {
            if (input == null) {
                throw new IllegalStateException("Missing bundled preset: " + name);
            }
            return LayoutCodec.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read bundled preset", failure);
        }
    }
}
