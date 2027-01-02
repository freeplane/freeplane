package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.plugin.svg.TestFonts.loadFont;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

import java.awt.Font;
import java.awt.geom.AffineTransform;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

public class SvgExportFontsTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private byte[] gentium;
    private Font font;

    @Before
    public void loadGentium() throws Exception {
        gentium = DynamicSvgTestMap.gentiumBytes();
        font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(gentium)).deriveFont(12f);
    }

    @Test
    public void listsCollectionFamiliesWithoutExtractingFaces() throws Exception {
        FontFixture regular = FontFixture.inter();
        Font inter = regular.font();
        Path file = FontFixture.collection(temporary.newFile("fonts.TTC").toPath(),
                regular, FontFixture.italic(), FontFixture.other(), FontFixture.gentium());
        List<URI> paths = Arrays.asList(file.toUri(), file.getParent().resolve("./fonts.TTC").toUri());
        SvgExportFonts uut = new SvgExportFonts(paths, Arrays.asList(inter, font, FontFixture.italic().font()));
        List<String> expected = Arrays.asList(inter.getFamily(), font.getFamily());
        Collections.sort(expected);

        try (MockedStatic<FontCollection> collections = mockStatic(FontCollection.class, CALLS_REAL_METHODS);
                MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            assertThat(uut.replacementFamilies()).isEqualTo(expected);
            assertThat(uut.replacementFamilies()).isEqualTo(expected);
            collections.verify(() -> FontCollection.inspect(file));
            collections.verify(() -> FontCollection.extract(any(Path.class), anyInt()), never());
            files.verify(() -> Files.readAllBytes(any(Path.class)), never());
        }
    }

    @Test
    public void loadsOnlyTheRequestedMemberOnce() throws Exception {
        Path file = FontFixture.collection(temporary.newFile("fonts.otc").toPath(),
                FontFixture.inter(), FontFixture.gentium());
        SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font));
        try (MockedStatic<FontCollection> collections = mockStatic(FontCollection.class, CALLS_REAL_METHODS);
                MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            SvgExportFonts.Face face = uut.findOriginal(font);
            assertThat(face).isNotNull();
            assertThat(uut.findOriginal(font.deriveFont(24f))).isSameAs(face);
            assertThat(uut.findReplacement(font.getFamily(), Font.PLAIN)).isSameAs(face);
            collections.verify(() -> FontCollection.extract(file, 1));
            collections.verify(() -> FontCollection.extract(file, 0), never());
            files.verify(() -> Files.readAllBytes(any(Path.class)), never());
        }
    }

    @Test
    public void resolvesCollectionMembersInEachDiscoveryMode() throws Exception {
        Font inter = FontFixture.inter().font();
        for (String suffix : Arrays.asList(".ttc", ".otc")) {
            Path file = FontFixture.collection(temporary.newFile("both" + suffix).toPath(),
                    FontFixture.gentium(), FontFixture.inter());
            Path direct = FontFixture.collection(temporary.newFile("direct" + suffix).toPath(), FontFixture.gentium());
            List<Font> available = Arrays.asList(font, inter);
            SvgExportFonts javaOnly = new SvgExportFonts(available, () -> {
                throw new AssertionError("Unexpected directory search");
            }, requested -> located(file, requested), () -> "JAVA");
            assertThat(javaOnly.findOriginal(inter).javaFont.getPSName()).isEqualTo(inter.getPSName());
            Font composite = reportingName(inter, inter.getFontName(Locale.ROOT));
            SvgExportFonts wrapped = new SvgExportFonts(available, Collections::emptyList,
                    request -> located(file, inter), () -> "JAVA");
            assertThat(wrapped.findOriginal(composite).bytes).isEqualTo(FontFixture.inter().standalone());

            SvgExportFonts directories = new SvgExportFonts(available, () -> Collections.singleton(file.toUri()),
                    requested -> { throw new AssertionError("Unexpected Java lookup"); }, () -> "DIRECTORY");
            assertThat(directories.findOriginal(font)).isNotNull();

            for (Optional<Path> other : Arrays.asList(Optional.of(direct), Optional.<Path>empty())) {
                AtomicInteger scans = new AtomicInteger();
                SvgExportFonts uut = new SvgExportFonts(available, () -> {
                    scans.incrementAndGet();
                    return Arrays.asList(direct.toUri(), file.toUri());
                }, requested -> requested == font ? located(direct, font)
                        : other.map(path -> new LocatedFont(path, requested.getPSName())), () -> "AUTO");
                SvgExportFonts.Face exact = uut.findOriginal(font);
                assertThat(exact).isNotNull();
                assertThat(scans.get()).isZero();
                assertThat(uut.findOriginal(inter)).isNotNull();
                assertThat(uut.findOriginal(font)).isSameAs(exact);
                assertThat(scans.get()).isEqualTo(1);
            }
        }
    }

    @Test
    public void rejectsAmbiguousMemberNames() throws Exception {
        Font inter = FontFixture.inter().font();
        List<Font> available = Arrays.asList(font, inter);
        FontFixture restricted = FontFixture.gentium().embeddingFlags(2);
        URI within = FontFixture.collection(temporary.newFile("within.ttc").toPath(),
                restricted, FontFixture.gentium(), FontFixture.inter()).toUri();
        URI collection = FontFixture.collection(temporary.newFile("both.ttc").toPath(),
                FontFixture.gentium(), FontFixture.inter()).toUri();
        URI standalone = fontFile("restricted.ttf", restricted.standalone());
        for (List<URI> files : Arrays.asList(Collections.singletonList(within),
                Arrays.asList(collection, standalone), Arrays.asList(standalone, collection))) {
            SvgExportFonts uut = new SvgExportFonts(files, available);
            assertThat(uut.findOriginal(font)).isNull();
            assertThat(uut.findOriginal(inter)).isNotNull();
        }
        SvgExportFonts direct = new SvgExportFonts(available, () -> Collections.singleton(collection),
                requested -> located(Paths.get(within), requested), () -> "AUTO");
        assertThat(direct.findOriginal(font)).isNull();
    }

    @Test
    public void readsSubsettingPermissionFromTheLoadedFace() throws Exception {
        for (int flags : new int[]{0, 0x0008, 0x0100, 0x0108, 0x0102, 0x0300}) {
            FontFixture selected = FontFixture.gentium().embeddingFlags(flags);
            Path standalone = Files.write(temporary.newFile(flags + ".ttf").toPath(), selected.standalone());
            Path collection = FontFixture.collection(temporary.newFile(flags + ".ttc").toPath(),
                    FontFixture.inter(), selected);
            for (Path file : Arrays.asList(standalone, collection)) {
                SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font));
                SvgExportFonts.Face face = uut.findOriginal(font);
                if (flags == 0x0102 || flags == 0x0300)
                    assertThat(face).as(file.toString()).isNull();
                else {
                    assertThat(face).as(file.toString()).isNotNull();
                    assertThat(face.allowsSubsetting).as(file.toString()).isEqualTo(flags == 0 || flags == 8);
                }
            }
        }
    }

    @Test
    public void rechecksSubsettingPermissionAfterDiscovery() throws Exception {
        Path file = temporary.newFile("changed.ttc").toPath();
        FontFixture.collection(file, FontFixture.gentium().embeddingFlags(8));
        SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font));
        assertThat(uut.replacementFamilies()).containsExactly(font.getFamily());

        FontFixture.collection(file, FontFixture.gentium().embeddingFlags(0x0108));

        assertThat(uut.findOriginal(font).allowsSubsetting).isFalse();
    }

    @Test
    public void neverBypassesCollectionEmbeddingRestrictions() throws Exception {
        FontFixture missing = FontFixture.gentium();
        missing.tables.remove("OS/2");
        FontFixture invalidWeight = FontFixture.gentium();
        invalidWeight.table("OS/2").putShort(4, (short) 1001);
        URI valid = fontFile("valid.ttf", gentium);
        for (FontFixture rejected : Arrays.asList(FontFixture.gentium().embeddingFlags(2),
                FontFixture.gentium().embeddingFlags(512), missing, invalidWeight)) {
            Path file = FontFixture.collection(temporary.newFolder().toPath().resolve("restricted.ttc"), rejected);
            for (String mode : Arrays.asList("DIRECTORY", "JAVA", "AUTO")) {
                SvgExportFonts uut = new SvgExportFonts(Collections.singleton(font),
                        () -> Collections.singleton("DIRECTORY".equals(mode) ? file.toUri() : valid),
                        requested -> located(file, requested), () -> mode);
                assertThat(uut.replacementFamilies()).isEmpty();
                assertThat(uut.findOriginal(font)).isNull();
                assertThat(uut.findOriginal(font.deriveFont(Font.BOLD))).isNull();
            }
        }
        Path regular = FontFixture.collection(temporary.newFile("regular.ttc").toPath(), FontFixture.gentium());
        SvgExportFonts uut = new SvgExportFonts(Collections.singleton(regular.toUri()), Collections.singleton(font));
        Font bold = font.deriveFont(Font.BOLD);
        assertThat(uut.findOriginal(bold)).isSameAs(uut.findOriginal(font));
        assertThat(uut.findOriginal(bold).derive(bold).isBold()).isTrue();
    }

    @Test
    public void preservesEmbeddingFlagsWhenCorrectingStandaloneNames() throws Exception {
        for (int flags : new int[]{8, 0x0108}) {
            byte[] original = FontFixture.macNameGentium().embeddingFlags(flags).standalone();
            byte[] expected = FontFixture.compatibleGentium().embeddingFlags(flags).standalone();
            Path file = Paths.get(fontFile("mac" + flags + ".ttf", original));
            SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font));

            SvgExportFonts.Face face = uut.findOriginal(font);

            assertThat(face.bytes).isEqualTo(expected);
            assertThat(face.allowsSubsetting).isEqualTo(flags == 8);
            assertThat(face.javaFont.getPSName()).isEqualTo(font.getPSName());
            assertThat(TestFonts.checksum(ByteBuffer.wrap(face.bytes), 0, face.bytes.length)).isEqualTo(0xb1b0afba);
            TestFonts.assertSameGlyphs(gentium, face.bytes);
            assertThat(Files.readAllBytes(file)).isEqualTo(original);
        }
    }

    @Test
    public void rejectsUnprovenStandaloneNames() throws Exception {
        FontFixture conflicting = FontFixture.macNameGentium();
        ByteBuffer names = conflicting.table("name");
        names.putLong(18, names.getLong(6));
        FontFixture invalid = FontFixture.macNameGentium();
        invalid.table("name").putShort(16, (short) 65535);
        assertThat(catalog("conflict.ttf", conflicting.standalone()).findOriginal(font)).isNull();
        assertThat(catalog("invalid.ttf", invalid.standalone()).findOriginal(font)).isNull();
        assertThat(catalog("different.otf", FontFixture.inter().standalone()).findOriginal(font)).isNull();
        assertThat(catalog("original.ttf", gentium).findOriginal(font).bytes).isEqualTo(gentium);
    }

    private Optional<LocatedFont> located(Path path, Font physical) {
        return Optional.of(new LocatedFont(path, physical.getPSName()));
    }

    private Font reportingName(Font original, String reportedName) {
        return new Font(original) {
            @Override
            public String getPSName() {
                return reportedName;
            }
        };
    }

    @Test
    public void prefersThePhysicalFaceOfACompositeRequest() throws Exception {
        Path file = Paths.get(fontFile("regular.ttf", gentium));
        Font inter = FontFixture.inter().font();
        Font styled = font.deriveFont(Font.BOLD, 21f).deriveFont(AffineTransform.getScaleInstance(1.2, 1));
        Font composite = reportingName(styled, inter.getPSName());

        for (String mode : Arrays.asList("JAVA", "AUTO")) {
            List<Font> requests = new ArrayList<>();
            SvgExportFonts fonts = new SvgExportFonts(Arrays.asList(font, inter), () -> {
                throw new AssertionError("Unexpected directory search");
            }, request -> {
                requests.add(request);
                return located(file, font);
            }, () -> mode);
            SvgExportText text = new SvgExportText(fonts, "");

            Font resolved = text.resolve(composite);

            assertThat(requests).hasSize(1);
            assertThat(requests.get(0)).isSameAs(composite);
            assertThat(resolved.getPSName()).isEqualTo(font.getPSName());
            assertThat(resolved.getStyle()).isEqualTo(styled.getStyle());
            assertThat(resolved.getSize2D()).isEqualTo(styled.getSize2D());
            assertThat(resolved.getTransform()).isEqualTo(styled.getTransform());
            assertThat(text.face(resolved).bytes).isEqualTo(gentium);
            assertThat(text.face(resolved)).isSameAs(fonts.findOriginal(font));
        }
    }

    @Test
    public void preservesEmbeddingRestrictionsForCompositeFonts() throws Exception {
        Path collection = FontFixture.collection(temporary.newFile("restricted.ttc").toPath(),
                FontFixture.gentium().embeddingFlags(2));
        Path allowed = Paths.get(fontFile("allowed.ttf", gentium));
        Path replacement = Paths.get(fontFile("inter.otf", DynamicSvgTestMap.bundledFontBytes("Inter-Regular.otf")));
        Font inter = loadFont(replacement);
        Font composite = reportingName(font, font.getFontName(Locale.ROOT));
        for (String mode : Arrays.asList("JAVA", "AUTO", "DIRECTORY")) {
            Path indexed = "DIRECTORY".equals(mode) ? collection : allowed;
            SvgExportFonts fonts = new SvgExportFonts(Arrays.asList(font, inter),
                    () -> Arrays.asList(indexed.toUri(), replacement.toUri()),
                    request -> request == inter ? located(replacement, inter) : located(collection, font), () -> mode);

            assertThat(fonts.findOriginal(composite)).isNull();
            SvgExportText withoutReplacement = new SvgExportText(fonts, "");
            assertThat(withoutReplacement.resolve(composite)).isSameAs(composite);
            assertThat(withoutReplacement.canExportAsText(composite, "alpha")).isFalse();
            SvgExportText withReplacement = new SvgExportText(fonts, inter.getFamily());
            assertThat(withReplacement.resolve(composite).getPSName()).isEqualTo(inter.getPSName());
        }
    }

    @Test
    public void keepsDistinctPhysicalFilesWithTheSameNameSeparate() throws Exception {
        Path full = Paths.get(fontFile("full.ttf", withEmbeddingFlags(0x0108)));
        Path subset = Paths.get(fontFile("subset.ttf", withEmbeddingFlags(8)));
        Font first = reportingName(font, font.getFontName(Locale.ROOT));
        Font second = reportingName(font, first.getPSName());
        for (List<Font> order : Arrays.asList(Arrays.asList(first, second), Arrays.asList(second, first))) {
            SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font), Collections::emptyList,
                    request -> located(request == first ? full : subset, font), () -> "JAVA");

            for (Font request : order) {
                SvgExportFonts.Face face = fonts.findOriginal(request);
                assertThat(face.allowsSubsetting).isEqualTo(request == second);
                assertThat(face.bytes).isEqualTo(Files.readAllBytes(request == first ? full : subset));
            }
        }
    }

    @Test
    public void resolvesCompositeFontsByPhysicalFullName() throws Exception {
        URI file = fontFile("regular.ttf", gentium);
        Font composite = reportingName(font, font.getFontName(Locale.ROOT));
        assertThat(composite.getPSName()).isNotEqualTo(font.getPSName());

        for (String mode : Arrays.asList("AUTO", "DIRECTORY")) {
            SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font), () -> Collections.singleton(file),
                    request -> Optional.empty(), () -> mode);
            SvgExportFonts.Face physical = fonts.findOriginal(font);
            assertThat(physical).isNotNull();
            assertThat(fonts.findOriginal(composite)).isSameAs(physical);
            assertThat(fonts.findOriginal(reportingName(font, "Unknown"))).isNull();
        }
    }

    @Test
    public void rejectsAmbiguousCompositeFontMatches() throws Exception {
        URI file = fontFile("regular.ttf", gentium);
        Font composite = reportingName(font, font.getFontName(Locale.ROOT));
        Font other = reportingName(font, "OtherFace");
        for (List<Font> inventory : Arrays.asList(Arrays.asList(font, other), Arrays.asList(other, font))) {
            SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(file), inventory);
            assertThat(fonts.findOriginal(composite)).isNull();
            assertThat(fonts.findOriginal(font)).isNotNull();
        }
        SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(file), Collections.singleton(font));
        assertThat(fonts.findOriginal(reportingName(FontFixture.inter().font(), composite.getPSName()))).isNull();
        Font known = reportingName(font, composite.getPSName());
        SvgExportFonts exact = new SvgExportFonts(Collections.singleton(file), Arrays.asList(font, known));
        assertThat(exact.findOriginal(composite)).isNull();
    }

    @Test
    public void keepsHeavyFacesWithoutAddingBold() throws Exception {
        for (int weight : new int[]{599, 600, 700}) {
            FontFixture face = FontFixture.gentium().weight(weight);
            URI standalone = fontFile(weight + ".ttf", face.standalone());
            URI member = FontFixture.collection(temporary.newFile(weight + ".ttc").toPath(), face).toUri();
            for (URI file : Arrays.asList(standalone, member)) {
                SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file), Collections.singleton(font));
                Font bold = font.deriveFont(Font.BOLD);
                SvgExportFonts.Face plain = uut.findOriginal(font);
                assertThat(uut.findOriginal(bold)).isSameAs(plain);
                assertThat(plain.syntheticStyle(font)).isZero();
                assertThat(plain.derive(bold).isBold()).isEqualTo(weight < 600);
                assertThat(uut.replacementFamilies()).isEmpty();
            }
        }
    }

    @Test
    public void recoversUprightFacesForReversibleItalicRequests() throws Exception {
        SvgExportFonts uut = catalog("regular.ttf", gentium);
        for (int style : new int[]{Font.ITALIC, Font.BOLD | Font.ITALIC}) {
            Font upright = font.deriveFont(style & ~Font.ITALIC, 25f);
            Font requested = derivedItalic(upright, "TemporarySlant", "TemporarySlant");
            SvgExportFonts.Face face = uut.findOriginal(requested);
            assertThat(face).isSameAs(uut.findOriginal(font));
            assertThat(face.derive(requested).getStyle()).isEqualTo(style);
            assertThat(face.derive(requested).getSize()).isEqualTo(25);
            assertThat(uut.findOriginal(font.deriveFont(style))).isSameAs(face);
        }
    }

    private Font derivedItalic(Font upright, String requestedName, String restoredName) {
        int style = upright.getStyle() | Font.ITALIC;
        Font italic = upright.deriveFont(style);
        Font base = mock(Font.class, delegatesTo(upright));
        Font requested = mock(Font.class, delegatesTo(italic));
        Font restored = mock(Font.class, delegatesTo(italic));
        doReturn(requestedName).when(requested).getPSName();
        doReturn(restoredName).when(restored).getPSName();
        doReturn(base).when(requested).deriveFont(upright.getStyle());
        doReturn(restored).when(base).deriveFont(style);
        return requested;
    }

    @Test
    public void rejectsUnverifiedItalicDerivations() throws Exception {
        SvgExportFonts uut = catalog("regular.ttf", gentium);
        assertThat(uut.findOriginal(derivedItalic(font, "Temporary", "Different"))).isNull();
        Font otherFamily = derivedItalic(font, "Temporary", "Temporary");
        doReturn("Different family").when(otherFamily).getFamily();
        assertThat(uut.findOriginal(otherFamily)).isNull();
        SvgExportFonts restricted = catalog("restricted.ttf", withEmbeddingFlags(2));
        assertThat(restricted.findOriginal(derivedItalic(font, "Temporary", "Temporary"))).isNull();

        Font italic = FontFixture.italic().font();
        Font known = derivedItalic(font, italic.getPSName(), italic.getPSName());
        SvgExportFonts unavailable = new SvgExportFonts(Collections.singleton(fontFile("eligible.ttf", gentium)),
                Arrays.asList(font, italic));
        assertThat(unavailable.findOriginal(known)).isNull();
    }

    @Test
    public void rechecksTheSelectedMemberBeforeEmbedding() throws Exception {
        FontFixture changedFormat = FontFixture.gentium();
        changedFormat.signature = 0x4f54544f;
        FontFixture changedStyle = FontFixture.gentium();
        changedStyle.table("OS/2").putShort(4, (short) 700);
        Path file = temporary.newFile("mutable.otc").toPath();
        for (FontFixture changed : Arrays.asList(changedFormat, changedStyle, FontFixture.other(),
                FontFixture.gentium().embeddingFlags(2))) {
            FontFixture.collection(file, FontFixture.inter(), FontFixture.gentium());
            SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font));
            assertThat(uut.replacementFamilies()).containsExactly(font.getFamily());

            FontFixture.collection(file, FontFixture.gentium(), changed);
            assertThat(uut.findOriginal(font)).isNull();
            FontFixture.collection(file, FontFixture.inter(), FontFixture.gentium());
            assertThat(uut.findReplacement(font.getFamily(), Font.PLAIN)).isNull();
            assertThat(new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font))
                    .findOriginal(font)).isNotNull();
        }
    }

    @Test
    public void selectsTheMatchingCollectionStyleOrRegular() throws Exception {
        Font regular = FontFixture.inter().font();
        Font italic = FontFixture.italic().font();
        Path file = FontFixture.collection(temporary.newFile("styles.otc").toPath(),
                FontFixture.italic(), FontFixture.inter());
        SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()), Arrays.asList(regular, italic));
        assertThat(uut.findReplacement(regular.getFamily(), Font.PLAIN).javaFont.getPSName())
                .isEqualTo(regular.getPSName());
        assertThat(uut.findReplacement(regular.getFamily(), Font.ITALIC).javaFont.getPSName())
                .isEqualTo(italic.getPSName());
        assertThat(uut.findReplacement(regular.getFamily(), Font.BOLD).javaFont.getPSName())
                .isEqualTo(regular.getPSName());
        Font both = regular.deriveFont(Font.BOLD | Font.ITALIC);
        SvgExportFonts.Face partial = uut.findReplacement(regular.getFamily(), both.getStyle());
        assertThat(partial).isSameAs(uut.findOriginal(italic.deriveFont(Font.ITALIC)));
        assertThat(partial.syntheticStyle(both)).isEqualTo(Font.BOLD);
    }

    @Test
    public void findsBothCollectionSuffixesInFontDirectories() throws Exception {
        Path runtime = temporary.newFolder().toPath();
        Path user = temporary.newFolder().toPath();
        Path nested = Files.createDirectories(runtime.resolve("lib/fonts/subdir"));
        Path fonts = Files.createDirectories(user.resolve("fonts"));
        Path ttc = FontFixture.collection(nested.resolve("faces.TtC"), FontFixture.gentium());
        Path otc = FontFixture.collection(fonts.resolve("faces.OTC"), FontFixture.inter());
        Files.createFile(Files.createDirectories(fonts.resolve(".hidden")).resolve("ignored.otc"));
        Files.createFile(fonts.resolve("ignored.txt"));
        List<URI> files = new ArrayList<>();

        DirectoryFontFileLocator.addDirectories(files, "Linux", runtime.toString(), null, key -> user.toString());

        assertThat(files).containsExactlyInAnyOrder(ttc.toUri(), otc.toUri());
    }

    @Test
    public void keepsOnlyFacesAvailableToJava() throws Exception {
        byte[] controls = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font controlsFont = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(controls));
        URI gentiumFile = fontFile("gentium.ttf", gentium);
        URI controlsFile = fontFile("listcontrols.ttf", controls);

        SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(gentiumFile, controlsFile), Collections.singleton(font));

        assertThat(catalog.replacementFamilies()).containsExactly(font.getFamily());
        assertThat(catalog.findOriginal(font)).isNotNull();
        assertThat(catalog.findOriginal(controlsFont)).isNull();
        assertThat(catalog.findReplacement(controlsFont.getFamily(), Font.PLAIN)).isNull();
    }

    @Test
    public void readsFullBytesOnlyForTheRequestedFace() throws Exception {
        byte[] controls = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font controlsFont = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(controls));
        URI gentiumFile = fontFile("gentium.ttf", gentium);
        URI controlsFile = fontFile("listcontrols.ttf", controls);
        try (MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(gentiumFile, controlsFile),
                    Arrays.asList(font, controlsFont));
            assertThat(catalog.replacementFamilies()).containsExactlyInAnyOrder(font.getFamily(), controlsFont.getFamily());
            files.verify(() -> Files.readAllBytes(any(Path.class)), never());

            SvgExportFonts.Face face = catalog.findOriginal(font);
            SvgExportFonts.Face repeated = catalog.findOriginal(font.deriveFont(18f));

            assertThat(face).isNotNull();
            assertThat(face.bytes).isEqualTo(gentium);
            assertThat(repeated).isSameAs(face);
            files.verify(() -> Files.readAllBytes(Paths.get(gentiumFile)));
            files.verify(() -> Files.readAllBytes(Paths.get(controlsFile)), never());
        }
    }

    @Test
    public void rejectsAFileThatChangesAfterDiscovery() throws Exception {
        URI file = fontFile("gentium.ttf", gentium);
        SvgExportFonts catalog = new SvgExportFonts(Collections.singleton(file), Collections.singleton(font));
        assertThat(catalog.replacementFamilies()).containsExactly(font.getFamily());
        Files.write(Paths.get(file), withEmbeddingFlags(2));

        assertThat(catalog.findOriginal(font)).isNull();
        Files.write(Paths.get(file), gentium);
        assertThat(catalog.findReplacement(font.getFamily(), Font.PLAIN)).isNull();
        assertThat(new SvgExportFonts(Collections.singleton(file), Collections.singleton(font)).findOriginal(font)).isNotNull();
    }

    @Test
    public void embedsMatchingFaceBytesOnlyOnce() throws Exception {
        byte[] wholeFont = withEmbeddingFlags(256);
        SvgExportText export = new SvgExportText(catalog("whole.ttf", wholeFont), "");
        Font largeRequest = font.deriveFont(18f).deriveFont(AffineTransform.getScaleInstance(1.2, 1));

        Font small = export.resolve(font);
        Font large = export.resolve(largeRequest);

        assertThat(large.getTransform()).isEqualTo(largeRequest.getTransform());
        assertThat(large.getSize2D()).isEqualTo(18f);
        assertThat(export.embeddedFamily(small)).isEqualTo("export-font-0");
        assertThat(export.embeddedFamily(large)).isEqualTo("export-font-0");
        assertThat(export.fontFaces().get("export-font-0").bytes).isEqualTo(wholeFont);
        assertThat(export.fontFaces()).hasSize(1);
    }

    @Test
    public void rejectsUnembeddableFaces() throws Exception {
        URI allowed = fontFile("gentium.ttf", gentium);
        URI another = fontFile("whole.ttf", withEmbeddingFlags(256));
        SvgExportFonts valid = new SvgExportFonts(Arrays.asList(allowed, allowed), Collections.singleton(font));
        assertThat(valid.findOriginal(font)).isNotNull();
        assertThat(valid.findOriginal(new Font(Font.SANS_SERIF, Font.PLAIN, 12))).isNull();
        SvgExportFonts restricted = catalog("restricted.ttf", withEmbeddingFlags(2));
        assertThat(restricted.findOriginal(font.deriveFont(Font.BOLD))).isNull();
        assertThat(new SvgExportFonts(Arrays.asList(allowed, another), Collections.singleton(font)).findOriginal(font)).isNull();
        assertThat(restricted.findOriginal(font)).isNull();
        assertThat(catalog("bitmap.ttf", withEmbeddingFlags(512)).findOriginal(font)).isNull();
        assertThat(catalog("unsupported.ttf", "ttcfunsupported".getBytes(StandardCharsets.US_ASCII)).findOriginal(font)).isNull();
        URI missing = temporary.getRoot().toPath().resolve("missing.ttf").toUri();
        assertThat(new SvgExportFonts(Collections.singleton(missing), Collections.singleton(font)).findOriginal(font)).isNull();
    }

    @Test
    public void usesMatchingReplacementFaceOrRegular() throws Exception {
        SvgExportFonts faces = catalog("gentium.ttf", gentium);
        SvgExportText export = new SvgExportText(faces, font.getFamily());
        Font boldItalic = new Font(Font.SANS_SERIF, Font.BOLD | Font.ITALIC, 25);

        Font resolved = export.resolve(boldItalic);

        assertThat(faces.replacementFamilies()).containsExactly(font.getFamily());
        assertThat(resolved.getPSName()).isEqualTo(font.getPSName());
        assertThat(resolved.getStyle()).isEqualTo(Font.BOLD | Font.ITALIC);
        assertThat(export.resolve(resolved)).isSameAs(resolved);
        assertThat(resolved.getSize()).isEqualTo(25);
    }

    @Test
    public void doesNotRejectAnEmbeddableFaceWithMissingGlyphs() throws Exception {
        SvgExportText export = new SvgExportText(catalog("gentium.ttf", gentium), font.getFamily());
        String missing = "\uD83E\uDD84";

        Font original = export.resolve(font);
        Font replacement = export.resolve(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        assertThat(original.canDisplayUpTo(missing)).isZero();
        assertThat(replacement.canDisplayUpTo(missing)).isZero();
        assertThat(export.embeddedFamily(original)).isEqualTo(export.embeddedFamily(replacement)).isNotNull();
    }

    @Test
    public void keepsOnlyDisplayablePdfRunsSelectable() throws Exception {
        SvgExportText uut = SvgExportText.forPdf(catalog("gentium.ttf", gentium), font.getFamily());
        Font original = uut.resolve(font);
        Font replacement = uut.resolve(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        for (Font resolved : Arrays.asList(original, replacement)) {
            assertThat(uut.canExportAsText(resolved, "alpha")).isTrue();
            assertThat(uut.canExportAsText(resolved, "aQa")).isFalse();
        }
    }

    @Test
    public void usesAutomaticLookupByDefault() throws Exception {
        Path file = Paths.get(fontFile("gentium.ttf", gentium));
        List<URI> runtimeFiles = runtimeFonts();
        List<Supplier<String>> modes = Arrays.asList(() -> null, () -> "unknown", () -> "AUTO",
                () -> { throw new SecurityException(); });
        for (Supplier<String> mode : modes) {
            SvgExportFonts direct = new SvgExportFonts(Collections.singleton(font),
                    () -> { throw new AssertionError("Unexpected directory search"); }, f -> located(file, f), mode);
            assertThat(direct.findOriginal(font).bytes).isEqualTo(gentium);

            SvgExportFonts fallback = new SvgExportFonts(Collections.singleton(font), () -> runtimeFiles,
                    f -> Optional.empty(), mode);
            assertThat(fallback.findOriginal(font).bytes).isEqualTo(gentium);
        }
    }

    @Test
    public void explicitDirectoryLookupSkipsJava() throws Exception {
        List<URI> files = runtimeFonts();
        SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font), () -> files,
                f -> { throw new AssertionError("Unexpected Java lookup"); }, () -> "DIRECTORY");
        assertThat(fonts.findOriginal(font).bytes).isEqualTo(gentium);
    }

    private List<URI> runtimeFonts() throws Exception {
        Path runtime = temporary.newFolder().toPath();
        Files.write(Files.createDirectories(runtime.resolve("lib/fonts")).resolve("Gentium.ttf"), gentium);
        List<URI> files = new ArrayList<>();
        DirectoryFontFileLocator.addDirectories(files, "Mac OS X", runtime.toString(), null, key -> null);
        return files;
    }

    @Test
    public void javaOnlyLookupNeverScansDirectories() throws Exception {
        Path file = Paths.get(fontFile("gentium.ttf", gentium));
        for (Optional<Path> result : Arrays.asList(Optional.of(file), Optional.<Path>empty())) {
            SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font),
                    () -> { throw new AssertionError("Unexpected directory search"); }, f -> result.map(path -> new LocatedFont(path, f.getPSName())), () -> "JAVA");
            SvgExportFonts.Face face = fonts.findOriginal(font);
            if (result.isPresent())
                assertThat(face.bytes).isEqualTo(gentium);
            else {
                assertThat(face).isNull();
                assertThat(fonts.findOriginal(reportingName(font, font.getFontName(Locale.ROOT)))).isNull();
            }
            assertThat(fonts.findReplacement(font.getFamily(), Font.PLAIN) != null).isEqualTo(result.isPresent());
            assertThat(fonts.replacementFamilies().contains(font.getFamily())).isEqualTo(result.isPresent());
        }
    }

    @Test
    public void automaticLookupBuildsTheDirectoryIndexOnlyOnAMiss() throws Exception {
        Path file = Paths.get(fontFile("gentium.ttf", gentium));
        URI duplicate = fontFile("duplicate.ttf", gentium);
        URI inter = fontFile("regular.otf", DynamicSvgTestMap.bundledFontBytes("Inter-Regular.otf"));
        URI controls = fontFile("controls.ttf", DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf"));
        Font regular = loadFont(Paths.get(inter));
        Font symbols = loadFont(Paths.get(controls));
        AtomicInteger scans = new AtomicInteger();
        SvgExportFonts fonts = new SvgExportFonts(Arrays.asList(font, regular, symbols), () -> {
            scans.incrementAndGet();
            return Arrays.asList(file.toUri(), duplicate, inter, controls);
        }, f -> f == symbols ? Optional.empty() : located(file, f), () -> "AUTO");

        SvgExportFonts.Face exact = fonts.findOriginal(font);
        assertThat(exact.bytes).isEqualTo(gentium);
        assertThat(scans.get()).isZero();
        assertThat(fonts.findOriginal(regular).javaFont.getPSName()).isEqualTo(regular.getPSName());
        assertThat(fonts.findOriginal(symbols)).isNotNull();
        assertThat(fonts.findOriginal(font)).isSameAs(exact);
        assertThat(scans.get()).isEqualTo(1);
    }

    @Test
    public void appliesEmbeddingRestrictionsInEveryMode() throws Exception {
        URI valid = fontFile("valid.ttf", gentium);
        URI restricted = fontFile("restricted.ttf", withEmbeddingFlags(2));
        URI unsupported = fontFile("invalid.ttf", new byte[8]);
        for (String mode : Arrays.asList("DIRECTORY", "JAVA", "AUTO")) {
            for (URI rejected : Arrays.asList(restricted, unsupported)) {
                SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font),
                        () -> Collections.singleton("DIRECTORY".equals(mode) ? rejected : valid),
                        f -> located(Paths.get(rejected), f), () -> mode);
                assertThat(fonts.findOriginal(font)).isNull();
                assertThat(fonts.findOriginal(font.deriveFont(Font.BOLD))).isNull();
                assertThat(fonts.replacementFamilies()).isEmpty();
                assertThat(fonts.findReplacement(font.getFamily(), Font.PLAIN)).isNull();
            }
            SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font), () -> Collections.singleton(valid),
                    f -> located(Paths.get(valid), f), () -> mode);
            assertThat(fonts.findOriginal(font.deriveFont(Font.BOLD))).isNotNull();
        }
    }

    @Test
    public void discoversFacesInTheCurrentUsersFontDirectory() throws Exception {
        Path home = temporary.newFolder().toPath();
        Path data = temporary.newFolder().toPath();
        for (String directory : Arrays.asList("Microsoft/Windows/Fonts", "fonts", ".local/share/fonts")) {
            Path base = directory.startsWith(".") ? home : data;
            Files.write(Files.createDirectories(base.resolve(directory)).resolve("face.ttf"), gentium);
        }
        Files.write(data.resolve("beside.ttf"), gentium);
        List<URI> files = new ArrayList<>();
        DirectoryFontFileLocator.addDirectories(files, "Windows 11", null, null, key -> data.toString());
        assertThat(files).containsExactly(data.resolve("Microsoft/Windows/Fonts/face.ttf").toUri());
        assertEligible(files);
        for (String value : Arrays.asList(null, "", "relative", data.toString())) {
            files.clear();
            DirectoryFontFileLocator.addDirectories(files, "Linux", null, home.toString(), key -> value);
            Path expected = data.toString().equals(value) ? data.resolve("fonts") : home.resolve(".local/share/fonts");
            assertThat(files).containsExactly(expected.resolve("face.ttf").toUri());
            assertEligible(files);
        }
        files.clear();
        DirectoryFontFileLocator.addDirectories(files, "Mac OS X", null, home.toString(), key -> data.toString());
        assertThat(files).isEmpty();
    }

    private void assertEligible(List<URI> files) {
        SvgExportFonts fonts = new SvgExportFonts(files, Collections.singleton(font));
        assertThat(fonts.replacementFamilies()).containsExactly(font.getFamily());
        assertThat(fonts.findReplacement(font.getFamily(), Font.PLAIN)).isSameAs(fonts.findOriginal(font));
        assertThat(fonts.findOriginal(font).bytes).isEqualTo(gentium);
    }

    @Test
    public void keepsSystemFontsWhenUserFontsAreInaccessible() throws Exception {
        URI system = fontFile("system.ttf", gentium);
        List<URI> files = new ArrayList<>(Arrays.asList(system, system));
        for (String value : Arrays.asList(null, "", "relative", "invalid\0path", temporary.getRoot().toString()))
            DirectoryFontFileLocator.addDirectories(files, "Windows", null, null, key -> value);
        DirectoryFontFileLocator.addDirectories(files, "Windows", null, null, key -> { throw new SecurityException(); });
        assertEligible(files);
        Path data = temporary.newFolder().toPath();
        Files.write(Files.createDirectories(data.resolve("Microsoft/Windows/Fonts")).resolve("conflict.ttf"), gentium);
        DirectoryFontFileLocator.addDirectories(files, "Windows", null, null, key -> data.toString());
        assertThat(new SvgExportFonts(files, Collections.singleton(font)).findOriginal(font)).isNull();
    }

    private SvgExportFonts catalog(String name, byte[] bytes) throws Exception {
        return new SvgExportFonts(Collections.singleton(fontFile(name, bytes)), Collections.singleton(font));
    }

    private URI fontFile(String name, byte[] bytes) throws Exception {
        return Files.write(temporary.newFile(name).toPath(), bytes).toUri();
    }

    private byte[] withEmbeddingFlags(int flags) {
        return withEmbeddingFlags(gentium, flags);
    }

    static byte[] withEmbeddingFlags(byte[] gentium, int flags) {
        byte[] bytes = Arrays.copyOf(gentium, gentium.length);
        ByteBuffer data = ByteBuffer.wrap(bytes);
        int count = data.getShort(4) & 0xffff;
        for (int index = 0; index < count; index++) {
            int record = 12 + index * 16;
            if (data.getInt(record) == 0x4f532f32) {
                int offset = data.getInt(record + 8);
                data.putShort(offset + 8, (short) flags);
                return bytes;
            }
        }
        throw new AssertionError("Gentium has no OS/2 table");
    }
}
