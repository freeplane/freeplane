/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2008 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  This file author is Christian Foltin
 *  It is modified by Dimitry Polivaev in 2008.
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.plugin.svg;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.font.TextHitInfo;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.text.Bidi;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.batik.dom.GenericDOMImplementation;
import org.apache.batik.svggen.DOMGroupManager;
import org.apache.batik.svggen.SVGGeneratorContext;
import org.apache.batik.svggen.SVGGeneratorContext.GraphicContextDefaults;
import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.batik.util.SVGConstants;
import org.freeplane.core.awt.GraphicsHints;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.view.swing.map.MapView;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.freeplane.plugin.svg.SvgExportFonts.Face;

/**
 * @author foltin
 */
abstract class ExportVectorGraphic implements IExportEngine {

    private static class SVGExportGraphics2D extends SVGGraphics2D {
        private static final int GLYPH_IMAGE_TILE_SIZE = 128;
        private final SvgExportText exportText;
        private Element lastTextElement;

        private SVGExportGraphics2D(SVGExportGraphics2D graphics) {
            super(graphics);
            exportText = graphics.exportText;
            if (exportText != null && exportText.embedsFonts())
                trackTextElements();
        }

        private SVGExportGraphics2D(SVGGeneratorContext context, SvgExportText exportText) {
            super(context, false);
            this.exportText = exportText;
            if (exportText != null && exportText.embedsFonts())
                trackTextElements();
        }

        private void trackTextElements() {
            getDOMTreeManager().removeGroupManager(getDOMGroupManager());
            DOMGroupManager manager = new DOMGroupManager(gc, getDOMTreeManager()) {
                @Override
                public void addElement(Element element, short method) {
                    super.addElement(element, method);
                    if (SVGConstants.SVG_TEXT_TAG.equals(element.getLocalName()))
                        lastTextElement = element;
                }
            };
            setDOMGroupManager(manager);
            getDOMTreeManager().addGroupManager(manager);
        }

        @Override
        public Graphics create() {
            return new SVGExportGraphics2D(this);
        }

        @Override
        public void drawString(String text, float x, float y) {
            if (exportText == null || (!exportText.pdf && exportText.embedsFonts() && forcesShapes())) {
                if (!text.isEmpty()) {
                    Font font = getFont();
                    if (hasDecorations(font)) {
                        drawStringWithDecorations(font, text, x, y);
                    } else {
                        withTextMode(() -> super.drawString(text, x, y));
                    }
                } else {
                    withTextMode(() -> super.drawString(text, x, y));
                }
            } else if (!text.isEmpty()) {
                Font font = getFont();
                if ((exportText.pdf && forcesShapes()) || !exportText.canExportAsText(font, text)) {
                    new TextLayout(text, font, getFontRenderContext()).draw(this, x, y);
                } else {
                    drawStringWithDecorations(font, text, x, y);
                }
            }
        }

        private static boolean hasDecorations(Font font) {
            Map<? extends AttributedCharacterIterator.Attribute, ?> attributes = font.getAttributes();
            return attributes.get(TextAttribute.UNDERLINE) != null
                    || attributes.get(TextAttribute.STRIKETHROUGH) != null;
        }

        private void drawStringWithDecorations(Font font, String text, float x, float y) {
            AttributedString attributed = new AttributedString(text);
            copyDecorations(attributed, text.length(), font);
            attributed.addAttribute(TextAttribute.FONT, font);
            drawString(attributed.getIterator(), x, y);
        }

