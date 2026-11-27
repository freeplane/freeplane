package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.awt.Font;
import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Properties;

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
                    SvgReplacementFontProperty property = replacementControl();
                    HeadlessPreferences preferences = new HeadlessPreferences(property);
                    JComboBox<?> choices = (JComboBox<?>) property.getValueComponent();
                    assertThat(choices.isEditable()).isFalse();
                    assertThat(choices.getItemCount()).isEqualTo(2);
                    assertThat(choices.getItemAt(0).toString()).isEqualTo("No replacement");
                    assertThat(choices.getItemAt(1)).isEqualTo(font.getFamily());

                    choices.setSelectedIndex(1);
                    assertThat(preferences.save(resources)).isTrue();

                    ApplicationResourceController saved = loadResources(map);
                    SvgReplacementFontProperty reopened = replacementControl();
                    HeadlessPreferences reopenedPreferences = new HeadlessPreferences(reopened);
                    assertThat(reopened.getValue()).isEqualTo(font.getFamily());
                    Font logical = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
                    assertThat(SvgExportText.fromPreferences(saved).resolve(logical).getPSName()).isEqualTo(font.getPSName());

                    ((JComboBox<?>) reopened.getValueComponent()).setSelectedIndex(0);
                    assertThat(reopenedPreferences.save(saved)).isTrue();

                    ApplicationResourceController cleared = loadResources(map);
                    SvgReplacementFontProperty clearedControl = replacementControl();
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

    private SvgReplacementFontProperty replacementControl() throws Exception {
        OptionPanelBuilder options = new OptionPanelBuilder();
        try (InputStream input = getClass().getResourceAsStream("/xml/preferences.xml")) {
            assertThat(input).isNotNull();
            options.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        SvgReplacementFontProperty.register(options);
        Enumeration<?> controls = options.getRoot().preorderEnumeration();
        while (controls.hasMoreElements()) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) controls.nextElement();
            Object value = node.getUserObject();
            if (value instanceof IPropertyControlCreator && ExportVectorGraphic.SVG_EMBED_FONTS.equals(
                    ((IPropertyControlCreator) value).getPropertyName())) {
                IPropertyControlCreator replacement = (IPropertyControlCreator) node.getNextSibling().getUserObject();
                assertThat(replacement.getPropertyName()).isEqualTo(SvgExportText.REPLACEMENT_FONT);
                return (SvgReplacementFontProperty) replacement.createControl();
            }
        }
        throw new AssertionError("Missing SVG embedding option");
    }
}
