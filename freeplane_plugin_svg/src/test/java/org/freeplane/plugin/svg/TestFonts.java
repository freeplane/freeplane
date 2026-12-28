package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

class TestFonts {
    static Font loadFont(Path file) throws IOException, FontFormatException {
        try (InputStream input = Files.newInputStream(file)) {
            return Font.createFont(Font.TRUETYPE_FONT, input);
        }
    }
}
