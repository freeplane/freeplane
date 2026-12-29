package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class SvgTextOutputTest {
    @Test
    public void recognizesEachSavedChoice() {
        for (SvgTextOutput choice : SvgTextOutput.values())
            assertThat(SvgTextOutput.fromValue(choice.name())).isEqualTo(choice);
    }

    @Test
    public void usesInstalledFontsForMissingOrUnknownValues() {
        for (String value : new String[] { null, "", "unknown", " EMBED_FONTS ", "embed_fonts" })
            assertThat(SvgTextOutput.fromValue(value)).as("saved value: %s", value)
                    .isEqualTo(SvgTextOutput.USE_INSTALLED_FONTS);
    }
}
