package org.freeplane.core.resources.components;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Properties;
import java.util.Set;

import javax.swing.tree.DefaultMutableTreeNode;

import org.freeplane.core.resources.ResourceController;

public final class HeadlessPreferences {
    private final OptionPanel panel;

    public HeadlessPreferences(IPropertyControl control) throws Exception {
        DefaultMutableTreeNode controls = new DefaultMutableTreeNode();
        controls.add(new DefaultMutableTreeNode(new IPropertyControlCreator() {
            @Override public String getPropertyName() { return control.getName(); }
            @Override public IPropertyControl createControl() { return control; }
        }));
        panel = new OptionPanel(null, (properties, removals) -> { });
        panelMethod("initControls", DefaultMutableTreeNode.class).invoke(panel, controls);
        panel.setProperties();
    }

    public void load(InputStream file) throws Exception {
        panelMethod("loadOptions", InputStream.class).invoke(panel, file);
    }

    public Properties settings() throws Exception {
        return (Properties) panelMethod("getOptionProperties").invoke(panel);
    }

    public void resetToDefaults() throws Exception {
        panelMethod("resetAllPropertiesToDefaults").invoke(panel);
    }

    public boolean save(ResourceController resources) throws Exception {
        Properties changes = (Properties) panelMethod("getChangedOptionProperties").invoke(panel);
        @SuppressWarnings("unchecked")
        Set<String> removals = (Set<String>) panelMethod("getUserPropertiesToRemove").invoke(panel);
        boolean changed = PreferencesDialogLauncher.applyPreferenceChanges(resources, changes, removals);
        if (changed)
            resources.saveProperties();
        return changed;
    }

    private static Method panelMethod(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        Method method = OptionPanel.class.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method;
    }
}
