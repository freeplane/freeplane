// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.nio.file.Path;
import java.util.Optional;

interface FontFileLocator {
    Optional<Path> locate(Font font);
}
