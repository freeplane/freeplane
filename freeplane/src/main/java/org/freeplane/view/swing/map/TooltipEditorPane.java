package org.freeplane.view.swing.map;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import javax.swing.JEditorPane;

class TooltipEditorPane extends JEditorPane {
	private static final long serialVersionUID = 1L;

	@Override
	protected void paintComponent(Graphics g) {
		final Rectangle clip = g.getClipBounds();
		if (clip == null || clip.isEmpty() || !(g instanceof Graphics2D)) {
			super.paintComponent(g);
			return;
		}
		final Graphics2D graphics = (Graphics2D) g;
		final AffineTransform transform = graphics.getTransform();
		final double scaleX = Math.max(1, Math.hypot(transform.getScaleX(), transform.getShearY()));
		final double scaleY = Math.max(1, Math.hypot(transform.getScaleY(), transform.getShearX()));
		final BufferedImage buffer = new BufferedImage((int) Math.ceil(clip.width * scaleX),
		    (int) Math.ceil(clip.height * scaleY), BufferedImage.TYPE_INT_RGB);
		final Graphics2D bufferGraphics = buffer.createGraphics();
		try {
			bufferGraphics.setRenderingHints(graphics.getRenderingHints());
			bufferGraphics.scale(scaleX, scaleY);
			bufferGraphics.translate(-clip.x, -clip.y);
			bufferGraphics.setClip(0, 0, getWidth(), getHeight());
			super.paintComponent(bufferGraphics);
		}
		finally {
			bufferGraphics.dispose();
		}
		final AffineTransform bufferToComponent = new AffineTransform();
		bufferToComponent.translate(clip.x, clip.y);
		bufferToComponent.scale(1 / scaleX, 1 / scaleY);
		graphics.drawImage(buffer, bufferToComponent, null);
	}
}
