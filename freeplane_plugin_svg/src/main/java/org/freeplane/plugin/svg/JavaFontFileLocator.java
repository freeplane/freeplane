// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

final class JavaFontFileLocator implements FontFileLocator {
    interface FontPath {
        String read(Font font) throws ReflectiveOperationException;
    }

    private FontPath path;
    private boolean unavailable;

    JavaFontFileLocator() {
    }

    JavaFontFileLocator(FontPath path) {
        this.path = path;
    }

    @Override
    public Optional<Path> locate(Font font) {
        if (unavailable)
            return Optional.empty();
        String name;
        try {
            if (path == null)
                path = physicalFontPath();
            name = path.read(font);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            unavailable = true;
            return Optional.empty();
        }
        if (name == null)
            return Optional.empty();
        try {
            Path file = Paths.get(name);
            if (file.isAbsolute() && Files.isRegularFile(file) && Files.isReadable(file))
                return Optional.of(file.normalize());
        } catch (IllegalArgumentException | SecurityException ignored) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static FontPath physicalFontPath() throws ReflectiveOperationException {
        Class<?> utilities = Class.forName("sun.font.FontUtilities", false, null);
        Class<?> physical = Class.forName("sun.font.PhysicalFont", false, null);
        Method getFont = utilities.getMethod("getFont2D", Font.class);
        Field name = physical.getDeclaredField("platName");
        name.setAccessible(true);
        return font -> {
            Object face = getFont.invoke(null, font);
            return physical.isInstance(face) ? (String) name.get(face) : null;
        };
    }
}
