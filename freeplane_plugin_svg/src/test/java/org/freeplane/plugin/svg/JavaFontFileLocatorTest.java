// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Font;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class JavaFontFileLocatorTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void locatesTheFileUsedToCreateTheFont() throws Exception {
        Path font = Files.write(temporary.newFile("gentium.ttf").toPath(), DynamicSvgTestMap.gentiumBytes());
        assertLookup(font, true);
        if (Double.parseDouble(System.getProperty("java.specification.version")) >= 17)
            assertLookup(font, false);
    }

    private void assertLookup(Path font, boolean open) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString());
        if (open && !System.getProperty("java.specification.version").equals("1.8"))
            command.add("--add-opens=java.desktop/sun.font=ALL-UNNAMED");
        command.add("-cp");
        command.add(classes(Probe.class) + File.pathSeparator + classes(JavaFontFileLocator.class));
        command.add(Probe.class.getName());
        command.add(font.toString());
        command.add(Boolean.toString(open));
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
            Optional<Path> file = locator.locate(font);
            if (Boolean.parseBoolean(args[1]) ? !Files.isSameFile(file.get(), fixture) : file.isPresent())
                throw new AssertionError(file);
            if (locator.locate(new Font(Font.DIALOG, Font.PLAIN, 12)).isPresent())
                throw new AssertionError("Composite font returned a file");
        }
    }

    @Test
    public void treatsUnavailableInternalsAndNonPathsAsMisses() {
        Font font = new Font(Font.DIALOG, Font.PLAIN, 12);
        for (String name : new String[]{null, "-x11-helvetica", "relative.ttf", "bad\0path",
                temporary.getRoot().toString(), new File(temporary.getRoot(), "missing.ttf").toString()})
            assertThat(new JavaFontFileLocator(f -> name).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new NoSuchFieldException(); }).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new NoClassDefFoundError(); }).locate(font)).isEmpty();
        assertThat(new JavaFontFileLocator(f -> { throw new SecurityException(); }).locate(font)).isEmpty();
    }
}
