package org.freeplane.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class LengthUnitTest {
    @Test
    public void keepsLengthConversionsWhenTheScalingFactorIsZeroOrNegative() {
        double originalScale = LengthUnit.pt.factor();
        Quantity<LengthUnit> twoCentimeters = new Quantity<>(2, LengthUnit.cm);
        Quantity<LengthUnit> onePixel = new Quantity<>(1, LengthUnit.px);
        double doubledWidth = 2 * twoCentimeters.toBaseUnits();
        try {
            LengthUnit.setScalingFactor(2 * originalScale);
            assertThat(twoCentimeters.toBaseUnits()).isEqualTo(doubledWidth);
            assertThat(onePixel.toBaseUnits()).isEqualTo(1);

            for (double invalidScale : new double[] {0, -1}) {
                LengthUnit.setScalingFactor(invalidScale);

                assertThat(twoCentimeters.toBaseUnits()).isEqualTo(doubledWidth);
                assertThat(onePixel.toBaseUnits()).isEqualTo(1);
            }
        } finally {
            LengthUnit.setScalingFactor(originalScale);
        }
    }
}
