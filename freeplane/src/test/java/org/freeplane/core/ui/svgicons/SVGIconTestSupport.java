package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.when;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Properties;

import javax.swing.Icon;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.util.Compat;

import com.kitfox.svg.SVGCache;

public final class SVGIconTestSupport {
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
        when(resources.getProperty(startsWith("uiColorReplacementsFor"), nullable(String.class))).thenAnswer(
            call -> properties.getProperty(call.getArgument(0), call.getArgument(1)));
        when(resources.getProperty(startsWith("uiColorReplacementsFor"))).thenAnswer(call -> properties.getProperty(call.getArgument(0)));
        when(resources.getBooleanProperty("antialias_svg")).thenReturn(Boolean.parseBoolean(properties.getProperty("antialias_svg")));
        when(resources.getLengthQuantityProperty("toolbar_icon_height"))
            .thenReturn(Quantity.fromString(properties.getProperty("toolbar_icon_height"), LengthUnit.px));
    }

    static BufferedImage renderTabIcon(String fileName, int tabSize) {
        final URL resource = tabIconUrl(fileName);
        final URI document = SVGCache.getSVGUniverse().getStreamBuiltURI(resource.getPath() + "?" + resource.getQuery());
        final BufferedImage image = new BufferedImage(tabSize, tabSize, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            SVGCache.getSVGUniverse().removeDocument(document);
            final Icon icon = FreeplaneIconFactory.createSVGIcon(resource, tabSize);
            assertThat(icon.getIconWidth()).isEqualTo(tabSize);
            assertThat(icon.getIconHeight()).isEqualTo(tabSize);
            icon.paintIcon(null, graphics, 0, 0);
        }
        finally {
            graphics.dispose();
            SVGCache.getSVGUniverse().removeDocument(document);
        }
        return image;
    }

    private static URL tabIconUrl(String fileName) {
        final URL icon = SVGIconTestSupport.class.getResource("/images/panelTabs/" + fileName);
        assertThat(icon).isNotNull();
        try {
            return new URL(icon.toExternalForm() + ResourceController.USE_ACCENT_COLOR_QUERY);
        }
        catch (MalformedURLException exception) {
            throw new AssertionError(exception);
        }
    }
}
