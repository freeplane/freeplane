package org.freeplane.core.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class FileUtilsTest {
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
    public void returnsLowerCaseExtensionInTurkishLocale() {
        assertThat(FileUtils.getExtension("IMAGE.GIF")).isEqualTo("gif");
    }
}
