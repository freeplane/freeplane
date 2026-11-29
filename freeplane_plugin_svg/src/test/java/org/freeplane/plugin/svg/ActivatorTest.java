package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.junit.Test;
import org.osgi.framework.BundleContext;

public class ActivatorTest {
    @Test
    public void suppressesFontInfoAndWarningsWhenPluginStarts() throws Exception {
        List<Logger> loggers = Arrays.asList(
                Logger.getLogger("org.apache.fop.fonts.truetype.TTFFile"),
                Logger.getLogger("org.apache.fop.complexscripts.fonts.GlyphClassTable$CoverageSetClassTable"),
                Logger.getLogger("org.apache.fontbox.ttf.GlyphSubstitutionTable"),
                Logger.getLogger("org.apache.fontbox.ttf.CmapSubtable"));
        List<Level> previousLevels = loggers.stream().map(Logger::getLevel).collect(Collectors.toList());
        try {
            loggers.forEach(logger -> logger.setLevel(Level.ALL));

            new Activator().start(mock(BundleContext.class));

            for (Logger logger : loggers) {
                assertThat(logger.isLoggable(Level.INFO)).as(logger.getName()).isFalse();
                assertThat(logger.isLoggable(Level.WARNING)).as(logger.getName()).isFalse();
                assertThat(logger.isLoggable(Level.SEVERE)).as(logger.getName()).isTrue();
            }
        } finally {
            for (int index = 0; index < loggers.size(); index++)
                loggers.get(index).setLevel(previousLevels.get(index));
        }
    }
}
