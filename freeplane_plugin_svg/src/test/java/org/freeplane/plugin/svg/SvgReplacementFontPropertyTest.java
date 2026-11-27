package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.awt.EventQueue;
import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JComboBox;
import javax.swing.tree.DefaultMutableTreeNode;

import org.apache.fop.fonts.FontDetectorFactory;
import org.freeplane.core.resources.components.HeadlessPreferences;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.main.application.ApplicationResourceController;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

public class SvgReplacementFontPropertyTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void savesOneReplacementFontForBothSvgFormats() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
        Path file = Files.write(temporary.newFile("gentium.ttf").toPath(), bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                try (MockedStatic<FontDetectorFactory> catalog = SvgExportFontLayoutTest.fontDiscovery(file.toUri())) {
                    ApplicationResourceController resources = loadResources(map);
                    CompletableFuture<List<String>> families = CompletableFuture.completedFuture(
                            SvgExportFonts.discover().replacementFamilies());
                    IPropertyControlCreator creator = replacementControlCreator(families);
                    SvgReplacementFontProperty property = (SvgReplacementFontProperty) creator.createControl();
                    HeadlessPreferences preferences = new HeadlessPreferences(property);
                    JComboBox<?> choices = (JComboBox<?>) property.getValueComponent();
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

                    ((JComboBox<?>) reopened.getValueComponent()).setSelectedIndex(0);
                    assertThat(reopenedPreferences.save(saved)).isTrue();

                    ApplicationResourceController cleared = loadResources(map);
                    SvgReplacementFontProperty clearedControl = (SvgReplacementFontProperty) creator.createControl();
                    new HeadlessPreferences(clearedControl);
                    assertThat(clearedControl.getValue()).isEmpty();
                    assertThat(SvgExportText.fromPreferences(cleared).resolve(logical)).isSameAs(logical);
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

            IPropertyControlCreator creator = map.onEdt(() -> replacementControlCreator(families));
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
        CompletableFuture<List<String>> families = SvgReplacementFontProperty.discoverFamilies(() -> {
            throw new IllegalStateException("Font discovery failed");
        });
        assertThat(families.get(10, TimeUnit.SECONDS)).isEmpty();

        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                ApplicationResourceController resources = loadResources(map);
                resources.setProperty(SvgExportText.REPLACEMENT_FONT, "Saved Family");
                resources.saveProperties();
                IPropertyControlCreator creator = replacementControlCreator(families);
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

    private ApplicationResourceController loadResources(DynamicSvgTestMap map) throws Exception {
        File directory = temporary.getRoot();
        Properties defaults = new Properties();
        defaults.setProperty(ExportVectorGraphic.SVG_EMBED_FONTS, "true");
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

    private IPropertyControlCreator replacementControlCreator(CompletableFuture<List<String>> families) throws Exception {
        OptionPanelBuilder options = new OptionPanelBuilder();
        try (InputStream input = getClass().getResourceAsStream("/xml/preferences.xml")) {
            assertThat(input).isNotNull();
            options.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        SvgReplacementFontProperty.register(options, families);
        Enumeration<?> controls = options.getRoot().preorderEnumeration();
        while (controls.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) controls.nextElement();
            Object value = node.getUserObject();
            if (value instanceof IPropertyControlCreator && ExportVectorGraphic.SVG_EMBED_FONTS.equals(
                    ((IPropertyControlCreator) value).getPropertyName())) {
                IPropertyControlCreator replacement = (IPropertyControlCreator) node.getNextSibling().getUserObject();
                assertThat(replacement.getPropertyName()).isEqualTo(SvgExportText.REPLACEMENT_FONT);
                return replacement;
            }
        }
        throw new AssertionError("Missing SVG embedding option");
    }
}