        @Override
        public void drawString(AttributedCharacterIterator text, float x, float y) {
            if (exportText == null || (!exportText.pdf && exportText.embedsFonts() && forcesShapes())) {
                withTextMode(() -> super.drawString(text, x, y));
                return;
            }
            if (text.getBeginIndex() == text.getEndIndex())
                return;
            if (!exportText.embedsFonts() || (exportText.pdf && forcesShapes())) {
                new TextLayout(text, getFontRenderContext()).draw(this, x, y);
                return;
            }
            AttributedString attributed = new AttributedString(text);
            AttributedCharacterIterator runs = attributed.getIterator();
            if (usesUnsupportedAttributes(runs)) {
                new TextLayout(runs, getFontRenderContext()).draw(this, x, y);
                return;
            }
            List<Font> fonts = new ArrayList<>();
            List<Integer> starts = new ArrayList<>();
            StringBuilder characters = new StringBuilder();
            List<Boolean> selectable = new ArrayList<>();
            Map<Integer, SvgSyntheticText> syntheticRuns = new HashMap<>();
            for (int start = runs.getBeginIndex(); start < runs.getEndIndex();) {
                runs.setIndex(start);
                Font font = attributedFont(getFont(), runs.getAttributes());
                fonts.add(font);
                starts.add(start);
                int end = runs.getRunLimit();
                Face face = exportText.face(font);
                int style = face == null ? Font.PLAIN : face.syntheticStyle(font);
                if (style != Font.PLAIN) {
                    Paint foreground = (Paint) runs.getAttribute(TextAttribute.FOREGROUND);
                    if (foreground == null)
                        foreground = (Paint) font.getAttributes().get(TextAttribute.FOREGROUND);
                    syntheticRuns.put(start, new SvgSyntheticText(font, style, foreground == null ? getPaint() : foreground));
                }
                attributed.addAttribute(TextAttribute.FONT, font, start, end);
                for (int i = start; i < end; i++)
                    characters.append(runs.setIndex(i));
                selectable.add(exportText.canExportAsText(font, characters.substring(start, end)));
                start = end;
            }
            char[] chars = characters.toString().toCharArray();
            boolean bidi = Bidi.requiresBidi(chars, 0, chars.length);
            if (syntheticRuns.isEmpty() && !selectable.contains(false) && !(exportText.pdf && bidi)) {
                paintAttributedText(attributed.getIterator(), fonts, x, y);
                return;
            }
            TextLayout layout = new TextLayout(attributed.getIterator(), getFontRenderContext());
            if (!layout.isLeftToRight() || bidi
                    || !syntheticRuns.isEmpty() && !canSeparateRuns(characters.toString(), starts, layout)) {
                layout.draw(this, x, y);
                return;
            }
            for (int i = 0; i < starts.size(); i++) {
                int start = starts.get(i);
                int end = i + 1 < starts.size() ? starts.get(i + 1) : chars.length;
                float runX = x + layout.getCaretInfo(TextHitInfo.leading(start))[0];
                AttributedCharacterIterator run = attributed.getIterator(null, start, end);
                Font font = fonts.get(i);
                SvgSyntheticText synthetic = syntheticRuns.get(start);
                if (!selectable.get(i)) {
                    new TextLayout(run, getFontRenderContext()).draw(this, runX, y);
                } else if (synthetic == null) {
                    paintAttributedText(run, Collections.singletonList(font), runX, y);
                } else {
                    float[] positions = characterPositions(layout, start, end, x);
                    if (positions == null || !synthetic.canPosition(characters.substring(start, end), getFontRenderContext())) {
                        new TextLayout(run, getFontRenderContext()).draw(this, runX, y);
                        continue;
                    }
                    Element element = paintAttributedText(run, Collections.singletonList(font), runX, y);
                    if (element != null)
                        synthetic.apply(element, positions, y);
                }
            }
        }

        private boolean canSeparateRuns(String text, List<Integer> starts, TextLayout layout) {
            if (starts.size() == 1)
                return true;
            BreakIterator boundaries = BreakIterator.getCharacterInstance(Locale.ROOT);
            boundaries.setText(text);
            for (int start : starts) {
                if (start > 0 && (!boundaries.isBoundary(start)
                        || !TextHitInfo.leading(start).equals(layout.getNextRightHit(start - 1))))
                    return false;
            }
            return true;
        }

        private float[] characterPositions(TextLayout layout, int start, int end, float x) {
            float[] positions = new float[end - start];
            for (int i = start; i < end; i++) {
                positions[i - start] = x + layout.getCaretInfo(TextHitInfo.leading(i))[0];
                if (i > start && positions[i - start] <= positions[i - start - 1])
                    return null;
            }
            return positions;
        }

        private static Font attributedFont(Font base, Map<? extends AttributedCharacterIterator.Attribute, ?> attributes) {
            Font explicit = (Font) attributes.get(TextAttribute.FONT);
            return explicit == null ? base.deriveFont(attributes) : explicit;
        }

        private static void copyDecorations(AttributedString attributed, int length, Font font) {
            Map<? extends AttributedCharacterIterator.Attribute, ?> attributes = font.getAttributes();
            copyIfPresent(attributed, attributes, TextAttribute.UNDERLINE, length);
            copyIfPresent(attributed, attributes, TextAttribute.STRIKETHROUGH, length);
        }

        private static void copyIfPresent(AttributedString attributed,
                Map<? extends AttributedCharacterIterator.Attribute, ?> attributes,
                AttributedCharacterIterator.Attribute key, int length) {
            Object value = attributes.get(key);
            if (value != null)
                attributed.addAttribute(key, value, 0, length);
        }

