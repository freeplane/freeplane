package org.freeplane.view.swing.map;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.swing.JEditorPane;
import javax.swing.SizeRequirements;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.text.Element;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.ImageView;
import javax.swing.text.html.ParagraphView;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TooltipContentLayoutTest {
	private static final int POPUP_WIDTH = 1000;
	private static final int VIEWPORT_WIDTH = POPUP_WIDTH - 10;
	private static final int HEIGHT = 300;
	private static final int BLUE = 0x0000ff;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static class SynchronousImagesKit extends HTMLEditorKit {
		private static final long serialVersionUID = 1L;
		private final ViewFactory factory = new HTMLFactory() {
			@Override
			public View create(Element element) {
				final View view = super.create(element);
				if (view instanceof ImageView)
					((ImageView) view).setLoadsSynchronously(true);
				if (view instanceof ParagraphView)
					return new ParagraphView(element) {
						@Override
						protected SizeRequirements calculateMinorAxisRequirements(int axis, SizeRequirements r) {
							if (r == null)
								r = new SizeRequirements();
							final float pref = layoutPool.getPreferredSpan(axis);
							final float min = layoutPool.getMinimumSpan(axis);
							r.minimum = (int) min;
							r.preferred = Math.max(r.minimum, (int) pref);
							r.maximum = Integer.MAX_VALUE;
							r.alignment = 0.5f;
							return r;
						}
					};
				return view;
			}
		};

		@Override
		public ViewFactory getViewFactory() {
			return factory;
		}
	}

	@Test
	public void showsTheRightPartOfAnImageWiderThanTheTooltip() throws IOException {
		final int imageWidth = 2400;
		final int blueStart = imageWidth / 2;
		final BufferedImage painted = paintScrolledToTheRight(tipShowingImage(imageWidth, blueStart, false));
		assertTrue(countColor(painted, BLUE, HEIGHT / 4) > VIEWPORT_WIDTH - 100);
	}

	@Test
	public void showsTheRightPartOfAnImageInsideABlockNarrowerThanTheImage() throws IOException {
		final int imageWidth = 2400;
		final int blueStart = imageWidth / 2;
		final BufferedImage painted = paintScrolledToTheRight(tipShowingImage(imageWidth, blueStart, true));
		assertTrue(countColor(painted, BLUE, HEIGHT / 4) > VIEWPORT_WIDTH - 100);
	}

	@Test
	public void sizesTheContentToTheWidestImage() throws IOException {
		final JEditorPane tip = tipShowingImage(2400, 1200, false);
		final TooltipContentLayout.Result result = TooltipContentLayout.fit(tip, VIEWPORT_WIDTH, true);
		assertTrue(result.size.width >= 2400);
	}

	@Test
	public void keepsTheTextWidthWhenTheContentFits() throws IOException {
		final JEditorPane tip = tipShowingImage(500, 250, false);
		final TooltipContentLayout.Result result = TooltipContentLayout.fit(tip, VIEWPORT_WIDTH, true);
		assertTrue(result.size.width < VIEWPORT_WIDTH);
	}

	private BufferedImage paintScrolledToTheRight(JEditorPane tip) throws IOException {
		final TooltipContentPane content = new TooltipContentPane(tip);
		final JScrollPane scrollPane = new JScrollPane(content);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
		final TooltipContentLayout.Result result = TooltipContentLayout.fit(tip, VIEWPORT_WIDTH - 8, true);
		tip.setPreferredSize(result.size);
		content.setContentSize(result.size);
		scrollPane.setSize(POPUP_WIDTH, HEIGHT);
		final JViewport viewport = scrollPane.getViewport();
		scrollPane.doLayout();
		viewport.doLayout();
		content.doLayout();
		final int rightEnd = Math.max(0, result.size.width - viewport.getWidth());
		viewport.setViewPosition(new Point(rightEnd, 0));
		scrollPane.doLayout();
		viewport.doLayout();
		content.doLayout();
		viewport.setViewPosition(new Point(rightEnd, 0));
		final BufferedImage image = new BufferedImage(POPUP_WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, POPUP_WIDTH, HEIGHT);
		scrollPane.paint(graphics);
		graphics.dispose();
		return image;
	}

	private JEditorPane tipShowingImage(int imageWidth, int blueStart, boolean inFixedWidthBlock) throws IOException {
		final BufferedImage image = new BufferedImage(imageWidth, 200, BufferedImage.TYPE_INT_RGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.RED);
		graphics.fillRect(0, 0, imageWidth, 200);
		graphics.setColor(Color.BLUE);
		graphics.fillRect(blueStart, 0, imageWidth - blueStart, 200);
		graphics.dispose();
		final File file = folder.newFile();
		ImageIO.write(image, "png", file);
		final JEditorPane tip = new TooltipEditorPane();
		tip.setContentType("text/html");
		tip.setEditorKit(new SynchronousImagesKit());
		tip.setEditable(false);
		final String imageTag = "<img src=\"" + file.toURI() + "\">";
		final String content = inFixedWidthBlock ? "<div style=\"width: 400px;\"><p>" + imageTag + "</p></div>" : imageTag;
		tip.setText("<html><body>" + content + "</body></html>");
		((HTMLDocument) tip.getDocument()).setBase(file.getParentFile().toURI().toURL());
		return tip;
	}

	private static int countColor(BufferedImage image, int rgb, int y) {
		int count = 0;
		for (int x = 0; x < image.getWidth(); x++)
			if ((image.getRGB(x, y) & 0xffffff) == rgb)
				count++;
		return count;
	}
}
