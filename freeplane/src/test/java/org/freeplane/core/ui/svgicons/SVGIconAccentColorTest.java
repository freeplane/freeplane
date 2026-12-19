package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.configureIconProperties;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.renderTabIcon;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.withLookAndFeel;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;

import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

public class SVGIconAccentColorTest {
    private static final Color ACCENT = new Color(0x0071bc);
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
    public void resolvesTheSameColorAsSvgRendering() throws Exception {
        withLookAndFeel(new FlatLightLaf(), () ->
            assertAccentMatchesFormatTabDot(UIManager.getColor("TabbedPane.underlineColor")));

        withLookAndFeel(new MetalLookAndFeel(), () -> {
            UIManager.getLookAndFeelDefaults().put("Panel.background", Color.WHITE);
            assertAccentMatchesFormatTabDot(new Color(0x3c83c5));
        });

        withLookAndFeel(new MetalLookAndFeel(), () -> {
            UIManager.getLookAndFeelDefaults().put("Panel.background", Color.BLACK);
            assertAccentMatchesFormatTabDot(new Color(0x4c87c8));
        });
    }

    @Test
    public void preservesColorsWithoutAReplacement() throws Exception {
        withLookAndFeel(new FlatLightLaf(), () -> {
            final Color original = new Color(0x80f01234, true);

            assertThat(FreeplaneIconFactory.resolveSVGAccentColor(original)).isSameAs(original);
        });
    }

    private static void assertAccentMatchesFormatTabDot(Color expected) {
        final Color resolved = FreeplaneIconFactory.resolveSVGAccentColor(ACCENT);
        final BufferedImage icon = renderTabIcon("formatTab.svg", 36);
        final Color dot = new Color(icon.getRGB(10, 11), true);

        assertThat(dot).isEqualTo(expected);
        assertThat(resolved).isEqualTo(dot);
    }
}
