package org.freeplane.features.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.util.Properties;

import javax.swing.UIManager;

import org.freeplane.core.resources.ResourceController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class FrameControllerTitleBarTest {
    private static final String FLAT_TITLE_BAR = "TitlePane.useWindowDecorations";
    private Object previousFlatTitleBar;

    @Before
    public void rememberTitleBar() {
        previousFlatTitleBar = UIManager.get(FLAT_TITLE_BAR);
    }

    @After
    public void restoreTitleBar() {
        UIManager.put(FLAT_TITLE_BAR, previousFlatTitleBar);
    }

    @Test
    public void keepsFlatLafTitleBarByDefault() throws Exception {
        Properties defaults = new Properties();
        try (InputStream input = getClass().getResourceAsStream("/freeplane.properties")) {
            defaults.load(input);
        }
        String shippedDefault = defaults.getProperty(FrameController.USES_SYSTEM_TITLE_BAR_PROPERTY);
        assertThat(shippedDefault).isEqualTo("false");

        configureTitleBar(Boolean.parseBoolean(shippedDefault));

        assertThat(UIManager.get(FLAT_TITLE_BAR)).isEqualTo(true);
    }

    @Test
    public void usesSystemTitleBarWhenSelected() {
        configureTitleBar(true);

        assertThat(UIManager.get(FLAT_TITLE_BAR)).isEqualTo(false);
    }

    @Test
    public void restoresFlatLafTitleBarWhenCleared() {
        FrameController.setUsesSystemTitleBar(true);
        assertThat(UIManager.get(FLAT_TITLE_BAR)).isEqualTo(false);

        FrameController.setUsesSystemTitleBar(false);
        assertThat(UIManager.get(FLAT_TITLE_BAR)).isEqualTo(true);
    }

    private void configureTitleBar(boolean usesSystemTitleBar) {
        ResourceController resources = mock(ResourceController.class);
        when(resources.getBooleanProperty(FrameController.USES_SYSTEM_TITLE_BAR_PROPERTY)).thenReturn(usesSystemTitleBar);
        try (MockedStatic<ResourceController> current = mockStatic(ResourceController.class)) {
            current.when(ResourceController::getResourceController).thenReturn(resources);
            FrameController.configureFlatTitleBar();
        }
    }
}
