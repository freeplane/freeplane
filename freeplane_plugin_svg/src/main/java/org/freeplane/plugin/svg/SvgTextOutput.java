// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import org.freeplane.core.resources.ResourceController;

enum SvgTextOutput {
    USE_INSTALLED_FONTS,
    EMBED_FONTS,
    CONVERT_TEXT_TO_SHAPES;

    static final String PROPERTY = "org.freeplane.plugin.svg.export.svg.text_output";
    static final String LEGACY_PROPERTY = "org.freeplane.plugin.svg.export.svg.embed_fonts";

    static SvgTextOutput fromPreferences(ResourceController resources) {
        String value = resources.getProperty(PROPERTY);
        if (value != null) {
            try {
                return valueOf(value);
            } catch (IllegalArgumentException ignored) {
                // Match the first combo choice for an unrecognized value.
            }
        }
        return USE_INSTALLED_FONTS;
    }

    static SvgTextOutput fromLegacyValue(String value) {
        return Boolean.parseBoolean(value) ? EMBED_FONTS : USE_INSTALLED_FONTS;
    }

    static void migratePreference(ResourceController resources) {
        if (!resources.isPropertySetByUser(LEGACY_PROPERTY))
            return;
        if (!resources.isPropertySetByUser(PROPERTY)) {
            String value = fromLegacyValue(resources.getProperty(LEGACY_PROPERTY)).name();
            if (value.equals(resources.getProperty(PROPERTY))) {
                // setProperty skips writes when the value matches the default.
                resources.getUnsecuredProperties().setProperty(PROPERTY, value);
            } else
                resources.setProperty(PROPERTY, value);
        }
        resources.removeUserProperty(LEGACY_PROPERTY);
    }
}
