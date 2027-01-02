package org.freeplane.core.ui.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

import org.freeplane.core.resources.ResourceController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class UIToolsDisplayScaleTest {
    private static final String NATIVE_DPI_SCALING = "org.freeplane.windows.nativeDpiScaling";
    private static final String MONITOR_SIZE_VISIBILITY = "monitor_size_inches.hide";
    private static final float POINT_TO_LOGICAL_PIXEL = 96f / 72f;
    private static final float ROUNDING_TOLERANCE = 0.00001f;

    private String previousNativeDpiScaling;

    @Before
    public void saveStartupProperty() throws ClassNotFoundException {
        previousNativeDpiScaling = System.getProperty(NATIVE_DPI_SCALING);
        // Keep UITools and LengthUnit's one-time initialization out of the simulated startup paths.
        Class.forName(UITools.class.getName());
    }

    @After
    public void restoreStartupProperty() {
        if (previousNativeDpiScaling == null) {
            System.clearProperty(NATIVE_DPI_SCALING);
        } else {
            System.setProperty(NATIVE_DPI_SCALING, previousNativeDpiScaling);
        }
    }

    @Test
    public void scalesFontsWithTheApplicationFactor() {
        Font original = new Font(Font.SANS_SERIF, Font.PLAIN, 12).deriveFont(12.5f);
        UIScaler other = new UIScaler(UITools.FONT_SCALE_FACTOR + 1f);
        Font scaled = other.scale(original);

        assertThat(UITools.scale(original).getSize2D()).isEqualTo(12.5f * UITools.FONT_SCALE_FACTOR)
                .isNotEqualTo(scaled.getSize2D());
    }

    @Test
    public void scalesOnlyDashesWithTheApplicationFactor() {
        BasicStroke stroke = UITools.createStroke(2.5f, new int[] {7, 3}, BasicStroke.JOIN_MITER);

        assertThat(stroke.getLineWidth()).isEqualTo(2.5f);
        assertThat(stroke.getDashArray()).containsExactly(7 * UITools.FONT_SCALE_FACTOR, 3 * UITools.FONT_SCALE_FACTOR);
    }

    @Test
    public void usesDisplayScaleWithoutMonitorDpiOnTheNativeWindowsPath() {
        System.setProperty(NATIVE_DPI_SCALING, "true");
        ResourceController resources = mock(ResourceController.class);
        when(resources.getIntProperty("display_scale")).thenReturn(100, 125);
        try (MockedStatic<ResourceController> current = mockStatic(ResourceController.class);
                MockedStatic<GraphicsEnvironment> graphics = mockStatic(GraphicsEnvironment.class)) {
            current.when(ResourceController::getResourceController).thenReturn(resources);

            assertThat(UITools.getScaleFactor(resources)).isCloseTo(POINT_TO_LOGICAL_PIXEL, within(ROUNDING_TOLERANCE));
            assertThat(UITools.getScaleFactor(resources)).isCloseTo(POINT_TO_LOGICAL_PIXEL * 1.25f, within(ROUNDING_TOLERANCE));

            graphics.verifyNoInteractions();
            verify(resources, times(2)).getIntProperty("display_scale");
            verify(resources, times(2)).setDefaultProperty(MONITOR_SIZE_VISIBILITY, "true");
            verify(resources, times(2)).getBooleanProperty(MONITOR_SIZE_VISIBILITY);
            verifyNoMoreInteractions(resources);
        }
    }

    @Test
    public void keepsMonitorSizeHiddenByDefaultOnWindowsJava21() {
        System.setProperty(NATIVE_DPI_SCALING, "true");
        ResourceController resources = mock(ResourceController.class);
        when(resources.getIntProperty("display_scale")).thenReturn(100);
        when(resources.getBooleanProperty(MONITOR_SIZE_VISIBILITY)).thenReturn(false);
        try (MockedStatic<ResourceController> current = mockStatic(ResourceController.class)) {
            current.when(ResourceController::getResourceController).thenReturn(resources);

            assertThat(UITools.getScaleFactor(resources)).isCloseTo(POINT_TO_LOGICAL_PIXEL, within(ROUNDING_TOLERANCE));

            verify(resources).setDefaultProperty(MONITOR_SIZE_VISIBILITY, "true");
            verify(resources).getBooleanProperty(MONITOR_SIZE_VISIBILITY);
            verify(resources).getIntProperty("display_scale");
            verifyNoMoreInteractions(resources);
        }
    }

    @Test
    public void usesStartupMonitorDpiWithoutTheNativeWindowsPath() {
        System.clearProperty(NATIVE_DPI_SCALING);
        ResourceController resources = mock(ResourceController.class);
        when(resources.getIntProperty("display_scale")).thenReturn(125);
        when(resources.getDoubleProperty("monitor_size_inches", 0)).thenReturn(10d);
        when(resources.getBooleanProperty(MONITOR_SIZE_VISIBILITY)).thenReturn(false);

        GraphicsEnvironment environment = mock(GraphicsEnvironment.class);
        GraphicsDevice device = mock(GraphicsDevice.class);
        GraphicsConfiguration configuration = mock(GraphicsConfiguration.class);
        when(environment.getScreenDevices()).thenReturn(new GraphicsDevice[] {device});
        when(device.getConfigurations()).thenReturn(new GraphicsConfiguration[] {configuration});
        when(configuration.getBounds()).thenReturn(new Rectangle(0, 0, 1200, 900));

        try (MockedStatic<ResourceController> current = mockStatic(ResourceController.class);
                MockedStatic<GraphicsEnvironment> graphics = mockStatic(GraphicsEnvironment.class)) {
            current.when(ResourceController::getResourceController).thenReturn(resources);
            graphics.when(GraphicsEnvironment::getLocalGraphicsEnvironment).thenReturn(environment);

            assertThat(UITools.getScaleFactor(resources)).isCloseTo(150f / 72f * 1.25f, within(ROUNDING_TOLERANCE));

            verify(resources).setProperty("user_defined_screen_resolution", 150);
        }
    }
}
