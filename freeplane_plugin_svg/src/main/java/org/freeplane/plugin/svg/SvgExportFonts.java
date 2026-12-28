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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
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
        final boolean allowsSubsetting;

        private Face(Font font, OS2WindowsMetricsTable metrics, boolean openType, byte[] bytes) {
            this.javaFont = font;
            this.style = isItalic(metrics) ? "italic" : "normal";
            this.weight = metrics.getWeightClass();
            this.format = openType ? "opentype" : "truetype";
            this.bytes = bytes;
            this.allowsSubsetting = (metrics.getFsType() & OS2WindowsMetricsTable.FSTYPE_NO_SUBSETTING) == 0;
        }

        int syntheticStyle(Font requested) {
            int bold = requested.isBold() && weight < 600 ? Font.BOLD : 0;
            int italic = requested.isItalic() && "normal".equals(style) ? Font.ITALIC : 0;
            return bold | italic;
        }

        Font derive(Font requested) {
            Map<TextAttribute, Object> attributes = new HashMap<>(requested.getAttributes());
            attributes.remove(TextAttribute.FAMILY);
            attributes.remove(TextAttribute.WEIGHT);
            attributes.remove(TextAttribute.POSTURE);
            return javaFont.deriveFont(syntheticStyle(requested)).deriveFont(attributes);
        }
    }

    static final class FontMetadata {
        final boolean eligible;
        final Path path;
        final OptionalInt memberIndex;
        final String postScriptName;
        final String family;
        final boolean italic;
        final int weight;
        final boolean openType;

        private FontMetadata(Path path, OptionalInt memberIndex, Font font, FontHeaders headers,
                boolean openType, boolean supported) {
            OS2WindowsMetricsTable metrics = headers.getOS2Windows();
            eligible = supported && font != null && headers.getError() == null && allowsEmbedding(metrics);
            this.path = path;
            this.memberIndex = memberIndex;
            postScriptName = headers.getName();
            family = font == null ? null : font.getFamily();
            italic = eligible && isItalic(metrics);
            weight = eligible ? metrics.getWeightClass() : 0;
            this.openType = openType;
        }

        private int physicalStyle() {
            return (italic ? Font.ITALIC : 0) | (weight >= 600 ? Font.BOLD : 0);
        }

        private boolean suppliesRequestedStyle(int requested) {
            int style = physicalStyle();
            return (weight == 400 || weight >= 600) && style != Font.PLAIN && (style & requested) == style;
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
    private final Map<Path, List<FontMetadata>> headers = new HashMap<>();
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
        directoryFontLocator = "JAVA".equals(mode) ? null : new DirectoryFontFileLocator(files, this::postScriptNames);
    }

    private List<String> postScriptNames(Path path) {
        return metadata(path).stream().map(face -> face.postScriptName).collect(Collectors.toList());
    }

    private Optional<FontMetadata> candidate(Font font) {
        return candidates.computeIfAbsent(font.getPSName(), name -> {
            if (javaFontLocator != null) {
                Optional<Path> file = javaFontLocator.locate(font);
                if (file.isPresent()) {
                    List<FontMetadata> direct = metadata(file.get());
                    if (direct.isEmpty() || direct.stream().anyMatch(face -> name.equals(face.postScriptName)))
                        return uniqueMatch(direct, name);
                }
            }
            return directoryFontLocator == null ? Optional.empty()
                    : directoryFontLocator.locate(font).flatMap(path -> uniqueMatch(metadata(path), name));
        });
    }

    private static Optional<FontMetadata> uniqueMatch(List<FontMetadata> entries, String name) {
        FontMetadata match = null;
        for (FontMetadata entry : entries) {
            if (!name.equals(entry.postScriptName))
                continue;
            if (match != null || !entry.eligible)
                return Optional.empty();
            match = entry;
        }
        return Optional.ofNullable(match);
    }

    private List<FontMetadata> metadata(Path file) {
        return headers.computeIfAbsent(file.normalize(), this::inspect);
    }

    private List<FontMetadata> inspect(Path path) {
        String pathName = path.toString().toLowerCase(Locale.ROOT);
        if (pathName.endsWith(".pfb"))
            return Collections.emptyList();
        try {
            if (pathName.endsWith(".ttc") || pathName.endsWith(".otc")) {
                List<FontMetadata> entries = new ArrayList<>();
                for (FontCollection.Member member : FontCollection.inspect(path)) {
                    String name = member.headers.getName();
                    if (name != null && !name.isEmpty())
                        entries.add(new FontMetadata(path, OptionalInt.of(member.index), available.get(name),
                                member.headers, member.hasCffOutlines, member.isSupported));
                }
                return entries;
            }
            return inspectStandalone(path);
        } catch (IOException | RuntimeException ignored) {
            return Collections.emptyList();
        }
    }

    private List<FontMetadata> inspectStandalone(Path path) throws IOException {
        try (RandomAccessReadBufferedFile input = new RandomAccessReadBufferedFile(path)) {
            int signature = readSignature(input);
            if (signature != TRUE_TYPE_SIGNATURE && signature != OPEN_TYPE_SIGNATURE)
                return Collections.emptyList();
            boolean openType = signature == OPEN_TYPE_SIGNATURE;
            FontHeaders headers = parser(openType).parseTableHeaders(input);
            String name = headers.getName();
            if (name == null || name.isEmpty())
                return Collections.emptyList();
            return Collections.singletonList(new FontMetadata(path, OptionalInt.empty(), available.get(name),
                    headers, openType, true));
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
            byte[] bytes = candidate.memberIndex.isPresent()
                    ? FontCollection.extract(candidate.path, candidate.memberIndex.getAsInt())
                    : Files.readAllBytes(candidate.path);
            return validatedFace(candidate, bytes, OptionalInt.empty());
        } catch (IOException | FontFormatException | RuntimeException ignored) {
            return null;
        }
    }

    private static Face validatedFace(FontMetadata candidate, byte[] bytes, OptionalInt originalPermissions)
            throws IOException, FontFormatException {
        try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(bytes)) {
            int signature = readSignature(input);
            if (signature != (candidate.openType ? OPEN_TYPE_SIGNATURE : TRUE_TYPE_SIGNATURE))
                return null;
            try (TrueTypeFont physical = parser(candidate.openType).parse(input)) {
                if (physical.getNaming() == null
                        || !candidate.postScriptName.equals(physical.getNaming().getPostScriptName()))
                    return null;
                OS2WindowsMetricsTable metrics = physical.getOS2Windows();
                if (!allowsEmbedding(metrics) || metrics.getWeightClass() != candidate.weight
                        || isItalic(metrics) != candidate.italic
                        || originalPermissions.isPresent() && originalPermissions.getAsInt() != metrics.getFsType())
                    return null;
                Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
                if (candidate.postScriptName.equals(font.getPSName()))
                    return new Face(font, metrics, candidate.openType, bytes);
                if (candidate.memberIndex.isPresent() || originalPermissions.isPresent())
                    return null;
                byte[] corrected = OpenTypeFontCompatibility.correctStandaloneName(physical, signature);
                return validatedFace(candidate, corrected, OptionalInt.of(metrics.getFsType()));
            }
        }
    }

    Face findOriginal(Font requested) {
        if (isLogicalFamily(requested))
            return null;
        Font physical = available.get(requested.getPSName());
        if (physical == null)
            return requested.isItalic() ? findUprightBase(requested) : null;
        return candidate(physical).filter(face -> !face.italic || requested.isItalic())
                .map(this::load).orElse(null);
    }

    private Face findUprightBase(Font requested) {
        Font base = requested.deriveFont(requested.getStyle() & ~Font.ITALIC);
        Font restored = base.deriveFont(requested.getStyle());
        String family = requested.getFamily();
        if (!family.equals(base.getFamily()) || !family.equals(restored.getFamily())
                || restored.getStyle() != requested.getStyle()
                || !requested.getPSName().equals(restored.getPSName()))
            return null;
        Font physical = available.get(base.getPSName());
        if (physical == null || !family.equals(physical.getFamily()))
            return null;
        return candidate(physical).filter(face -> !face.italic).map(this::load).orElse(null);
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
        return familyFaces.stream().filter(face -> face.suppliesRequestedStyle(style))
                .sorted(Comparator.comparingInt((FontMetadata face) -> face.physicalStyle() == style ? 0 : 1)
                        .thenComparingInt(face -> Math.abs(face.weight - 700))
                        .thenComparing(regularOrder))
                .map(this::load).filter(Objects::nonNull).findFirst().orElse(regular);
    }

    private boolean isRegular(FontMetadata face) {
        return face.weight == 400 && !face.italic;
    }
}
