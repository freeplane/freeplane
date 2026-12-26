package org.freeplane.core.ui.menubuilders;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class HeadlessFreeplaneRunnerTest {
    private static final String COMPLETED = "Swing defaults verified after headless startup";

    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void startingFreeplaneLeavesSwingDefaultsUnchanged() throws Exception {
        Path log = folder.newFile().toPath();
        String java = Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString();
        Process process = new ProcessBuilder(java, "-Djava.awt.headless=" + GraphicsEnvironment.isHeadless(),
                "-cp", testClasspath(), getClass().getName())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();

        boolean finished = process.waitFor(60, TimeUnit.SECONDS);
        if (!finished)
            process.destroyForcibly().waitFor();
        String output = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
        assertThat(finished).as("Headless startup timed out: %s", output).isTrue();
        assertThat(process.exitValue()).as("Headless startup: %s", output).isZero();
        assertThat(output).contains(COMPLETED);
    }

    private String testClasspath() throws Exception {
        Set<String> entries = new LinkedHashSet<>();
        for (ClassLoader loader = getClass().getClassLoader(); loader != null; loader = loader.getParent())
            if (loader instanceof URLClassLoader)
                for (URL url : ((URLClassLoader) loader).getURLs())
                    if ("file".equals(url.getProtocol()))
                        entries.add(Paths.get(url.toURI()).toString());
        entries.add(System.getProperty("java.class.path"));
        return String.join(File.pathSeparator, entries);
    }

    public static void main(String[] args) {
        try {
            verifyHeadlessStartup();
            System.out.println(COMPLETED);
        }
        catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void verifyHeadlessStartup() throws Exception {
        LookAndFeel original = UIManager.getLookAndFeel();
        Font editorFont = UIManager.getFont("EditorPane.font");
        AtomicInteger switches = new AtomicInteger();
        PropertyChangeListener observer = event -> {
            if ("lookAndFeel".equals(event.getPropertyName()))
                switches.incrementAndGet();
        };
        UIManager.addPropertyChangeListener(observer);
        try {
            Set<PropertyChangeListener> listeners = freeplaneListeners();
            new HeadlessFreeplaneRunner();

            SwingUtilities.invokeAndWait(() -> {
                assertThat(switches.get()).as("look and feel changes").isZero();
                assertThat(UIManager.getLookAndFeel()).isSameAs(original);
                assertThat(UIManager.getFont("EditorPane.font")).isEqualTo(editorFont);
                assertThat(freeplaneListeners()).isEqualTo(listeners);
            });
        }
        finally {
            UIManager.removePropertyChangeListener(observer);
        }
    }

    private static Set<PropertyChangeListener> freeplaneListeners() {
        return Arrays.stream(UIManager.getPropertyChangeListeners())
                .filter(listener -> listener.getClass().getName().startsWith("org.freeplane."))
                .collect(Collectors.toSet());
    }
}
