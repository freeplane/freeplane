// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.awt.font.TextAttribute;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.apache.fontbox.ttf.FontHeaders;
import org.apache.fontbox.ttf.OS2WindowsMetricsTable;
import org.apache.fontbox.ttf.OTFParser;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.fop.fonts.autodetect.FontFileFinder;
import org.apache.pdfbox.io.RandomAccessRead;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.xmlgraphics.util.ClasspathResource;
import org.freeplane.core.util.LogUtils;

final class SvgExportFonts {
    static final class Face {
        final Font javaFont;
        final String style;
        final int weight;
        final String format;
        final byte[] bytes;

        private Face(Font font, boolean italic, int weight, boolean openType, byte[] bytes) {
            this.javaFont = font;
            this.style = italic ? "italic" : "normal";
            this.weight = weight;
            this.format = openType ? "opentype" : "truetype";
            this.bytes = bytes;
        }

        Font derive(Font requested) {
            Map<TextAttribute, Object> attributes = new HashMap<>(requested.getAttributes());
            attributes.remove(TextAttribute.FAMILY);
            attributes.remove(TextAttribute.WEIGHT);
            attributes.remove(TextAttribute.POSTURE);
            return javaFont.deriveFont(attributes);
        }
    }

    static final class FontMetadata {
        final Path path;
        final String postScriptName;
        final String family;
        final boolean italic;
        final int weight;
        final boolean openType;

        private FontMetadata(Path path, String postScriptName, String family, boolean italic,
                int weight, boolean openType) {
            this.path = path;
            this.postScriptName = postScriptName;
            this.family = family;
            this.italic = italic;
            this.weight = weight;
            this.openType = openType;
        }

        private boolean matchesPosture(int awtStyle) {
            return italic == ((awtStyle & Font.ITALIC) != 0);
        }
    }

    private static final int TRUE_TYPE_SIGNATURE = 0x00010000;
    private static final int OPEN_TYPE_SIGNATURE = 0x4f54544f;
    private static final Set<String> LOGICAL_FAMILIES = new HashSet<>(Arrays.asList("dialog", "dialoginput",
            "sansserif", "serif", "monospaced"));
    private static final List<Logger> FONT_LOGGERS = Arrays.asList(
            Logger.getLogger("org.apache.fop.fonts.truetype.TTFFile"),
            Logger.getLogger("org.apache.fop.complexscripts.fonts.GlyphClassTable$CoverageSetClassTable"),
            Logger.getLogger("org.apache.fontbox.ttf.GlyphSubstitutionTable"),
            Logger.getLogger("org.apache.fontbox.ttf.CmapSubtable"));
    private final Map<String, FontMetadata> metadata = new HashMap<>();
    private final Map<String, Optional<Face>> faces = new HashMap<>();

    static void configureLogging() {
        FONT_LOGGERS.forEach(logger -> logger.setLevel(Level.SEVERE));
    }

