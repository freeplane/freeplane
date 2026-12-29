// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.util.Base64;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.apache.batik.util.SVGConstants;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.svg.SvgExportFonts.Face;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

final class SvgExportText {
    static final String REPLACEMENT_FONT = "org.freeplane.plugin.svg.export.svg.replacement_font";

    final boolean pdf;
    private final SvgExportFonts fonts;
    private final String replacementFamily;
    private final Map<Font, Font> resolved = new HashMap<>();
    private final Map<Font, Face> facesByResolvedFont = new IdentityHashMap<>();
    private final Map<Face, String> usedFaces = new LinkedHashMap<>();
    final SvgGlyphPaths glyphPaths = new SvgGlyphPaths();
    private Map<Face, BitSet> selectableText;

    static SvgExportText fromPreferences(ResourceController resources) {
        switch (SvgTextOutput.fromPreferences(resources)) {
        case EMBED_FONTS:
            return new SvgExportText(SvgExportFonts.discover(), resources.getProperty(REPLACEMENT_FONT, ""));
        case CONVERT_TEXT_TO_SHAPES:
            return new SvgExportText(null, "");
        default:
            return null;
        }
    }

    SvgExportText(SvgExportFonts fonts, String replacementFamily) {
        this(fonts, replacementFamily, false);
    }

    static SvgExportText forPdf(SvgExportFonts fonts, String replacementFamily) {
        return new SvgExportText(fonts, replacementFamily, true);
    }

    static SvgExportText forPdfShapes() {
        return new SvgExportText(null, "", true);
    }

    private SvgExportText(SvgExportFonts fonts, String replacementFamily, boolean pdf) {
        this.pdf = pdf;
        this.fonts = fonts;
        this.replacementFamily = replacementFamily;
        if (!replacementFamily.isEmpty() && fonts.findReplacement(replacementFamily, Font.PLAIN) == null)
            throw new IllegalArgumentException(TextUtils.format("svg_replacement_font_unavailable", replacementFamily));
    }

    boolean embedsFonts() {
        return fonts != null;
    }

    UnaryOperator<Font> fontResolver() {
        return embedsFonts() ? this::resolve : null;
    }

    Font resolve(Font requested) {
        if (facesByResolvedFont.containsKey(requested))
            return requested;
        return resolved.computeIfAbsent(requested, font -> {
            Face face = fonts.findOriginal(font);
            if (face == null && !replacementFamily.isEmpty())
                face = fonts.findReplacement(replacementFamily, font.getStyle());
            if (face == null)
                return font;
            Font layoutFont = face.derive(font);
            facesByResolvedFont.put(layoutFont, face);
            return layoutFont;
        });
    }

    Face face(Font font) {
        Face face = facesByResolvedFont.get(font);
        return face == null ? fonts.findOriginal(font) : face;
    }

    boolean canExportAsText(Font font, String text) {
        return embedsFonts() && face(font) != null && (!pdf || font.canDisplayUpTo(text) == -1);
    }

    String embeddedFamily(Font font) {
        Face face = face(font);
        return face == null ? null : usedFaces.computeIfAbsent(face, ignored -> "export-font-" + usedFaces.size());
    }

    Map<String, Face> fontFaces() {
        Map<String, Face> faces = new LinkedHashMap<>();
        usedFaces.forEach((face, name) -> faces.put(name, face));
        return Collections.unmodifiableMap(faces);
    }

    void trackSelectableText() {
        selectableText = new IdentityHashMap<>();
    }

    void recordSelectableText(Face face, Element element) {
        if (selectableText == null)
            return;
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.TEXT_NODE) {
                BitSet characters = selectableText.computeIfAbsent(face, ignored -> new BitSet());
                child.getNodeValue().codePoints().forEach(characters::set);
            }
        }
    }

    void addToManifest(JsonObject manifest) {
        JsonArray faces = new JsonArray();
        fontFaces().forEach((family, face) -> {
            JsonObject record = new JsonObject();
            record.addProperty("family", family);
            record.addProperty("style", face.style);
            record.addProperty("weight", face.weight);
            record.addProperty("format", face.format);
            record.addProperty("data", base64(face));
            faces.add(record);
        });
        manifest.add("fontFaces", faces);
        JsonArray paths = new JsonArray();
        for (SvgGlyphPaths.Path path : glyphPaths.paths()) {
            JsonObject record = new JsonObject();
            record.addProperty("d", path.d);
            record.addProperty("fillRule", path.fillRule);
            paths.add(record);
        }
        manifest.add("glyphPaths", paths);
    }

    void addToSvg(Element root) {
        Document doc = root.getOwnerDocument();
        if (!usedFaces.isEmpty()) {
            Element style = doc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "style");
            style.setAttribute("type", "text/css");
            StringBuilder css = new StringBuilder("text { font-synthesis: none; }\n");
            fontFaces().forEach((family, face) -> css.append("@font-face { font-family: ").append(family)
                    .append("; font-style: ").append(face.style).append("; font-weight: ").append(face.weight)
                    .append("; src: url(data:font/").append("truetype".equals(face.format) ? "ttf" : "otf")
                    .append(";base64,").append(base64(face)).append(") format('").append(face.format).append("'); }\n"));
            style.setTextContent(css.toString());
            root.insertBefore(style, root.getFirstChild());
        }
        addGlyphPaths(root);
    }

    void addGlyphPaths(Element root) {
        Document doc = root.getOwnerDocument();
        List<SvgGlyphPaths.Path> paths = glyphPaths.paths();
        if (!paths.isEmpty()) {
            Element defs = doc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "defs");
            for (int index = 0; index < paths.size(); index++) {
                SvgGlyphPaths.Path path = paths.get(index);
                Element element = doc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "path");
                element.setAttribute("id", SvgGlyphPaths.id(index));
                element.setAttribute("d", path.d);
                element.setAttribute("fill-rule", path.fillRule);
                defs.appendChild(element);
            }
            root.insertBefore(defs, root.getFirstChild());
        }
    }

    private String base64(Face face) {
        BitSet characters = selectableText == null ? null : selectableText.get(face);
        byte[] bytes = characters != null && face.allowsSubsetting && "truetype".equals(face.format)
                ? SvgTrueTypeSubset.smallerFont(face.bytes, characters) : face.bytes;
        return Base64.getEncoder().encodeToString(bytes);
    }
}
