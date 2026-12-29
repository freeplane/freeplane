// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.util.Locale;
import java.util.Optional;

interface FontFileLocator {
    Optional<LocatedFont> locate(Font font);

    static boolean isLogicalFamily(Font font) {
        switch (font.getFamily(Locale.ROOT).toLowerCase(Locale.ROOT)) {
        case "dialog":
        case "dialoginput":
        case "sansserif":
        case "serif":
        case "monospaced":
            return true;
        default:
            return false;
        }
    }
}
