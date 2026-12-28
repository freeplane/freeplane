// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import org.apache.fop.configuration.Configuration;
import org.apache.fop.configuration.ConfigurationException;
import org.apache.fop.configuration.DefaultConfigurationBuilder;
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
                    xml.writeAttribute("embedding-mode", face.allowsSubsetting ? "subset" : "full");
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

    private IllegalStateException failure(Face face, Exception cause) {
        return new IllegalStateException(TextUtils.format("pdf_font_embedding_failed", face.javaFont.getPSName()), cause);
    }
}
