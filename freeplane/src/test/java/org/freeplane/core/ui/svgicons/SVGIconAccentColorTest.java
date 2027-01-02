package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.configureIconProperties;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class SVGIconAccentColorTest {
    private Controller previousController;

    @Before
    public void configureResources() {
        previousController = Controller.getCurrentController();
        final Controller controller = mock(Controller.class);
        final ResourceController resources = mock(ResourceController.class);
        configureIconProperties(resources);
        when(controller.getResourceController()).thenReturn(resources);
        Controller.setCurrentController(controller);
    }

    @After
    public void restoreController() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void preservesColorsWithoutAReplacement() {
        Color original = new Color(0x80f01234, true);

        assertThat(FreeplaneIconFactory.resolveSVGAccentColor(original)).isSameAs(original);
    }
}
