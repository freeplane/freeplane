// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.core.resources.components;

import java.util.Map;
import java.util.Properties;
import java.util.Set;

public interface IMultiPropertyControl extends IPropertyControl {
    Map<String, String> getChangedProperties();
    Set<String> getRemovedProperties();
    Map<String, String> getProperties();
    void loadProperties(Properties properties);
}
