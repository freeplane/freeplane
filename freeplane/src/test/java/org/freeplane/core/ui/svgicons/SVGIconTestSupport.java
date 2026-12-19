package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.when;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Properties;

import javax.swing.Icon;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.util.Compat;

import com.kitfox.svg.SVGCache;

public final class SVGIconTestSupport {
    private static final String STYLES_TAB_ICON = "/images/panelTabs/stylesTab.svg";

    private SVGIconTestSupport() {}

    public static void configureIconProperties(ResourceController resources) {
        Compat.setIsApplet(false);
        final Properties properties = new Properties();
        try (InputStream input = SVGIconTestSupport.class.getResourceAsStream("/freeplane.properties")) {
            assertThat(input).isNotNull();
            properties.load(input);
        }
        catch (IOException e) {
            throw new AssertionError(e);
        }
        // FrameController's Look and Feel listener also reads these resources in the full suite.
        when(resources.getProperties()).thenReturn(new Properties());
        when(resources.getIntProperty(eq("menuItemFontSize"), anyInt())).thenAnswer(call -> call.getArgument(1));
        when(resources.getProperty(startsWith("uiColorReplacementsFor"), nullable(String.class))).thenAnswer(
            call -> properties.getProperty(call.getArgument(0), call.getArgument(1)));
        when(resources.getProperty(startsWith("uiColorReplacementsFor"))).thenAnswer(call -> properties.getProperty(call.getArgument(0)));
        when(resources.getBooleanProperty("antialias_svg")).thenReturn(Boolean.parseBoolean(properties.getProperty("antialias_svg")));
        when(resources.getLengthQuantityProperty("toolbar_icon_height"))
            .thenReturn(Quantity.fromString(properties.getProperty("toolbar_icon_height"), LengthUnit.px));
    }

    public static void withLookAndFeel(LookAndFeel lookAndFeel, Runnable render) throws Exception {
        final LookAndFeel previousLookAndFeel = UIManager.getLookAndFeel();
        final Field replacementCache = SVGIconCreator.class.getDeclaredField("uiColorReplacements");
        replacementCache.setAccessible(true);
        final Object previousReplacements = replacementCache.get(null);
        final URL icon = stylesTabIconUrl();
        final URI document = SVGCache.getSVGUniverse().getStreamBuiltURI(icon.getPath() + "?" + icon.getQuery());
        try {
            UIManager.setLookAndFeel(lookAndFeel);
            replacementCache.set(null, null);
            SVGCache.getSVGUniverse().removeDocument(document);
            render.run();
        }
        finally {
            SVGCache.getSVGUniverse().removeDocument(document);
            replacementCache.set(null, previousReplacements);
            UIManager.setLookAndFeel(previousLookAndFeel);
        }
    }

    public static BufferedImage renderStylesTabIcon(int tabSize) {
        final Icon icon = FreeplaneIconFactory.createSVGIcon(stylesTabIconUrl(), tabSize);
        assertThat(icon.getIconWidth()).isEqualTo(tabSize);
        assertThat(icon.getIconHeight()).isEqualTo(tabSize);
        final BufferedImage image = new BufferedImage(tabSize, tabSize, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            icon.paintIcon(null, graphics, 0, 0);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    private static URL stylesTabIconUrl() {
        final URL icon = SVGIconTestSupport.class.getResource(STYLES_TAB_ICON);
        assertThat(icon).isNotNull();
        try {
            return new URL(icon.toExternalForm() + ResourceController.USE_ACCENT_COLOR_QUERY);
        }
        catch (MalformedURLException exception) {
            throw new AssertionError(exception);
        }
    }
}
