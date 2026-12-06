/*
 * SimplyHTML, a word processor based on Java, HTML and CSS
 * Copyright (C) 2002 Ulrich Hilger
 * Copyright (C) 2006 Karsten Pawlik
 * Copyright (C) 2006 Dimitri Polivaev
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.
 */
package org.freeplane.main.application;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsDevice.WindowTranslucency;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.io.InputStream;
import java.net.URL;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JWindow;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.util.FreeplaneVersion;

public class FreeplaneSplashModern extends JWindow {
	/**
	 *
	 */
	private static final long serialVersionUID = 1L;
	private static final String FREEPLANE_SPLASH_PNG = "/images/Freeplane_splash.png";
	private Font versionTextFont = null;

	public FreeplaneSplashModern(final JFrame frame) {
		super(frame);
		splashResource = ResourceController.getResourceController().getResource(FREEPLANE_SPLASH_PNG);
		splashImage = new ImageIcon(splashResource);
		GraphicsConfiguration gc = getGraphicsConfiguration();
        GraphicsDevice gd = gc.getDevice();
        int alpha = gd.isWindowTranslucencySupported(WindowTranslucency.PERPIXEL_TRANSLUCENT) ? 0 : 255;
		setBackground(new Color(40, 75, 144, alpha));
		final Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
		final Dimension labelSize = new Dimension(splashImage.getIconWidth(), splashImage.getIconHeight());
		setLocation(screenSize.width / 2 - (labelSize.width / 2), screenSize.height / 2 - (labelSize.height / 2));
		setSize(labelSize);
	}

	private void createVersionTextFont() {
		if(versionTextFont != null){
			return;
		}
		try (InputStream fontInputStream= ResourceController.getResourceController()
		        .getResource("/fonts/gentium-subset.ttf").openStream()){
			versionTextFont = Font.createFont(Font.TRUETYPE_FONT, fontInputStream);
		}
		catch (final Exception e) {
			versionTextFont = new Font("Arial", Font.PLAIN, 12);
		}
    }

	private final ImageIcon splashImage;
	private final URL splashResource;

	@Override
	public void paint(final Graphics g) {
		final Graphics2D g2 = (Graphics2D) g;
		paintSplashImage(this, g2, splashImage);
		final String splashResourceType = splashResource.getProtocol();
		final String classResourceType = getClass().getResource(FreeplaneSplashModern.class.getSimpleName() + ".class").getProtocol();
		if(! splashResourceType.equals(classResourceType))
			return;
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		final FreeplaneVersion version = FreeplaneVersion.getVersion();
		g2.setColor(Color.WHITE);
		createVersionTextFont();
		final float versionFontSize= 20;
		final Font numberFont = versionTextFont.deriveFont(versionFontSize);
		final String number = version.numberToString();
		final String status = getStatusText(version, numberFont);
		final Font statusFont = displayableFont(numberFont, status);
		final String separator = status.isEmpty() ? "" : " ";
		final int numberWidth = g2.getFontMetrics(numberFont).stringWidth(number + separator);
		final int statusWidth = g2.getFontMetrics(statusFont).stringWidth(status);
		int distanceToRightEdge = 48;
		final int xCoordinate = splashImage.getIconWidth() - numberWidth - statusWidth - distanceToRightEdge;
		final int yCoordinate = 28;
		g2.setFont(numberFont);
		g2.drawString(number + separator, xCoordinate, yCoordinate);
		g2.setFont(statusFont);
		g2.drawString(status, xCoordinate + numberWidth, yCoordinate);
	}

	static void paintSplashImage(Component component, Graphics2D graphics, ImageIcon image) {
		Graphics2D imageGraphics = (Graphics2D) graphics.create();
		try {
			imageGraphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			image.paintIcon(component, imageGraphics, 0, 0);
		} finally {
			imageGraphics.dispose();
		}
	}

	private Font displayableFont(final Font preferredFont, final String text) {
		if(preferredFont.canDisplayUpTo(text) == -1)
			return preferredFont;
		return new Font(Font.SERIF, Font.PLAIN, preferredFont.getSize());
	}

	private String getStatusText(final FreeplaneVersion version, final Font font) {
		final String status = version.getType();
		final String lowerCaseStatus = status.toLowerCase();
		return font.canDisplayUpTo(lowerCaseStatus) == -1 ? lowerCaseStatus : status;
	}

	@Override
	public void setVisible(final boolean b) {
		super.setVisible(b);
		if (b) {
			paintImmediately();
		}
	}

	public void paintImmediately() {
	    ((JComponent) getRootPane()).paintImmediately(0, 0, getWidth(), getHeight());
    }
}