        private Element paintAttributedText(AttributedCharacterIterator text, List<Font> fonts, float x, float y) {
            Font saved = getFont();
            // Batik derives every run font from the base font. Honor the explicit FONT it passes into deriveFont.
            setFont(new Font(saved) {
                @Override
                public Font deriveFont(Map<? extends AttributedCharacterIterator.Attribute, ?> attributes) {
                    return attributedFont(saved, attributes);
                }
            });
            lastTextElement = null;
            try {
                super.drawString(text, x, y);
                Element element = lastTextElement;
                if (element == null)
                    return null;
                applyEmbeddedFace(element, fonts.get(0));
                int index = 0;
                for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
                    if (child instanceof Element)
                        applyEmbeddedFace((Element) child, fonts.get(index++));
                }
                return element;
            } finally {
                lastTextElement = null;
                setFont(saved);
            }
        }

        private void applyEmbeddedFace(Element element, Font font) {
            Face face = exportText.face(font);
            element.setAttribute("font-family", exportText.embeddedFamily(font));
            element.setAttribute("font-size", generatorCtx.doubleString(font.getSize2D()));
            element.setAttribute("font-weight", exportText.pdf ? "400" : Integer.toString(face.weight));
            element.setAttribute("font-style", exportText.pdf ? "normal" : face.style);
            exportText.recordSelectableText(face, element);
        }

        @Override
        public void drawGlyphVector(GlyphVector glyphs, float x, float y) {
            if (exportText == null) {
                super.drawGlyphVector(glyphs, x, y);
                return;
            }
            for (int i = 0; i < glyphs.getNumGlyphs(); i++) {
                Point2D position = glyphs.getGlyphPosition(i);
                Shape outline = glyphs.getGlyphOutline(i, -(float) position.getX(), -(float) position.getY());
                if (outline.getPathIterator(null).isDone()) {
                    drawGlyphImage(glyphs, i, x, y);
                    continue;
                }
                String id = exportText.glyphPaths.define(outline, generatorCtx);
                Element use = getDOMFactory().createElementNS(SVGConstants.SVG_NAMESPACE_URI, "use");
                use.setAttributeNS("http://www.w3.org/1999/xlink", "xlink:href", "#" + id);
                use.setAttribute("x", generatorCtx.doubleString(x + position.getX()));
                use.setAttribute("y", generatorCtx.doubleString(y + position.getY()));
                getDOMGroupManager().addElement(use, DOMGroupManager.FILL);
                wrapClippedGlyph(use);
            }
        }

        private void wrapClippedGlyph(Element use) {
            String clip = use.getAttribute(SVGConstants.SVG_CLIP_PATH_ATTRIBUTE);
            if (clip.isEmpty() || SVGConstants.SVG_NONE_VALUE.equals(clip))
                return;
            // On <use>, x and y translate the clip as well as the glyph.
            Element group = getDOMFactory().createElementNS(SVGConstants.SVG_NAMESPACE_URI, SVGConstants.SVG_G_TAG);
            group.setAttribute(SVGConstants.SVG_CLIP_PATH_ATTRIBUTE, clip);
            use.removeAttribute(SVGConstants.SVG_CLIP_PATH_ATTRIBUTE);
            if (use.hasAttribute(SVGConstants.SVG_TRANSFORM_ATTRIBUTE)) {
                group.setAttribute(SVGConstants.SVG_TRANSFORM_ATTRIBUTE, use.getAttribute(SVGConstants.SVG_TRANSFORM_ATTRIBUTE));
                use.removeAttribute(SVGConstants.SVG_TRANSFORM_ATTRIBUTE);
            }
            use.getParentNode().replaceChild(group, use);
            group.appendChild(use);
        }

        private void drawGlyphImage(GlyphVector glyphs, int index, float x, float y) {
            int code = glyphs.getGlyphCode(index);
            try {
                GlyphVector glyph = glyphs.getFont().createGlyphVector(glyphs.getFontRenderContext(), new int[]{code});
                glyph.setGlyphPosition(0, glyphs.getGlyphPosition(index));
                glyph.setGlyphTransform(0, glyphs.getGlyphTransform(index));
                AffineTransform transform = getTransform();
                FontRenderContext context = getFontRenderContext();
                FontRenderContext captureContext = new FontRenderContext(transform,
                        context.getAntiAliasingHint(), context.getFractionalMetricsHint());
                Rectangle pixelBounds = glyph.getGlyphPixelBounds(0, captureContext, x, y);
                // macOS color glyphs can paint outside the reported pixel bounds at non-unit scale.
                AffineTransform fromBaseline = new AffineTransform(transform);
                fromBaseline.translate(x, y);
                Rectangle logicalBounds = fromBaseline.createTransformedShape(glyph.getGlyphLogicalBounds(0)).getBounds();
                Rectangle bounds = pixelBounds.isEmpty() ? logicalBounds : pixelBounds.union(logicalBounds);
                if (!bounds.isEmpty())
                    drawGlyphImageTiles(glyph, x, y, transform, bounds);
            } catch (NoninvertibleTransformException | RuntimeException failure) {
                throw new IllegalStateException(TextUtils.format(
                        exportText.pdf ? "pdf_glyph_has_no_outline" : "svg_glyph_has_no_outline", glyphs.getFont().getFontName(),
                        exportText.pdf ? Integer.toString(code) : code), failure);
            }
        }

