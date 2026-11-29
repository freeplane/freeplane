package org.freeplane.core.resources.components;

@FunctionalInterface
public interface PreferencesNavigator {
    void show(String tabIdentifier, String propertyName);
}
