package net.infonode.gui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assume.assumeTrue;

import java.awt.Font;

import javax.swing.text.StyleContext;

import org.junit.Test;

public class FontUtilTest {
    private static final int HOUSE_EMOJI = 0x1F3E0;

    @Test
    public void copyDisplaysCharactersFromFallbackFonts() {
        Font font = StyleContext.getDefaultStyleContext().getFont("Segoe UI", Font.PLAIN, 13);
        assumeTrue(font.canDisplay(HOUSE_EMOJI));

        assertThat(FontUtil.copy(font).canDisplay(HOUSE_EMOJI)).isTrue();
    }

    @Test
    public void copyKeepsStyleAndFractionalSize() {
        Font font = new Font(Font.DIALOG, Font.BOLD, 12).deriveFont(12.5f);

        Font copy = FontUtil.copy(font);

        assertThat(copy.getStyle()).isEqualTo(Font.BOLD);
        assertThat(copy.getSize2D()).isEqualTo(12.5f);
    }

    @Test
    public void copyOfMissingFontIsMissing() {
        assertThat(FontUtil.copy(null)).isNull();
    }
}
