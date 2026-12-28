// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.awt.font.TextAttribute;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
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
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.apache.fontbox.ttf.FontHeaders;
import org.apache.fontbox.ttf.OS2WindowsMetricsTable;
import org.apache.fontbox.ttf.OTFParser;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessRead;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;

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
        final boolean eligible;
        final Path path;
        final String postScriptName;
        final String family;
        final boolean italic;
        final int weight;
        final boolean openType;

        private FontMetadata(Path path, String postScriptName, Font font, FontHeaders headers, boolean openType) {
            OS2WindowsMetricsTable metrics = headers.getOS2Windows();
            eligible = font != null && headers.getError() == null && allowsEmbedding(metrics);
            this.path = path;
            this.postScriptName = postScriptName;
            family = font == null ? null : font.getFamily();
            italic = eligible && isItalic(metrics);
            weight = eligible ? metrics.getWeightClass() : 0;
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
    private final Map<String, Font> available = new HashMap<>();
    private final Map<Path, Optional<FontMetadata>> headers = new HashMap<>();
    private final Map<String, Optional<FontMetadata>> candidates = new HashMap<>();
    private final FontFileLocator javaFontLocator;
    private final FontFileLocator directoryFontLocator;
    private final Map<String, Optional<Face>> faces = new HashMap<>();

    static void configureLogging() {
        FONT_LOGGERS.forEach(logger -> logger.setLevel(Level.SEVERE));
    }

    static SvgExportFonts discover() {
        return new SvgExportFonts(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()),
                DirectoryFontFileLocator::installedFiles, new JavaFontFileLocator(),
                () -> System.getProperty("org.freeplane.export.fontDiscovery"));
    }

    SvgExportFonts(Collection<URI> files, Collection<Font> availableFonts) {
        this(availableFonts, () -> files, null, () -> "DIRECTORY");
    }

    SvgExportFonts(Collection<Font> availableFonts, Supplier<Collection<URI>> files,
            FontFileLocator javaLocator, Supplier<String> modeProperty) {
        for (Font font : availableFonts)
            if (!isLogicalFamily(font))
                available.putIfAbsent(font.getPSName(), font);
        String mode;
        try {
            mode = modeProperty.get();
        } catch (SecurityException unavailable) {
            mode = null;
        }
        javaFontLocator = "DIRECTORY".equals(mode) ? null : javaLocator;
        directoryFontLocator = "JAVA".equals(mode) ? null : new DirectoryFontFileLocator(files,
                path -> metadata(path).map(face -> face.postScriptName).orElse(null));
    }

    private Optional<FontMetadata> candidate(Font font) {
        return candidates.computeIfAbsent(font.getPSName(), name -> {
            if (javaFontLocator != null) {
                Optional<Path> file = javaFontLocator.locate(font);
                if (file.isPresent()) {
                    Optional<FontMetadata> face = metadata(file.get());
                    if (!face.isPresent() || name.equals(face.get().postScriptName))
                        return face.filter(f -> f.eligible);
                }
            }
            return directoryFontLocator == null ? Optional.empty()
                    : directoryFontLocator.locate(font).flatMap(this::metadata).filter(f -> f.eligible);
        });
    }

    private Optional<FontMetadata> metadata(Path file) {
        return headers.computeIfAbsent(file.normalize(), this::inspect);
    }

    private Optional<FontMetadata> inspect(Path path) {
        String pathName = path.toString().toLowerCase(Locale.ROOT);
        if (pathName.endsWith(".ttc") || pathName.endsWith(".otc") || pathName.endsWith(".pfb"))
            return Optional.empty();
        try (RandomAccessReadBufferedFile input = new RandomAccessReadBufferedFile(path)) {
            int signature = readSignature(input);
            if (signature != TRUE_TYPE_SIGNATURE && signature != OPEN_TYPE_SIGNATURE)
                return Optional.empty();
            boolean openType = signature == OPEN_TYPE_SIGNATURE;
            FontHeaders headers = parser(openType).parseTableHeaders(input);
            String name = headers.getName();
            if (name == null || name.isEmpty())
                return Optional.empty();
            return Optional.of(new FontMetadata(path, name, available.get(name), headers, openType));
        } catch (IOException | RuntimeException ignored) {
            return Optional.empty();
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
        Font physical = available.get(requested.getPSName());
        FontMetadata candidate = physical == null ? null : candidate(physical).orElse(null);
        return candidate != null && candidate.matchesPosture(requested.getStyle())
                && (candidate.weight >= 600) == requested.isBold() ? load(candidate) : null;
    }

    List<String> replacementFamilies() {
        return available.values().stream().map(font -> candidate(font).orElse(null))
                .filter(Objects::nonNull).filter(this::isRegular).map(face -> face.family).distinct().sorted()
                .collect(Collectors.toList());
    }

    Face findReplacement(String family, int style) {
        Comparator<FontMetadata> regularOrder = Comparator.comparing(face -> face.postScriptName);
        List<FontMetadata> familyFaces = available.values().stream().filter(font -> font.getFamily().equals(family))
                .map(font -> candidate(font).orElse(null)).filter(Objects::nonNull).collect(Collectors.toList());
        Face regular = familyFaces.stream().filter(this::isRegular)
                .sorted(regularOrder).map(this::load).filter(Objects::nonNull).findFirst().orElse(null);
        if (regular == null || style == Font.PLAIN)
            return regular;
        boolean bold = (style & Font.BOLD) != 0;
        return familyFaces.stream().filter(face -> face.matchesPosture(style))
                .filter(face -> bold ? face.weight >= 600 : face.weight == 400)
                .sorted(Comparator.comparingInt((FontMetadata face) -> Math.abs(face.weight - 700))
                        .thenComparing(regularOrder))
                .map(this::load).filter(Objects::nonNull).findFirst().orElse(regular);
    }

    private boolean isRegular(FontMetadata face) {
        return face.weight == 400 && face.matchesPosture(Font.PLAIN);
    }
}
