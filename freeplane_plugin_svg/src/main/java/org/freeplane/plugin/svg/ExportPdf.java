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
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;
import javax.xml.stream.XMLStreamException;

import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.batik.transcoder.SVGAbstractTranscoder;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.ImageTranscoder;
import org.apache.fop.configuration.ConfigurationException;
import org.apache.fop.svg.AbstractFOPTranscoder;
import org.apache.fop.svg.PDFTranscoder;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.LogUtils;
import org.freeplane.features.export.mindmapmode.ExportController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.plugin.svg.SvgExportFonts.Face;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

class ExportPdf extends ExportVectorGraphic {
    static final String PDF_CONVERT_TEXT_TO_SHAPES = "org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes";
    private final Executor worker;
    private final Supplier<SvgExportFonts> discoverFonts;

    public ExportPdf() {
        this(task -> new Thread(task, "PDF export").start(), SvgExportFonts::discover);
    }

    ExportPdf(Executor worker, Supplier<SvgExportFonts> discoverFonts) {
        this.worker = worker;
        this.discoverFonts = discoverFonts;
    }

    @Override
    public void export(List<NodeModel> branches, File chosenFile) {
        if (!ExportController.getContoller().checkCurrentMap(branches.get(0).getMap()))
            return;
        Controller controller = Controller.getCurrentController();
        MapView view = (MapView) controller.getMapViewManager().getMapViewComponent();
        if (view == null)
            return;
        controller.getViewController().setWaitingCursor(true);
        try {
            ResourceController resources = ResourceController.getResourceController();
            boolean shapes = resources.getBooleanProperty(PDF_CONVERT_TEXT_TO_SHAPES);
            SvgExportText text;
            if (shapes)
                text = SvgExportText.forPdfShapes();
            else {
                String replacement = resources.getProperty(SvgExportText.REPLACEMENT_FONT, "");
                text = SvgExportText.forPdf(discoverFonts.get(), replacement);
            }
            Document document = capture(view, text);
            Map<String, Face> faces = text.fontFaces();
            Path destination = chosenFile.toPath().toAbsolutePath();
            worker.execute(() -> {
                try {
                    publish(destination, document, faces, shapes);
                } catch (Exception failure) {
                    SwingUtilities.invokeLater(() -> report(failure));
                }
            });
        } catch (Exception failure) {
            report(failure);
        } finally {
            controller.getViewController().setWaitingCursor(false);
        }
    }

    void report(Exception failure) {
        LogUtils.warn(failure);
        UITools.errorMessage(failure.getLocalizedMessage());
    }

    private Document capture(MapView view, SvgExportText text) {
        return new MapViewExportCapture(view).capturePrinting(text.fontResolver(), bounds -> {
            SVGGraphics2D graphics = createSVGGraphics2D(new Dimension(bounds.width, bounds.height), text);
            try {
                graphics.translate(-bounds.x, -bounds.y);
                view.print(graphics);
                Document document = graphics.getDOMFactory();
                Element root = graphics.getRoot(document.getDocumentElement());
                text.addGlyphPaths(root);
                return document;
            } finally {
                graphics.dispose();
            }
        });
    }

    void publish(Path destination, Document artwork, Map<String, Face> faces, boolean shapes)
            throws IOException, TranscoderException, ConfigurationException, XMLStreamException {
        Path staged = Files.createTempFile(destination.getParent(), ".freeplane-", ".pdf");
        try {
            Path directory = Files.createTempDirectory("freeplane-pdf-");
            try {
                PdfExportFonts fonts = new PdfExportFonts(faces, directory);
                PDFTranscoder transcoder = createPdfTranscoder(fonts, shapes);
                try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(staged))) {
                    transcoder.transcode(new TranscoderInput(artwork), new TranscoderOutput(out));
                }
            } finally {
                try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
                    for (Path file : files)
                        Files.delete(file);
                }
                Files.delete(directory);
            }
            Files.move(staged, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private PDFTranscoder createPdfTranscoder(PdfExportFonts fonts, boolean shapes)
            throws ConfigurationException, XMLStreamException {
        PDFTranscoder transcoder = new PDFTranscoder();
        transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_MAX_HEIGHT, 19200F);
        transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_MAX_WIDTH, 19200F);
        transcoder.addTranscodingHint(ImageTranscoder.KEY_PIXEL_UNIT_TO_MILLIMETER, 25.4f / 72f / UITools.FONT_SCALE_FACTOR);
        transcoder.addTranscodingHint(AbstractFOPTranscoder.KEY_AUTO_FONTS, Boolean.FALSE);
        transcoder.addTranscodingHint(AbstractFOPTranscoder.KEY_STROKE_TEXT, shapes);
        transcoder.configure(fonts.configuration());
        return transcoder;
    }
}
