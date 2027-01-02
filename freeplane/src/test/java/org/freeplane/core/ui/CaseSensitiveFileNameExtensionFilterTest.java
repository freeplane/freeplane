package org.freeplane.core.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class CaseSensitiveFileNameExtensionFilterTest {
    private Locale defaultLocale;

    @Before
    public void useTurkishLocale() {
        defaultLocale = Locale.getDefault();
        Locale.setDefault(new Locale("tr"));
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    public void acceptsUpperCaseExtensionInTurkishLocale() {
        CaseSensitiveFileNameExtensionFilter filter = new CaseSensitiveFileNameExtensionFilter();
        filter.addExtension("gif");

        assertThat(filter.accept(new File("IMAGE.GIF"))).isTrue();
    }

    @Test
    public void addsUpperCaseExtensionInTurkishLocale() {
        CaseSensitiveFileNameExtensionFilter filter = new CaseSensitiveFileNameExtensionFilter();
        filter.addExtension("GIF");

        assertThat(filter.accept(new File("image.gif"))).isTrue();
    }
}
