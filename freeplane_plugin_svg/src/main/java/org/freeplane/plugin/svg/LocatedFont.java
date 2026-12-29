// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.nio.file.Path;

final class LocatedFont {
    final Path path;
    final String postScriptName;

    LocatedFont(Path path, String postScriptName) {
        this.path = path.normalize();
        this.postScriptName = postScriptName;
    }
}