    static SvgExportFonts discover() {
        List<Font> availableFonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts());
        List<URI> files = new ArrayList<>();
        try {
            for (URL url : new FontFileFinder(null).find())
                addFile(files, url);
            ClasspathResource resources = ClasspathResource.getInstance();
            for (String mimeType : Arrays.asList("application/x-font", "application/x-font-truetype")) {
                for (Object resource : resources.listResourcesOfMimeType(mimeType)) {
                    if (resource instanceof URL)
                        addFile(files, (URL) resource);
                }
            }
        } catch (IOException | RuntimeException failure) {
            LogUtils.warn(failure);
        }
        return new SvgExportFonts(files, availableFonts);
    }

    private static void addFile(List<URI> files, URL url) {
        if (!"file".equalsIgnoreCase(url.getProtocol()))
            return;
        try {
            files.add(url.toURI());
        } catch (URISyntaxException ignored) {
            // Not an accessible file URI.
        }
    }

    SvgExportFonts(Collection<URI> files, Collection<Font> availableFonts) {
        Map<String, String> familiesByName = new HashMap<>();
        for (Font font : availableFonts) {
            if (!isLogicalFamily(font))
                familiesByName.putIfAbsent(font.getPSName(), font.getFamily());
        }
        Set<Path> inspected = new HashSet<>();
        Set<String> seenNames = new HashSet<>();
        for (URI uri : files) {
            if (uri == null || !"file".equalsIgnoreCase(uri.getScheme()) || uri.getFragment() != null)
                continue;
            try {
                Path path = Paths.get(uri).normalize();
                String pathName = path.toString().toLowerCase(Locale.ROOT);
                if (pathName.endsWith(".ttc") || pathName.endsWith(".pfb") || !inspected.add(path))
                    continue;
                try (RandomAccessReadBufferedFile input = new RandomAccessReadBufferedFile(path)) {
                    int signature = readSignature(input);
                    if (signature != TRUE_TYPE_SIGNATURE && signature != OPEN_TYPE_SIGNATURE)
                        continue;
                    boolean openType = signature == OPEN_TYPE_SIGNATURE;
                    FontHeaders headers = parser(openType).parseTableHeaders(input);
                    String name = headers.getName();
                    if (name == null || name.isEmpty())
                        continue;
                    String family = familiesByName.get(name);
                    if (family == null)
                        continue;
                    if (!seenNames.add(name)) {
                        metadata.remove(name);
                        continue;
                    }
                    OS2WindowsMetricsTable metrics = headers.getOS2Windows();
                    if (headers.getError() == null && allowsEmbedding(metrics)) {
                        metadata.put(name, new FontMetadata(path, name, family, isItalic(metrics),
                                metrics.getWeightClass(), openType));
                    }
                }
            } catch (IOException | IllegalArgumentException | SecurityException ignored) {
                // Inaccessible or unsupported files are not eligible.
            }
        }
    }

    private static boolean isLogicalFamily(Font font) {
        return LOGICAL_FAMILIES.contains(font.getFamily(Locale.ROOT).toLowerCase(Locale.ROOT));
    }

    private static int readSignature(RandomAccessRead input) throws IOException {
        if (input.length() < 4)
            return 0;
        int signature = (input.read() << 24) | (input.read() << 16) | (input.read() << 8) | input.read();
        input.seek(0);
        return signature;
    }

    private static TTFParser parser(boolean openType) {
        return openType ? new OTFParser() : new TTFParser();
    }

    private static boolean allowsEmbedding(OS2WindowsMetricsTable metrics) {
        return metrics != null && metrics.getWeightClass() >= 1 && metrics.getWeightClass() <= 1000
                && (metrics.getFsType() & (OS2WindowsMetricsTable.FSTYPE_RESTRICTED
                        | OS2WindowsMetricsTable.FSTYPE_BITMAP_ONLY)) == 0;
    }

    private static boolean isItalic(OS2WindowsMetricsTable metrics) {
        return (metrics.getFsSelection() & (1 | 512)) != 0;
    }

    private Face load(FontMetadata candidate) {
        return faces.computeIfAbsent(candidate.postScriptName,
                name -> Optional.ofNullable(loadUncached(candidate))).orElse(null);
    }

    private static Face loadUncached(FontMetadata candidate) {
        try {
            byte[] bytes = Files.readAllBytes(candidate.path);
            try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(bytes)) {
                if (readSignature(input) != (candidate.openType ? OPEN_TYPE_SIGNATURE : TRUE_TYPE_SIGNATURE))
                    return null;
                try (TrueTypeFont physical = parser(candidate.openType).parse(input)) {
                    if (physical.getNaming() == null
                            || !candidate.postScriptName.equals(physical.getNaming().getPostScriptName()))
                        return null;
                    OS2WindowsMetricsTable metrics = physical.getOS2Windows();
                    if (!allowsEmbedding(metrics) || metrics.getWeightClass() != candidate.weight
                            || isItalic(metrics) != candidate.italic)
                        return null;
                    Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
                    if (!candidate.postScriptName.equals(font.getPSName()))
                        return null;
                    return new Face(font, candidate.italic, candidate.weight, candidate.openType, bytes);
                }
            }
        } catch (IOException | FontFormatException | IllegalArgumentException | SecurityException ignored) {
            return null;
        }
    }

    Face findOriginal(Font requested) {
        if (isLogicalFamily(requested))
            return null;
        FontMetadata candidate = metadata.get(requested.getPSName());
        return candidate != null && candidate.matchesPosture(requested.getStyle())
                && (candidate.weight >= 600) == requested.isBold() ? load(candidate) : null;
    }

    List<String> replacementFamilies() {
        return metadata.values().stream().filter(this::isRegular).map(face -> face.family).distinct().sorted()
                .collect(Collectors.toList());
    }

    Face findReplacement(String family, int style) {
        Comparator<FontMetadata> regularOrder = Comparator.comparing(face -> face.postScriptName);
        Face regular = metadata.values().stream().filter(face -> face.family.equals(family) && isRegular(face))
                .sorted(regularOrder).map(this::load).filter(Objects::nonNull).findFirst().orElse(null);
        if (regular == null || style == Font.PLAIN)
            return regular;
        boolean bold = (style & Font.BOLD) != 0;
        return metadata.values().stream().filter(face -> face.family.equals(family) && face.matchesPosture(style))
                .filter(face -> bold ? face.weight >= 600 : face.weight == 400)
                .sorted(Comparator.comparingInt((FontMetadata face) -> Math.abs(face.weight - 700))
                        .thenComparing(regularOrder))
                .map(this::load).filter(Objects::nonNull).findFirst().orElse(regular);
    }

    private boolean isRegular(FontMetadata face) {
        return face.weight == 400 && face.matchesPosture(Font.PLAIN);
    }
}
