// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.plaf.FontUIResource;

import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class JavaFontFileLocatorTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void locatesTheFileUsedToCreateTheFont() throws Exception {
        Path font = Files.write(temporary.newFile("gentium.ttf").toPath(), DynamicSvgTestMap.gentiumBytes());
        assertLookup(font, Lookup.PHYSICAL);
        if (Double.parseDouble(System.getProperty("java.specification.version")) >= 17)
            assertLookup(font, Lookup.CLOSED_MODULE);
    }

    @Test
    public void locatesThePrimaryFaceOfASwingComposite() throws Exception {
        Path file = Files.write(temporary.newFile("gentium.ttf").toPath(), DynamicSvgTestMap.gentiumBytes());
        assertLookup(file, Lookup.COMPOSITE);
    }

    private enum Lookup {
        PHYSICAL, COMPOSITE, CLOSED_MODULE
    }

    private void assertLookup(Path font, Lookup lookup) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString());
        if (lookup != Lookup.CLOSED_MODULE && !System.getProperty("java.specification.version").equals("1.8"))
            command.add("--add-opens=java.desktop/sun.font=ALL-UNNAMED");
        command.add("-cp");
        command.add(classes(Probe.class) + File.pathSeparator + classes(JavaFontFileLocator.class));
        command.add(Probe.class.getName());
        command.add(font.toString());
        command.add(lookup.name());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.environment().remove("JDK_JAVA_OPTIONS");
        builder.environment().remove("_JAVA_OPTIONS");
        Path log = temporary.newFile().toPath();
        Process process = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("Font lookup timed out");
        }
        assertThat(process.exitValue()).as(new String(Files.readAllBytes(log), StandardCharsets.UTF_8)).isZero();
    }

    private Path classes(Class<?> type) throws Exception {
        return Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    public static class Probe {
        public static void main(String[] args) throws Exception {
            Path fixture = Paths.get(args[0]);
            Font font = Font.createFont(Font.TRUETYPE_FONT, fixture.toFile());
            JavaFontFileLocator locator = new JavaFontFileLocator();
            Lookup lookup = Lookup.valueOf(args[1]);
            if (lookup == Lookup.CLOSED_MODULE) {
                if (locator.locate(font).isPresent())
                    throw new AssertionError("Unexpected internal access");
            } else {
                Font request = lookup == Lookup.COMPOSITE ? composite(font) : font;
                assertLocation(locator, request, fixture, font.getPSName());
            }
            if (locator.locate(new Font(Font.DIALOG, Font.PLAIN, 12)).isPresent())
                throw new AssertionError("Logical font returned a file");
        }

        private static void assertLocation(JavaFontFileLocator locator, Font font, Path expected, String name)
                throws Exception {
            LocatedFont face = locator.locate(font).orElseThrow(() -> new AssertionError(font));
            if (!Files.isSameFile(face.path, expected) || !name.equals(face.postScriptName))
                throw new AssertionError(face.path + " " + face.postScriptName);
        }

        private static Font composite(Font font) throws Exception {
            Method getFont2D = Class.forName("sun.font.FontUtilities").getMethod("getFont2D", Font.class);
            Object compositeFace = compositeWithPrimaryFace(getFont2D.invoke(null, font));
            Font request = new FontUIResource(font);
            Object handle = compositeFace.getClass().getField("handle").get(compositeFace);
            Class<?> access = Class.forName("sun.font.FontAccess");
            access.getMethod("setFont2D", Font.class, handle.getClass())
                    .invoke(access.getMethod("getFontAccess").invoke(null), request, handle);
            if (getFont2D.invoke(null, request) != compositeFace)
                throw new AssertionError("Swing request did not retain the composite face");
            if (font.getPSName().equals(request.getPSName()))
                throw new AssertionError("Expected a distinct composite name for " + font);
            return request;
        }

        private static Object compositeWithPrimaryFace(Object primaryFace) throws ReflectiveOperationException {
            Object slots = Array.newInstance(Class.forName("sun.font.PhysicalFont"), 1);
            Array.set(slots, 0, primaryFace);
            Constructor<?> constructor = Class.forName("sun.font.CompositeFont").getDeclaredConstructor(slots.getClass());
            constructor.setAccessible(true);
            return constructor.newInstance(slots);
        }
    }

    @Test
    public void treatsUnavailableInternalsAndNonPathsAsMisses() throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(DynamicSvgTestMap.gentiumBytes()));
        for (String name : new String[]{null, "-x11-helvetica", "relative.ttf", "bad\0path",
                temporary.getRoot().toString(), new File(temporary.getRoot(), "missing.ttf").toString()}) {
            JavaFontFileLocator locator = new JavaFontFileLocator(f ->
                    name == null ? null : new LocatedFont(Paths.get(name), f.getPSName()));
            assertThat(locator.locate(font)).isEmpty();
        }
        Path file = temporary.newFile().toPath();
        assertThat(new JavaFontFileLocator(f -> new LocatedFont(file, "")).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new NoSuchFieldException(); }).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new NoClassDefFoundError(); }).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new SecurityException(); }).locate(font)).isEmpty();
    }

    @Test
    public void keepsPhysicalLookupAfterACompositeMiss() throws Exception {
        Path file = Files.write(temporary.newFile("gentium.ttf").toPath(), DynamicSvgTestMap.gentiumBytes());
        Font original = Font.createFont(Font.TRUETYPE_FONT, file.toFile());
        Font wrapper = original.deriveFont(18f);
        JavaFontFileLocator locator = new JavaFontFileLocator(request -> {
            if (request == wrapper)
                throw new NoSuchMethodException("getSlotFont");
            return new LocatedFont(file, original.getPSName());
        });

        assertThat(locator.locate(wrapper)).isEmpty();
        assertThat(locator.locate(original).get().path).isEqualTo(file);
    }
}
