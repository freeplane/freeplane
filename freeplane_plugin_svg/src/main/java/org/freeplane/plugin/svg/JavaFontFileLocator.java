// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Optional;

final class JavaFontFileLocator implements FontFileLocator {
    interface FontPath {
        LocatedFont read(Font font) throws ReflectiveOperationException;
    }

    private FontPath path;
    private boolean unavailable;

    JavaFontFileLocator() {
    }

    JavaFontFileLocator(FontPath path) {
        this.path = path;
    }

    @Override
    public Optional<LocatedFont> locate(Font font) {
        if (unavailable || FontFileLocator.isLogicalFamily(font))
            return Optional.empty();
        try {
            if (path == null)
                path = physicalFontPath();
            LocatedFont face = path.read(font);
            if (face != null && face.postScriptName != null && !face.postScriptName.isEmpty()
                    && face.path.isAbsolute() && Files.isRegularFile(face.path) && Files.isReadable(face.path))
                return Optional.of(face);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            unavailable = path == null;
        }
        return Optional.empty();
    }

    private static FontPath physicalFontPath() throws ReflectiveOperationException {
        Class<?> utilities = Class.forName("sun.font.FontUtilities", false, null);
        Class<?> physical = Class.forName("sun.font.PhysicalFont", false, null);
        Method getFont = utilities.getMethod("getFont2D", Font.class);
        Method postScriptName = physical.getMethod("getPostscriptName");
        Field name = physical.getDeclaredField("platName");
        name.setAccessible(true);
        return new FontPath() {
            private Method slot;

            @Override
            public LocatedFont read(Font font) throws ReflectiveOperationException {
                Object face = getFont.invoke(null, font);
                if (!physical.isInstance(face)) {
                    if (slot == null)
                        slot = Class.forName("sun.font.CompositeFont", false, null).getMethod("getSlotFont", int.class);
                    if (!slot.getDeclaringClass().isInstance(face))
                        return null;
                    face = slot.invoke(face, 0);
                    if (!physical.isInstance(face))
                        return null;
                }
                String file = (String) name.get(face);
                return file == null ? null : new LocatedFont(Paths.get(file), (String) postScriptName.invoke(face));
            }
        };
    }
}
