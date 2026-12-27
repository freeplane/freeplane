// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import org.apache.fop.configuration.Configuration;
import org.apache.fop.configuration.ConfigurationException;
import org.apache.fop.configuration.DefaultConfigurationBuilder;
import org.apache.fop.fonts.CustomFont;
import org.apache.fop.fonts.EmbeddingMode;
import org.apache.fop.fonts.FontInfo;
import org.apache.fop.fonts.FontTriplet;
import org.apache.fop.fonts.LazyFont;
import org.apache.fop.fonts.Typeface;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.svg.SvgExportFonts.Face;

final class PdfExportFonts {
    private final Map<String, Face> faces;
    private final Path directory;

    PdfExportFonts(Map<String, Face> faces, Path directory) {
        this.faces = faces;
        this.directory = directory;
    }

    private Path file(String alias) {
        return directory.resolve(alias + ("opentype".equals(faces.get(alias).format) ? ".otf" : ".ttf"));
    }

    Configuration configuration() throws ConfigurationException, XMLStreamException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(buffer, "UTF-8");
        try {
            xml.writeStartElement("cfg");
            xml.writeStartElement("fonts");
            for (String alias : faces.keySet()) {
                Face face = faces.get(alias);
                try {
                    Path source = Files.write(file(alias), face.bytes);
                    xml.writeStartElement("font");
                    xml.writeAttribute("embed-url", source.toUri().toASCIIString());
                    xml.writeAttribute("embedding-mode", "full");
                    xml.writeEmptyElement("font-triplet");
                    xml.writeAttribute("name", alias);
                    xml.writeAttribute("style", "normal");
                    xml.writeAttribute("weight", "400");
                    xml.writeEndElement();
                } catch (IOException | RuntimeException | XMLStreamException e) {
                    throw failure(face, e);
                }
            }
            xml.writeEndElement();
            xml.writeEndElement();
        } finally {
            xml.close();
        }
        return new DefaultConfigurationBuilder().build(new ByteArrayInputStream(buffer.toByteArray()));
    }

    void verifyBindings(FontInfo info) {
        faces.forEach((alias, face) -> {
            try {
                String key = info.getInternalFontKey(new FontTriplet(alias, "normal", 400));
                Typeface font = info.getFonts().get(key);
                if (font instanceof LazyFont)
                    font = ((LazyFont) font).getRealFont();
                if (font instanceof CustomFont) {
                    CustomFont physical = (CustomFont) font;
                    if (face.javaFont.getPSName().equals(physical.getFontName())
                            && file(alias).toUri().equals(physical.getEmbedFileURI())
                            && physical.getEmbeddingMode() == EmbeddingMode.FULL)
                        return;
                }
            } catch (RuntimeException e) {
                throw failure(face, e);
            }
            throw failure(face, null);
        });
    }

    void verifyEmbeddedFaces(Path pdf) throws IOException {
        if (faces.isEmpty())
            return;
        Map<String, Face> byName = new HashMap<>();
        faces.values().forEach(face -> byName.put(face.javaFont.getPSName(), face));
        Set<Face> found = new HashSet<>();
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            for (PDPage page : document.getPages()) {
                if (page.getResources() == null)
                    continue;
                for (COSName name : page.getResources().getFontNames()) {
                    PDFont font = page.getResources().getFont(name);
                    Face face = byName.get(font.getName());
                    if (face != null) {
                        verifyProgram(font, face);
                        found.add(face);
                    }
                }
            }
        }
        for (Face face : faces.values())
            if (!found.contains(face))
                throw failure(face, null);
    }

    private void verifyProgram(PDFont font, Face face) {
        PDFontDescriptor descriptor = font instanceof PDType0Font
                ? ((PDType0Font) font).getDescendantFont().getFontDescriptor() : font.getFontDescriptor();
        if (descriptor != null) {
            PDStream program = descriptor.getFontFile2() == null ? descriptor.getFontFile3() : descriptor.getFontFile2();
            try {
                if (program != null && Arrays.equals(face.bytes, program.toByteArray()))
                    return;
            } catch (IOException e) {
                throw failure(face, e);
            }
        }
        throw failure(face, null);
    }

    private IllegalStateException failure(Face face, Exception cause) {
        return new IllegalStateException(TextUtils.format("pdf_font_embedding_failed", face.javaFont.getPSName()), cause);
    }
}
