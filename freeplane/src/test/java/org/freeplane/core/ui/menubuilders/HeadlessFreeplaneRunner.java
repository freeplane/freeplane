package org.freeplane.core.ui.menubuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import java.awt.Font;
import java.awt.Window;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.freeplane.core.util.Compat;
import org.freeplane.core.util.logging.internal.LogInitializer;
import org.freeplane.features.filter.FilterController;
import org.freeplane.features.mode.Controller;
import org.freeplane.main.application.CommandLineParser;
import org.freeplane.main.headlessmode.FreeplaneHeadlessStarter;
import org.mockito.MockedStatic;

class HeadlessFreeplaneRunner implements AutoCloseable {
    private static final String LIBRARY_DIRECTORY = "org.freeplane.core.dir.lib";

    private final Controller previousController = Controller.getCurrentController();
    private final String libraryDirectory = System.getProperty(LIBRARY_DIRECTORY);
    private final Locale locale = Locale.getDefault();
    private final Locale displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
    private final Locale formatLocale = Locale.getDefault(Locale.Category.FORMAT);
    private final PrintStream out = System.out;
    private final PrintStream err = System.err;
    private final Handler[] logHandlers = Logger.getLogger("").getHandlers();
    private final Thread.UncaughtExceptionHandler exceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
    private final ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
    private final LookAndFeel lookAndFeel = UIManager.getLookAndFeel();
    private final Font editorFont = UIManager.getFont("EditorPane.font");
    private final Set<PropertyChangeListener> listeners = freeplaneListeners();
    private final Set<Window> windows = displayableWindows();
    private final AtomicInteger switches = new AtomicInteger();
    private FreeplaneHeadlessStarter starter;

    private final File userDirectory;

    HeadlessFreeplaneRunner(File userDirectory) {
        this.userDirectory = userDirectory;
    }

    private MockedStatic<Compat> desktopEnvironment() {
        return mockStatic(Compat.class, call -> {
            switch (call.getMethod().getName()) {
                case "getApplicationUserDirectoryExcludingVersion":
                    return userDirectory.getAbsolutePath();
                case "isApplet":
                    return false;
                default:
                    return call.callRealMethod();
            }
        });
    }

    void onEventThread(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (MockedStatic<Compat> environment = desktopEnvironment()) {
                action.run();
            }
        });
    }

    void start() throws Exception {
        PropertyChangeListener observer = event -> {
            if ("lookAndFeel".equals(event.getPropertyName()))
                switches.incrementAndGet();
        };
        UIManager.addPropertyChangeListener(observer);
        try (MockedStatic<LogInitializer> logging = mockStatic(LogInitializer.class);
                MockedStatic<Compat> environment = desktopEnvironment()) {
            Set<PropertyChangeListener> observedListeners = freeplaneListeners();
            if (libraryDirectory == null)
                System.setProperty(LIBRARY_DIRECTORY, "/lib/");
            starter = new FreeplaneHeadlessStarter(CommandLineParser.parse());
            Controller controller = starter.createController();
            starter.createModeControllers(controller);
            FilterController.getController(controller).loadDefaultConditions();
            starter.createFrame();
            SwingUtilities.invokeAndWait(() -> {
                assertThat(switches.get()).as("look and feel changes").isZero();
                assertThat(UIManager.getLookAndFeel()).isSameAs(lookAndFeel);
                assertThat(UIManager.getFont("EditorPane.font")).isEqualTo(editorFont);
                assertThat(freeplaneListeners()).isEqualTo(observedListeners);
            });
        }
        finally {
            UIManager.removePropertyChangeListener(observer);
        }
    }

    private Set<PropertyChangeListener> freeplaneListeners() {
        return Arrays.stream(UIManager.getPropertyChangeListeners())
                .filter(listener -> listener.getClass().getName().startsWith("org.freeplane."))
                .collect(Collectors.toSet());
    }

    private Set<Window> displayableWindows() {
        return Arrays.stream(Window.getWindows()).filter(Window::isDisplayable).collect(Collectors.toSet());
    }

    @Override
    public void close() throws Exception {
        try {
            if (starter != null)
                starter.stop();
            SwingUtilities.invokeAndWait(() -> {
                displayableWindows().stream().filter(window -> !windows.contains(window)).forEach(Window::dispose);
            });
        }
        finally {
            Controller.setCurrentController(previousController);
            if (libraryDirectory == null)
                System.clearProperty(LIBRARY_DIRECTORY);
            else
                System.setProperty(LIBRARY_DIRECTORY, libraryDirectory);
            Locale.setDefault(locale);
            Locale.setDefault(Locale.Category.DISPLAY, displayLocale);
            Locale.setDefault(Locale.Category.FORMAT, formatLocale);
            Thread.currentThread().setContextClassLoader(contextLoader);
        }
        SwingUtilities.invokeAndWait(() -> {
            assertThat(displayableWindows()).isEqualTo(windows);
            assertThat(freeplaneListeners()).isEqualTo(listeners);
        });
        assertThat(Controller.getCurrentController()).isSameAs(previousController);
        assertThat(System.getProperty(LIBRARY_DIRECTORY)).isEqualTo(libraryDirectory);
        assertThat(Locale.getDefault()).isEqualTo(locale);
        assertThat(System.out).isSameAs(out);
        assertThat(System.err).isSameAs(err);
        assertThat(Logger.getLogger("").getHandlers()).containsExactly(logHandlers);
        assertThat(Thread.getDefaultUncaughtExceptionHandler()).isSameAs(exceptionHandler);
        assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(contextLoader);
    }
}
