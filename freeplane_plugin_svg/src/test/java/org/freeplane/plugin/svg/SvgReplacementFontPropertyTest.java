package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.awt.EventQueue;
import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JComboBox;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;

import org.freeplane.core.resources.components.HeadlessPreferences;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.features.map.NodeModel;
import org.freeplane.main.application.ApplicationResourceController;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;

import com.google.gson.JsonObject;

public class SvgReplacementFontPropertyTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void loadsSvgTextOutputFromSettingsFiles() throws Exception {
        String legacy = SvgTextOutput.LEGACY_PROPERTY;
        String current = SvgTextOutput.PROPERTY;
        String[] files = {legacy + "=true", legacy + "=false",
                legacy + "=false\n" + current + "=CONVERT_TEXT_TO_SHAPES",
                legacy + "=true\n" + current + "=unknown", current + "=USE_INSTALLED_FONTS", "other=value"};
        SvgTextOutput[] expected = {SvgTextOutput.EMBED_FONTS, SvgTextOutput.USE_INSTALLED_FONTS,
                SvgTextOutput.CONVERT_TEXT_TO_SHAPES, SvgTextOutput.USE_INSTALLED_FONTS,
                SvgTextOutput.USE_INSTALLED_FONTS, SvgTextOutput.CONVERT_TEXT_TO_SHAPES};
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                for (int i = 0; i < files.length; i++) {
                    File directory = temporary.newFolder();
                    ApplicationResourceController resources = loadResources(map, directory);
                    SvgTextOutputProperty control = SvgTextOutputProperty.create();
                    HeadlessPreferences preferences = new HeadlessPreferences(control);
                    ((JComboBox<?>) control.getValueComponent()).setSelectedIndex(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.ordinal());

                    preferences.load(new ByteArrayInputStream(files[i].getBytes(StandardCharsets.ISO_8859_1)));

                    assertThat(control.getValue()).as("loaded %s", files[i]).isEqualTo(expected[i].name());
                    assertThat(resources.getProperty(current)).isEqualTo(SvgTextOutput.EMBED_FONTS.name());
                    assertThat(resources.isPropertySetByUser(current)).isFalse();
                    assertThat(preferences.settings()).containsOnlyKeys(current);
                    assertThat(preferences.settings().getProperty(current)).isEqualTo(expected[i].name());
                    preferences.save(resources);
                    ApplicationResourceController reopened = loadResources(map, directory);
                    assertThat(reopened.getProperty(current)).isEqualTo(expected[i].name());
                    assertThat(reopened.isPropertySetByUser(legacy)).isFalse();
                }
                return null;
            });
        }
    }

    @Test
    public void migratesTheSavedEmbeddingChoiceBeforeOpeningPreferences() throws Exception {
        String[] legacyValues = {"TrUe", "false", null};
        SvgTextOutput[] expected = {SvgTextOutput.EMBED_FONTS, SvgTextOutput.USE_INSTALLED_FONTS, SvgTextOutput.EMBED_FONTS};
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                for (int i = 0; i < legacyValues.length; i++) {
                    File directory = temporary.newFolder();
                    String legacy = legacyValues[i];
                    if (legacy != null)
                        writeProfile(directory, SvgTextOutput.LEGACY_PROPERTY + "=" + legacy);
                    ApplicationResourceController resources = loadResources(map, directory);
                    Path profile = directory.toPath().resolve("auto.properties");

                    SvgPluginTestInstallation.installExports(map);
                    SvgPluginTestInstallation.installExports(map);

                    if (legacy == null)
                        assertThat(profile).doesNotExist();
                    else
                        assertThat(profile).hasContent(SvgTextOutput.LEGACY_PROPERTY + "=" + legacy);
                    SvgTextOutputProperty control = SvgTextOutputProperty.create();
                    new HeadlessPreferences(control);
                    assertThat(control.getValue()).isEqualTo(expected[i].name());
                    assertThat(resources.isPropertySetByUser(SvgTextOutput.LEGACY_PROPERTY)).isFalse();
                    assertThat(resources.isPropertySetByUser(SvgTextOutput.PROPERTY)).isEqualTo(legacy != null);
                    resources.saveProperties();
                    ApplicationResourceController reopened = loadResources(map, directory);
                    assertThat(reopened.getProperty(SvgTextOutput.PROPERTY)).isEqualTo(expected[i].name());
                    assertThat(reopened.isPropertySetByUser(SvgTextOutput.PROPERTY)).isEqualTo(legacy != null);
                    assertThat(reopened.isPropertySetByUser(SvgTextOutput.LEGACY_PROPERTY)).isFalse();
                }
                return null;
            });
        }
    }

    @Test
    public void keepsTheSavedSvgTextOutputWhenTheOldCheckboxIsPresent() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                File directory = temporary.newFolder();
                writeProfile(directory, SvgTextOutput.LEGACY_PROPERTY + "=true\n"
                        + SvgTextOutput.PROPERTY + "=CONVERT_TEXT_TO_SHAPES");
                ApplicationResourceController resources = loadResources(map, directory);

                SvgPluginTestInstallation.installExports(map);
                resources.saveProperties();

                ApplicationResourceController reopened = loadResources(map, directory);
                assertThat(reopened.getProperty(SvgTextOutput.PROPERTY)).isEqualTo("CONVERT_TEXT_TO_SHAPES");
                assertThat(reopened.isPropertySetByUser(SvgTextOutput.LEGACY_PROPERTY)).isFalse();
                return null;
            });
        }
    }

    @Test
    public void savesEachSvgTextOutputWithoutChangingTheReplacement() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                ApplicationResourceController resources = loadResources(map);
                resources.setProperty(SvgExportText.REPLACEMENT_FONT, "Gentium");
                resources.saveProperties();
                IPropertyControlCreator replacement = SvgReplacementFontProperty.creator(
                        CompletableFuture.completedFuture(Collections.singletonList("Gentium")));
                for (SvgTextOutput choice : SvgTextOutput.values()) {
                    SvgTextOutputProperty control = SvgTextOutputProperty.create();
                    HeadlessPreferences preferences = new HeadlessPreferences(control);
                    JComboBox<?> combo = (JComboBox<?>) control.getValueComponent();
                    assertThat(combo.isEditable()).isFalse();
                    assertThat(combo.getItemCount()).isEqualTo(3);
                    assertThat(Arrays.asList(combo.getItemAt(0), combo.getItemAt(1), combo.getItemAt(2)))
                            .containsExactly("Use installed fonts", "Embed fonts", "Convert text to shapes");

                    combo.setSelectedIndex(choice.ordinal());
                    assertThat(preferences.save(resources)).isTrue();

                    resources = loadResources(map);
                    assertThat(resources.getProperty(SvgTextOutput.PROPERTY)).isEqualTo(choice.name());
                    SvgTextOutputProperty reopened = SvgTextOutputProperty.create();
                    new HeadlessPreferences(reopened);
                    assertThat(reopened.getValue()).isEqualTo(choice.name());
                    SvgReplacementFontProperty replacementControl = (SvgReplacementFontProperty) replacement.createControl();
                    new HeadlessPreferences(replacementControl);
                    assertThat(replacementControl.getValue()).isEqualTo("Gentium");
                    assertThat(replacementControl.getValueComponent().isEnabled()).isTrue();
                }
                SvgTextOutputProperty control = SvgTextOutputProperty.create();
                HeadlessPreferences preferences = new HeadlessPreferences(control);
                preferences.resetToDefaults();
                assertThat(preferences.save(resources)).isTrue();
                assertThat(loadResources(map).getProperty(SvgTextOutput.PROPERTY)).isEqualTo(SvgTextOutput.EMBED_FONTS.name());
                return null;
            });
        }
    }

    @Test
    public void usesInstalledFontsForAnUnknownSvgTextOutput() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn("unknown");
                NodeModel root = map.model.getRootNode();
                map.placeNode(root, 0, 0, 280, 60);
                Path svg = temporary.newFile("map.svg").toPath();
                Path html = temporary.newFile("map.html").toPath();
                try (MockedStatic<SvgExportFonts> fonts = mockStatic(SvgExportFonts.class)) {
                    new ExportSvg().export(Collections.singletonList(root), svg.toFile());
                    new ExportDynamicSvg().export(Collections.singletonList(root), html.toFile());
                    fonts.verifyNoInteractions();
                }
                assertThat(new String(Files.readAllBytes(svg), StandardCharsets.UTF_8))
                        .contains("<text").doesNotContain("@font-face");
                JsonObject manifest = DynamicSvgDocumentTest.manifest(new String(Files.readAllBytes(html), StandardCharsets.UTF_8));
                assertThat(manifest.getAsJsonArray("fontFaces")).isEmpty();
                assertThat(manifest.getAsJsonArray("nodes").get(0).getAsJsonObject().get("artwork").getAsString())
                        .contains("<text");

                SvgTextOutputProperty control = SvgTextOutputProperty.create();
                control.setValue(map.resources.getProperty(SvgTextOutput.PROPERTY));
                assertThat(control.getValue()).isEqualTo(SvgTextOutput.USE_INSTALLED_FONTS.name());
                return null;
            });
        }
    }

    @Test
    public void usesOneSavedReplacementForSvgAndPdf() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
        Path file = Files.write(temporary.newFile("gentium.ttf").toPath(), bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                try (MockedStatic<SvgExportFonts> catalog = SvgExportFontLayoutTest.fontDiscovery(file.toUri())) {
                    ApplicationResourceController resources = loadResources(map);
                    CompletableFuture<List<String>> families = CompletableFuture.completedFuture(
                            SvgExportFonts.discover().replacementFamilies());
                    IPropertyControlCreator creator = SvgReplacementFontProperty.creator(families);
                    SvgReplacementFontProperty property = (SvgReplacementFontProperty) creator.createControl();
                    HeadlessPreferences preferences = new HeadlessPreferences(property);
                    JComboBox<?> choices = (JComboBox<?>) property.getValueComponent();
                    assertThat(org.freeplane.core.util.TextUtils.getText("OptionPanel." + SvgExportText.REPLACEMENT_FONT))
                            .isEqualTo("Replacement font for SVG and PDF");
                    assertThat(choices.isEditable()).isFalse();
                    assertThat(choices.getItemCount()).isEqualTo(2);
                    assertThat(choices.getItemAt(0).toString()).isEqualTo("No replacement");
                    assertThat(choices.getItemAt(1)).isEqualTo(font.getFamily());

                    choices.setSelectedIndex(1);
                    assertThat(preferences.save(resources)).isTrue();

                    ApplicationResourceController saved = loadResources(map);
                    SvgReplacementFontProperty reopened = (SvgReplacementFontProperty) creator.createControl();
                    HeadlessPreferences reopenedPreferences = new HeadlessPreferences(reopened);
                    assertThat(reopened.getValue()).isEqualTo(font.getFamily());
                    Font logical = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
                    assertThat(SvgExportText.fromPreferences(saved).resolve(logical).getPSName()).isEqualTo(font.getPSName());

                    assertThat(SvgExportText.forPdf(SvgExportFonts.discover(), saved.getProperty(SvgExportText.REPLACEMENT_FONT, ""))
                            .resolve(logical).getPSName()).isEqualTo(font.getPSName());
                    ((JComboBox<?>) reopened.getValueComponent()).setSelectedIndex(0);
                    assertThat(reopenedPreferences.save(saved)).isTrue();

                    ApplicationResourceController cleared = loadResources(map);
                    SvgReplacementFontProperty clearedControl = (SvgReplacementFontProperty) creator.createControl();
                    new HeadlessPreferences(clearedControl);
                    assertThat(clearedControl.getValue()).isEmpty();
                    assertThat(SvgExportText.fromPreferences(cleared).resolve(logical)).isSameAs(logical);
                    assertThat(SvgExportText.forPdf(SvgExportFonts.discover(), cleared.getProperty(SvgExportText.REPLACEMENT_FONT, ""))
                            .resolve(logical)).isSameAs(logical);
                }
                return null;
            });
        }
    }

    @Test
    public void preservesUnavailableReplacementWhenPreferencesAreSavedUnchanged() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                ApplicationResourceController resources = loadResources(map);
                resources.setProperty(SvgExportText.REPLACEMENT_FONT, "Unavailable Family");
                resources.saveProperties();

                ApplicationResourceController saved = loadResources(map);
                SvgReplacementFontProperty property = new SvgReplacementFontProperty(Collections.emptyList());
                HeadlessPreferences preferences = new HeadlessPreferences(property);
                JComboBox<?> choices = (JComboBox<?>) property.getValueComponent();
                assertThat(choices.getSelectedItem()).isEqualTo("Unavailable Family");
                assertThat(property.getPossibleValues()).containsExactly("");

                assertThat(preferences.save(saved)).isFalse();

                assertThat(loadResources(map).getProperty(SvgExportText.REPLACEMENT_FONT)).isEqualTo("Unavailable Family");
                return null;
            });
        }
    }

    @Test
    public void opensPreferencesWhileReplacementFontsAreBeingDiscovered() throws Exception {
        CompletableFuture<Boolean> discoveryOnEventThread = new CompletableFuture<>();
        CountDownLatch finishDiscovery = new CountDownLatch(1);
        AtomicInteger discoveryCount = new AtomicInteger();
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            CompletableFuture<List<String>> families = map.onEdt(() ->
                    SvgReplacementFontProperty.discoverFamilies(() -> {
                        discoveryCount.incrementAndGet();
                        discoveryOnEventThread.complete(EventQueue.isDispatchThread());
                        awaitDiscoveryRelease(finishDiscovery);
                        return Collections.singletonList("Gentium");
                    }));
            assertThat(discoveryOnEventThread.get(10, TimeUnit.SECONDS)).isFalse();

            IPropertyControlCreator creator = SvgReplacementFontProperty.creator(families);
            CountDownLatch choicesUpdated = new CountDownLatch(2);
            AtomicInteger updatesOnEventThread = new AtomicInteger();
            AtomicInteger changeCount = new AtomicInteger();
            List<SvgReplacementFontProperty> opened = map.onEdt(() -> {
                ApplicationResourceController resources = loadResources(map);
                resources.setProperty(SvgExportText.REPLACEMENT_FONT, "Unavailable Family");
                resources.saveProperties();
                SvgReplacementFontProperty cleared = (SvgReplacementFontProperty) creator.createControl();
                SvgReplacementFontProperty kept = (SvgReplacementFontProperty) creator.createControl();
                new HeadlessPreferences(cleared);
                new HeadlessPreferences(kept);
                assertThat(cleared.getValue()).isEqualTo("Unavailable Family");
                assertThat(cleared.getPossibleValues()).containsExactly("");
                ((JComboBox<?>) cleared.getValueComponent()).setSelectedIndex(0);
                assertThat(cleared.getValue()).isEmpty();
                List<SvgReplacementFontProperty> controls = Arrays.asList(cleared, kept);
                for (SvgReplacementFontProperty control : controls) {
                    control.addPropertyChangeListener(event -> changeCount.incrementAndGet());
                    control.getValueComponent().addPropertyChangeListener("model", event -> {
                        if (EventQueue.isDispatchThread())
                            updatesOnEventThread.incrementAndGet();
                        choicesUpdated.countDown();
                    });
                }
                return controls;
            });
            assertThat(families.isDone()).isFalse();

            finishDiscovery.countDown();
            assertThat(choicesUpdated.await(10, TimeUnit.SECONDS)).isTrue();
            assertThat(updatesOnEventThread.get()).isEqualTo(2);
            map.onEdt(() -> {
                SvgReplacementFontProperty cleared = opened.get(0);
                SvgReplacementFontProperty kept = opened.get(1);
                assertThat(cleared.getPossibleValues()).containsExactly("", "Gentium");
                assertThat(cleared.getValue()).isEmpty();
                assertThat(kept.getPossibleValues()).containsExactly("", "Gentium");
                assertThat(kept.getValue()).isEqualTo("Unavailable Family");
                assertThat(changeCount.get()).isZero();

                SvgReplacementFontProperty reopened = (SvgReplacementFontProperty) creator.createControl();
                new HeadlessPreferences(reopened);
                assertThat(reopened.getPossibleValues()).containsExactly("", "Gentium");
                assertThat(reopened.getValue()).isEqualTo("Unavailable Family");
                assertThat(discoveryCount.get()).isEqualTo(1);
                return null;
            });
        } finally {
            finishDiscovery.countDown();
        }
    }

    @Test
    public void keepsTheSavedReplacementWhenDiscoveryFails() throws Exception {
        IllegalStateException failure = new IllegalStateException("Font discovery failed");
        List<Throwable> failures = new ArrayList<>();
        CompletableFuture<List<String>> families = SvgReplacementFontProperty.discoverFamilies(() -> {
            throw failure;
        }, failures::add);
        assertThat(families.get(10, TimeUnit.SECONDS)).isEmpty();
        assertThat(failures).hasSize(1);
        assertThat(failures.get(0)).isInstanceOf(CompletionException.class).hasCause(failure);

        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                ApplicationResourceController resources = loadResources(map);
                resources.setProperty(SvgExportText.REPLACEMENT_FONT, "Saved Family");
                resources.saveProperties();
                IPropertyControlCreator creator = SvgReplacementFontProperty.creator(families);
                SvgReplacementFontProperty property = (SvgReplacementFontProperty) creator.createControl();
                HeadlessPreferences preferences = new HeadlessPreferences(property);
                assertThat(property.getValue()).isEqualTo("Saved Family");
                assertThat(property.getPossibleValues()).containsExactly("");
                assertThat(preferences.save(resources)).isFalse();

                SvgReplacementFontProperty reopened = (SvgReplacementFontProperty) creator.createControl();
                new HeadlessPreferences(reopened);
                assertThat(reopened.getValue()).isEqualTo("Saved Family");
                assertThat(reopened.getPossibleValues()).containsExactly("");
                return null;
            });
        }
    }

    private static void awaitDiscoveryRelease(CountDownLatch finishDiscovery) {
        try {
            if (!finishDiscovery.await(15, TimeUnit.SECONDS))
                throw new AssertionError("Font discovery was not released");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError(failure);
        }
    }

    private void writeProfile(File directory, String properties) throws Exception {
        Files.write(directory.toPath().resolve("auto.properties"), properties.getBytes(StandardCharsets.ISO_8859_1));
    }

    private ApplicationResourceController loadResources(DynamicSvgTestMap map) throws Exception {
        return loadResources(map, temporary.getRoot());
    }

    private ApplicationResourceController loadResources(DynamicSvgTestMap map, File directory) throws Exception {
        Properties defaults = new Properties();
        defaults.setProperty(SvgTextOutput.PROPERTY, SvgTextOutput.EMBED_FONTS.name());
        defaults.setProperty(SvgExportText.REPLACEMENT_FONT, "");
        Class<?> storeType = Class.forName("org.freeplane.main.application.ApplicationPropertyStore");
        Constructor<?> storeConstructor = storeType.getDeclaredConstructor(Properties.class, File.class, File.class);
        storeConstructor.setAccessible(true);
        Object store = storeConstructor.newInstance(defaults,
                new File(directory, "auto.properties"), new File(directory, "secrets.properties"));
        Constructor<ApplicationResourceController> controllerConstructor =
                ApplicationResourceController.class.getDeclaredConstructor(storeType);
        controllerConstructor.setAccessible(true);
        ApplicationResourceController resources = spy(controllerConstructor.newInstance(store));
        doReturn(directory.getPath()).when(resources).getFreeplaneUserDirectory();
        doReturn(map.resources.getResources()).when(resources).getResources();
        doReturn(resources).when(map.controller).getResourceController();
        return resources;
    }

    @Test
    public void registersTextOutputAndReplacementAfterPdfText() throws Exception {
        String pdfOption = "org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes";
        String path = "/preferences_structure/tabbed_pane/tab[@name='Environment']/separator[@name='export']"
                + "/boolean[@name='" + pdfOption + "']/@name";
        try (InputStream input = getClass().getResourceAsStream("/xml/preferences.xml")) {
            assertThat(input).isNotNull();
            Document preferences = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input);
            assertThat(XPathFactory.newInstance().newXPath().evaluate(path, preferences)).isEqualTo(pdfOption);
        }
        OptionPanelBuilder uut = new OptionPanelBuilder();
        uut.addTab("Environment");
        uut.addSeparator("Environment", "export", null, IndexedTree.AS_CHILD);
        uut.addBooleanProperty("Environment/export", pdfOption, IndexedTree.AS_CHILD);
        SvgTextOutputProperty.register(uut);
        SvgReplacementFontProperty.register(uut, CompletableFuture.completedFuture(Collections.emptyList()));
        Enumeration<?> controls = uut.getRoot().preorderEnumeration();
        while (controls.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) controls.nextElement();
            Object value = node.getUserObject();
            if (value instanceof IPropertyControlCreator && SvgTextOutput.PROPERTY.equals(
                    ((IPropertyControlCreator) value).getPropertyName())) {
                IPropertyControlCreator pdf = (IPropertyControlCreator) node.getPreviousSibling().getUserObject();
                assertThat(pdf.getPropertyName()).isEqualTo(pdfOption);
                IPropertyControlCreator replacement = (IPropertyControlCreator) node.getNextSibling().getUserObject();
                assertThat(replacement.getPropertyName()).isEqualTo(SvgExportText.REPLACEMENT_FONT);
                return;
            }
        }
        throw new AssertionError("Missing SVG text output");
    }
}
