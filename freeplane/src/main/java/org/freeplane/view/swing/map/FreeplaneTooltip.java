package org.freeplane.view.swing.map;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.Rectangle;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JToolTip;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.mode.Controller;
import org.freeplane.view.swing.features.filepreview.IViewerFactory;
import org.freeplane.view.swing.features.filepreview.ImageRendererFactory;
import org.freeplane.view.swing.features.filepreview.ViewerController;

@SuppressWarnings("serial")
public class FreeplaneTooltip extends JToolTip {
	public static final String TEXT_HTML = "text/html";

    private final String contentType;
    private final boolean honorDisplayProperties;
    private final Supplier<Rectangle> screenBounds;
    private final IntSupplier usableWidth;
    private final float fontScale;
    private URL baseUrl;

    public FreeplaneTooltip(GraphicsConfiguration graphicsConfiguration, String contentType, boolean honorDisplayProperties) {
        this(contentType, honorDisplayProperties, () -> graphicsConfiguration.getBounds(),
                () -> UITools.getScreenBounds(graphicsConfiguration).width, UITools.FONT_SCALE_FACTOR);
    }

    FreeplaneTooltip(String contentType, boolean honorDisplayProperties, Supplier<Rectangle> screenBounds,
            IntSupplier usableWidth, float fontScale) {
        this.contentType = contentType;
        this.honorDisplayProperties = honorDisplayProperties;
        this.screenBounds = screenBounds;
        this.usableWidth = usableWidth;
        this.fontScale = fontScale;
    }

	@Override
    public void setTipText(String tipText) {
		try {
			final URI uri = new URI(tipText);
			final ViewerController viewerController = Controller.getCurrentModeController().getExtension(ViewerController.class);
			if(viewerController != null) {
				final IViewerFactory viewerFactory = viewerController.getViewerFactory();
				if (viewerFactory.accept(uri)) {
					final URI absoluteUri = uri.isAbsolute() ? uri : baseUrl.toURI().resolve(uri);
					if(! absoluteUri.getScheme().equals("file") || new File(absoluteUri).canRead()) {
                        Rectangle bounds = screenBounds.get();
                        final JComponent imageViewer = new ImageRendererFactory().createRenderer(viewerFactory, absoluteUri,
                                tooltipSize(bounds.width - 80, bounds.height));
						imageViewer.setComponentOrientation(getComponentOrientation());
						add(imageViewer);
						return;
					}
				}
			}
		}
		catch (URISyntaxException e) {
			// fall through
		}
		final TextualTooltipRendererFactory tooltipScrollPaneFactory = new TextualTooltipRendererFactory(
				contentType, baseUrl, tipText, getComponent(), getComponentOrientation(),
                tooltipSize(usableWidth.getAsInt(), screenBounds.get().height), honorDisplayProperties, fontScale);
		add(tooltipScrollPaneFactory.getTooltipRenderer());
	}

    private Dimension tooltipSize(int screenWidth, int screenHeight) {
        return new Dimension(Math.min(screenWidth, tooltipLimit("toolTipManager.max_tooltip_width")),
                Math.min(screenHeight - 80, tooltipLimit("toolTipManager.max_tooltip_height")));
    }

    private int tooltipLimit(String propertyName) {
        return Math.max(1, ResourceController.getResourceController().getLengthProperty(propertyName));
    }

	@Override
    public Dimension getPreferredSize() {
	    final Component renderer = getComponent(0);
		return renderer.getPreferredSize();
    }

	@Override
    public void doLayout() {
		final Component renderer = getComponent(0);
		renderer.setSize(getSize());
	    super.doLayout();
    }

	public void setBase(URL url) {
		this.baseUrl = url;
	}

}