        private void drawGlyphImageTiles(GlyphVector glyph, float x, float y, AffineTransform transform, Rectangle bounds)
                throws NoninvertibleTransformException {
            SVGGraphics2D images = null;
            AffineTransform inverse = null;
            try {
                for (long dy = 0; dy < bounds.height; dy += GLYPH_IMAGE_TILE_SIZE) {
                    int height = (int) Math.min(GLYPH_IMAGE_TILE_SIZE, bounds.height - dy);
                    for (long dx = 0; dx < bounds.width; dx += GLYPH_IMAGE_TILE_SIZE) {
                        int width = (int) Math.min(GLYPH_IMAGE_TILE_SIZE, bounds.width - dx);
                        double tileX = (double) bounds.x + dx;
                        double tileY = (double) bounds.y + dy;
                        AffineTransform tileTransform = AffineTransform.getTranslateInstance(-tileX, -tileY);
                        tileTransform.concatenate(transform);
                        BufferedImage image = paintGlyphImageTile(glyph, x, y, tileTransform, width, height);
                        if (!hasVisiblePixels(image))
                            continue;
                        if (exportText.pdf)
                            throw new IllegalStateException();
                        if (images == null) {
                            inverse = transform.createInverse();
                            images = (SVGGraphics2D) create();
                        }
                        AffineTransform placement = new AffineTransform(inverse);
                        placement.translate(tileX, tileY);
                        images.drawRenderedImage(image, placement);
                    }
                }
            } finally {
                if (images != null)
                    images.dispose();
            }
        }

        private BufferedImage paintGlyphImageTile(GlyphVector glyph, float x, float y,
                AffineTransform transform, int width, int height) {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D paint = image.createGraphics();
            try {
                paint.setRenderingHints(getRenderingHints());
                paint.setTransform(transform);
                paint.setPaint(getPaint());
                paint.drawGlyphVector(glyph, x, y);
                return image;
            } finally {
                paint.dispose();
            }
        }

        private boolean hasVisiblePixels(BufferedImage image) {
            int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            for (int pixel : pixels)
                if ((pixel >>> 24) != 0)
                    return true;
            return false;
        }

        private boolean forcesShapes() {
            return getRenderingHint(GraphicsHints.FORCE_TEXT_TO_SHAPE) == Boolean.TRUE;
        }

        private void withTextMode(Runnable paint) {
            boolean savedTextAsShapes = textAsShapes;
            try {
                if (forcesShapes())
                    textAsShapes = true;
                paint.run();
            } finally {
                textAsShapes = savedTextAsShapes;
            }
        }
    }

	/**
	 */
	protected SVGGraphics2D createSVGGraphics2D(final MapView view) {
        final SVGGraphics2D graphics = createSVGGraphics2D(new Dimension(), null);
        view.preparePrinting();
        final Rectangle innerBounds = view.getInnerBounds();
        graphics.setSVGCanvasSize(new Dimension(innerBounds.width, innerBounds.height));
        graphics.translate(-innerBounds.x, -innerBounds.y);
        view.print(graphics);
        view.endPrinting();
        return graphics;
    }

    protected SVGGraphics2D createSVGGraphics2D(Dimension size, SvgExportText text) {
	    final DOMImplementation impl = GenericDOMImplementation.getDOMImplementation();
	    final String namespaceURI = SVGConstants.SVG_NAMESPACE_URI;
	    final Document domFactory = impl.createDocument(namespaceURI, "svg", null);
	    final SVGGeneratorContext ctx = createGeneratorContext(domFactory);
	    final GraphicContextDefaults defaults = new GraphicContextDefaults();
	    defaults.setFont(new Font("Arial", Font.PLAIN, 12));
	    ctx.setGraphicContextDefaults(defaults);
	    ctx.setExtensionHandler(new GradientExtensionHandler());
	    ctx.setPrecision(12);
	    final SVGGraphics2D g2d = new SVGExportGraphics2D(ctx, text);

	    g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_DEFAULT);
	    g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_DEFAULT);
        g2d.setSVGCanvasSize(size);
	    return g2d;
	}

	protected SVGGeneratorContext createGeneratorContext(final Document domFactory) {
		final SVGGeneratorContext ctx = SVGGeneratorContext.createDefault(domFactory);
		return ctx;
	}
}
