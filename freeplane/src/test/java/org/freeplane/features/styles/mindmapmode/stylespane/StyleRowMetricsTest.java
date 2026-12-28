package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UIScaler;
import org.junit.Test;

public class StyleRowMetricsTest {
    @Test
    public void keepsPointConversionLocalToEachScale() {
        StyleRowMetrics application = new StyleRowMetrics();
        Quantity<LengthUnit> width = new Quantity<>(4, LengthUnit.pt);
        float expected = (float) width.toBaseUnits();
        assertThat(application.pixels(width)).isEqualTo(expected);

        StyleRowMetrics uut = new StyleRowMetrics(new UIScaler(1f));
        assertThat(uut.pixels(width)).isEqualTo(4f);
        StyleRowMetrics enlarged = new StyleRowMetrics(new UIScaler(1.5f));
        assertThat(enlarged.pixels(width)).isEqualTo(6f);
        assertThat(uut.pixels(width)).isEqualTo(4f);
        assertThat(application.pixels(width)).isEqualTo(expected);
    }

    @Test
    public void keepsPixelWidthsUnscaled() {
        Quantity<LengthUnit> width = new Quantity<>(4, LengthUnit.px);
        for (float scale : new float[] {1f, 1.5f}) {
            StyleRowMetrics uut = new StyleRowMetrics(new UIScaler(scale));
            assertThat(uut.pixels(width)).isEqualTo(4f);
        }
    }
}
