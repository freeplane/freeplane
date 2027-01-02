package org.freeplane.core.resources.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.swing.JDialog;
import org.freeplane.api.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.tree.DefaultMutableTreeNode;

import org.freeplane.api.LengthUnit;
import org.freeplane.core.io.xml.XMLLocalParserFactory;
import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.freeplane.n3.nanoxml.IXMLParser;
import org.freeplane.n3.nanoxml.StdXMLReader;
import org.freeplane.n3.nanoxml.XMLElement;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class OptionPanelTest {
    private Controller previousController;
    private ResourceController resources;

    @Before
    public void setUp() {
        previousController = Controller.getCurrentController();
        resources = mock(ResourceController.class);
        ResourceBundles resourceBundles = mock(ResourceBundles.class);
        when(resources.getResources()).thenReturn(resourceBundles);
        when(resourceBundles.getResourceString("reset_to_default")).thenReturn("Use default");
        when(resources.getResource("/fonts/icons.ttf"))
                .thenReturn(getClass().getResource("/fonts/icons.ttf"));
        Controller.setCurrentController(new Controller(resources));
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void configuresResetForEveryPropertyBean() throws Exception {
        StringProperty propertyWithDefault = new StringProperty("with.default");
        propertyWithDefault.setValue("other");
        StringProperty propertyWithoutDefault = new StringProperty("without.default");
        SeparatorProperty nonPropertyControl = new SeparatorProperty("separator", "separator");
        when(resources.getDefaultProperty("with.default")).thenReturn("default");
        when(resources.getDefaultProperty("separator")).thenReturn("ignored");
        DefaultMutableTreeNode controlsTree = new DefaultMutableTreeNode();
        controlsTree.add(controlNode(propertyWithDefault));
        controlsTree.add(controlNode(propertyWithoutDefault));
        controlsTree.add(controlNode(nonPropertyControl));

        when(resources.getProperty("with.default")).thenReturn("other");
        OptionPanel optionPanel = new OptionPanel(null, (properties, removals) -> { });
        optionPanel.initControls(controlsTree);
        optionPanel.setProperties();

        PreferencePropertyResetControl resetControl = resetControl(propertyWithDefault);
        assertThat(resetControl).isNotNull();
        assertThat(resetControl(propertyWithoutDefault)).isNotNull();
        assertThat(nonPropertyControl).isNotInstanceOf(PropertyBean.class);
        verify(resources, never()).getDefaultProperty("separator");

        resetControl.decorate(propertyWithDefault.getValueComponent());
        assertThat(resetButton(resetControl).isEnabled()).isTrue();
        when(resources.getProperty("with.default")).thenReturn("default");
        optionPanel.setProperties();
        assertThat(resetButton(resetControl).isEnabled()).isFalse();
    }

    @Test
    public void resetAllRestoresDefaultsAndUnsetsOtherPropertiesWithoutWriting() throws Exception {
        StringProperty propertyAlreadyAtDefault = new StringProperty("already.default");
        propertyAlreadyAtDefault.setValue("first default");
        StringProperty propertyWithOtherValue = new StringProperty("other.value");
        propertyWithOtherValue.setValue("other");
        StringProperty propertyWithoutDefault = new StringProperty("without.default");
        propertyWithoutDefault.setValue("unchanged");
        when(resources.getDefaultProperty("already.default")).thenReturn("first default");
        when(resources.getDefaultProperty("other.value")).thenReturn("second default");
        when(resources.getProperty("already.default")).thenReturn("first default");
        when(resources.getProperty("other.value")).thenReturn("other");
        when(resources.getProperty("without.default")).thenReturn("unchanged");
        when(resources.isPropertySetByUser("already.default")).thenReturn(true);
        when(resources.isPropertySetByUser("other.value")).thenReturn(true);
        when(resources.isPropertySetByUser("without.default")).thenReturn(true);
        DefaultMutableTreeNode controlsTree = new DefaultMutableTreeNode();
        controlsTree.add(controlNode(propertyAlreadyAtDefault));
        controlsTree.add(controlNode(propertyWithOtherValue));
        controlsTree.add(controlNode(propertyWithoutDefault));
        OptionPanel.IOptionPanelFeedback feedback = mock(OptionPanel.IOptionPanelFeedback.class);
        OptionPanel optionPanel = new OptionPanel(null, feedback);
        optionPanel.initControls(controlsTree);
        optionPanel.setProperties();

        resetAllPropertiesToDefaults(optionPanel);

        assertThat(propertyAlreadyAtDefault.getValue()).isEqualTo("first default");
        assertThat(propertyAlreadyAtDefault.isUserPropertyRemovalPending()).isTrue();
        assertThat(propertyWithOtherValue.getValue()).isEqualTo("second default");
        assertThat(propertyWithOtherValue.isUserPropertyRemovalPending()).isTrue();
        assertThat(propertyWithoutDefault.getValue()).isEmpty();
        assertThat(propertyWithoutDefault.isUserPropertyRemovalPending()).isTrue();
        verify(feedback, never()).writeProperties(any(Properties.class), anySet());
    }

    private static final String WIDTH = "toolTipManager.max_tooltip_width";
    private static final String HEIGHT = "toolTipManager.max_tooltip_height";

    @Test
    public void unitlessTooltipLimitsOpenAsPixelsWithoutAnEdit() throws Exception {
        Properties defaults = new Properties();
        try (InputStream input = getClass().getResourceAsStream("/freeplane.properties")) {
            defaults.load(input);
        }
        assertThat(defaults).containsEntry(WIDTH, "10000 px").containsEntry(HEIGHT, "10000 px");

        XMLElement limits = sizeLimits();
        SwingUtilities.invokeAndWait(() -> {
            TooltipPreferences preferences = new TooltipPreferences(limits, "600", "300");
            assertThat(preferences.width.getValue()).isEqualTo("600 px");
            assertThat(preferences.height.getValue()).isEqualTo("300 px");
            for (QuantityProperty<?> limit : Arrays.asList(preferences.width, preferences.height)) {
                SpinnerNumberModel model = (SpinnerNumberModel) ((JSpinner) limit.getValueComponent()).getModel();
                assertThat(model.getMinimum()).isEqualTo(0.0);
                assertThat(model.getMaximum()).isEqualTo(100000.0);
                assertThat(model.getStepSize()).isEqualTo(0.1);
            }
            preferences.save();
            assertThat(preferences.changes).isEmpty();
            assertThat(preferences.removals).isEmpty();
        });
    }

    @Test
    public void tooltipLimitsKeepTheirUnitsAfterSavingAndReopening() throws Exception {
        XMLElement limits = sizeLimits();
        SwingUtilities.invokeAndWait(() -> {
            TooltipPreferences preferences = new TooltipPreferences(limits, "600", "300");
            changeUnitAndValue(preferences.width, LengthUnit.pt, 600, 400);
            preferences.save();
            assertThat(preferences.changes).containsOnlyKeys(WIDTH).containsEntry(WIDTH, "400 pt");

            TooltipPreferences reopened = new TooltipPreferences(limits, preferences.changes.getProperty(WIDTH), "300");
            assertThat(reopened.width.getValue()).isEqualTo("400 pt");
            changeUnitAndValue(reopened.height, LengthUnit.cm, 300, 7.5);
            reopened.save();
            assertThat(reopened.changes).containsOnlyKeys(HEIGHT).containsEntry(HEIGHT, "7.5 cm");

            TooltipPreferences resized = new TooltipPreferences(limits, "400 pt", reopened.changes.getProperty(HEIGHT));
            assertThat(resized.height.getValue()).isEqualTo("7.5 cm");
            resized.width.resetToDefault();
            assertThat(resized.width.getValue()).isEqualTo("10000 px");
            resized.save();
            assertThat(resized.removals).containsExactly(WIDTH);
            assertThat(resized.changes).isEmpty();
        });
    }

    private void changeUnitAndValue(QuantityProperty<?> limit, LengthUnit unit, int pixels, double value) {
        JSpinner spinner = (JSpinner) limit.getValueComponent();
        JComboBox<?> units = (JComboBox<?>) spinner.getParent().getComponent(1);
        units.setSelectedIndex(unit.ordinal());
        assertThat(limit.getCurrentUnit()).isEqualTo(unit);
        assertThat(limit.getQuantifiedValue().toBaseUnitsRounded()).isEqualTo(pixels);
        spinner.setValue(value);
    }

    private XMLElement sizeLimits() throws Exception {
        IXMLParser parser = XMLLocalParserFactory.createLocalXMLParser();
        try (InputStream input = getClass().getResourceAsStream("/xml/preferences.xml")) {
            parser.setReader(new StdXMLReader(input));
            XMLElement root = (XMLElement) parser.parse();
            return root.getFirstChildNamed("tabbed_pane").getChildrenNamed("tab").stream()
                    .filter(tab -> "Appearance".equals(tab.getAttribute("name", "")))
                    .flatMap(tab -> tab.getChildrenNamed("separator").stream())
                    .filter(section -> "size_limits".equals(section.getAttribute("name", "")))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing Appearance/size_limits"));
        }
    }

    private class TooltipPreferences {
        final OptionPanel panel;
        final Properties changes = new Properties();
        final Set<String> removals = new HashSet<>();
        final QuantityProperty<?> width;
        final QuantityProperty<?> height;

        TooltipPreferences(XMLElement limits, String widthValue, String heightValue) {
            when(((ResourceBundles) resources.getResources()).getResourceString(anyString()))
                    .thenAnswer(call -> call.getArgument(0));
            width = tooltipLimit(limits, WIDTH, widthValue);
            height = tooltipLimit(limits, HEIGHT, heightValue);
            DefaultMutableTreeNode tree = new DefaultMutableTreeNode();
            tree.add(controlNode(width));
            tree.add(controlNode(height));
            panel = new OptionPanel(null, (properties, removed) -> {
                changes.putAll(properties);
                removals.addAll(removed);
            });
            panel.initControls(tree);
            PropertyPane pane = new PropertyPane();
            pane.addProperty(width);
            pane.addProperty(height);
            panel.setProperties();
        }

        private QuantityProperty<?> tooltipLimit(XMLElement limits, String key, String value) {
            when(resources.getDefaultProperty(key)).thenReturn("10000 px");
            when(resources.getProperty(key)).thenReturn(value);
            when(resources.isPropertySetByUser(key)).thenReturn(true);
            XMLElement length = limits.getChildrenNamed("length").stream()
                    .filter(element -> key.equals(element.getAttribute("name", "")))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing length " + key));
            return (QuantityProperty<?>) OptionPanelBuilder.lengthCreator(key, length).createControl();
        }

        void save() {
            panel.writeChanges();
        }
    }

    @Test
    public void unchangedPropertiesAreExcludedFromPreferenceChanges() throws Exception {
        StringProperty propertyWithDefault = new StringProperty("with.default");
        StringProperty propertyWithoutDefault = new StringProperty("without.default");
        when(resources.getDefaultProperty("with.default")).thenReturn("default");
        when(resources.getProperty("with.default")).thenReturn("default");
        DefaultMutableTreeNode controlsTree = new DefaultMutableTreeNode();
        controlsTree.add(controlNode(propertyWithDefault));
        controlsTree.add(controlNode(propertyWithoutDefault));
        OptionPanel optionPanel = new OptionPanel(null, (properties, removals) -> { });
        optionPanel.initControls(controlsTree);
        optionPanel.setProperties();

        assertThat(changedOptionProperties(optionPanel)).isEmpty();

        propertyWithDefault.setValue("other");
        assertThat(changedOptionProperties(optionPanel)).containsOnlyKeys("with.default");
        assertThat(changedOptionProperties(optionPanel).getProperty("with.default")).isEqualTo("other");
    }

    @Test
    public void loadedValueCancelsPendingRemoval() throws Exception {
        StringProperty property = new StringProperty("property");
        when(resources.getDefaultProperty("property")).thenReturn("default");
        DefaultMutableTreeNode controlsTree = new DefaultMutableTreeNode();
        controlsTree.add(controlNode(property));
        when(resources.getProperty("property")).thenReturn("other");
        when(resources.isPropertySetByUser("property")).thenReturn(true);
        OptionPanel optionPanel = new OptionPanel(null, (properties, removals) -> { });
        optionPanel.initControls(controlsTree);
        optionPanel.setProperties();
        PreferencePropertyResetControl resetControl = resetControl(property);
        resetControl.decorate(property.getValueComponent());
        resetButton(resetControl).doClick();
        assertThat(property.isUserPropertyRemovalPending()).isTrue();

        loadOptions(optionPanel, "property=loaded\n");

        assertThat(property.getValue()).isEqualTo("loaded");
        assertThat(property.isUserPropertyRemovalPending()).isFalse();
    }

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void okCombinesSingleAndMultiplePropertyChanges() throws Exception {
        IMultiPropertyControl multiple = mock(IMultiPropertyControl.class);
        Map<String, String> changes = new HashMap<>();
        changes.put("added", "value");
        changes.put("registered", "edited");
        when(multiple.getChangedProperties()).thenReturn(changes);
        when(multiple.getRemovedProperties()).thenReturn(Collections.singleton("removed"));
        when(resources.isPropertyPersistedInSecretsFile("registered")).thenReturn(true);
        Properties applied = new Properties();
        Set<String> removed = new HashSet<>();
        JDialog dialog = new JDialog();
        OptionPanel panel = buildPanel(dialog, multiple, (properties, removals) -> {
            applied.putAll(properties);
            removed.addAll(removals);
        });

        loadOptions(panel, "single=changed\nadded=value\nregistered=edited\n");
        SwingUtilities.invokeAndWait(() -> dialog.getRootPane().getDefaultButton().doClick());

        Properties loaded = new Properties();
        loaded.putAll(changes);
        loaded.setProperty("single", "changed");
        verify(multiple).loadProperties(loaded);
        assertThat(applied).isEqualTo(loaded);
        assertThat(removed).containsExactly("removed");
    }

    @Test
    public void saveExcludesRegisteredSecretsFromAllControls() throws Exception {
        IMultiPropertyControl multiple = mock(IMultiPropertyControl.class);
        Map<String, String> current = new HashMap<>();
        current.put("registered", "private-value");
        current.put("unchanged", "kept");
        when(multiple.getProperties()).thenReturn(current);
        when(multiple.getChangedProperties()).thenReturn(Collections.singletonMap("registered", "private-value"));
        when(resources.isPropertyPersistedInSecretsFile("registered")).thenReturn(true);
        when(resources.isPropertyPersistedInSecretsFile("otherSecret")).thenReturn(true);
        Properties applied = new Properties();
        JDialog dialog = new JDialog();
        OptionPanel panel = buildPanel(dialog, multiple, (properties, removals) -> applied.putAll(properties));
        loadOptions(panel, "single=edited\notherSecret=another-value\n");
        File file = folder.newFile("test.freeplaneoptions");
        JFileChooser chooser = mock(JFileChooser.class);
        when(chooser.getSelectedFile()).thenReturn(file);
        when(chooser.showSaveDialog(dialog)).thenReturn(JFileChooser.APPROVE_OPTION);
        Field field = OptionPanel.class.getDeclaredField("fileChooser");
        field.setAccessible(true);
        field.set(panel, chooser);

        SwingUtilities.invokeAndWait(() -> button(dialog, "save").doClick());

        assertThat(new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1))
            .contains("single=edited", "unchanged=kept")
            .doesNotContain("registered", "private-value", "otherSecret", "another-value");
        assertThat(applied).isEmpty();
        SwingUtilities.invokeAndWait(() -> dialog.getRootPane().getDefaultButton().doClick());
        assertThat(applied).containsEntry("registered", "private-value").containsEntry("single", "edited")
            .containsEntry("otherSecret", "another-value").doesNotContainKey("unchanged");
    }

    private OptionPanel buildPanel(JDialog dialog, IMultiPropertyControl multiple,
            OptionPanel.IOptionPanelFeedback feedback) throws Exception {
        when(((ResourceBundles) resources.getResources()).getResourceString(anyString()))
            .thenAnswer(call -> call.getArgument(0));
        when(multiple.getName()).thenReturn("multiple");
        DefaultMutableTreeNode tree = new DefaultMutableTreeNode();
        tree.add(controlNode(new TabProperty("tab", "tab")));
        tree.add(controlNode(new StringProperty("single")));
        tree.add(controlNode(new StringProperty("otherSecret")));
        tree.add(controlNode(multiple));
        OptionPanel panel = new OptionPanel(dialog, feedback);
        SwingUtilities.invokeAndWait(() -> {
            panel.buildPanel(tree);
            panel.setProperties();
        });
        return panel;
    }

    private JButton button(Container parent, String label) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton && label.equals(((JButton) child).getText()))
                return (JButton) child;
            if (child instanceof Container) {
                JButton found = button((Container) child, label);
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    private DefaultMutableTreeNode controlNode(IPropertyControl control) {
        return new DefaultMutableTreeNode(new IPropertyControlCreator() {
            @Override
            public IPropertyControl createControl() {
                return control;
            }

            @Override
            public String getPropertyName() {
                return control.getName();
            }
        });
    }

    private Properties changedOptionProperties(OptionPanel optionPanel) throws Exception {
        Method method = OptionPanel.class.getDeclaredMethod("getChangedOptionProperties");
        method.setAccessible(true);
        return (Properties) method.invoke(optionPanel);
    }

    private void resetAllPropertiesToDefaults(OptionPanel optionPanel) throws Exception {
        Method method = OptionPanel.class.getDeclaredMethod("resetAllPropertiesToDefaults");
        method.setAccessible(true);
        method.invoke(optionPanel);
    }

    private void loadOptions(OptionPanel optionPanel, String content) throws Exception {
        Method method = OptionPanel.class.getDeclaredMethod("loadOptions", InputStream.class);
        method.setAccessible(true);
        method.invoke(optionPanel,
                new ByteArrayInputStream(content.getBytes(StandardCharsets.ISO_8859_1)));
    }

    private PreferencePropertyResetControl resetControl(PropertyBean property) throws Exception {
        Field field = PropertyBean.class.getDeclaredField("resetControl");
        field.setAccessible(true);
        return (PreferencePropertyResetControl) field.get(property);
    }

    private JButton resetButton(PreferencePropertyResetControl resetControl) throws Exception {
        Field field = PreferencePropertyResetControl.class.getDeclaredField("button");
        field.setAccessible(true);
        return (JButton) field.get(resetControl);
    }
}
