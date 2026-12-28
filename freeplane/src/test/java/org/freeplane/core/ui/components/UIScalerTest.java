package org.freeplane.core.ui.components;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.BasicStroke;
import java.awt.Font;

import org.junit.Test;

public class UIScalerTest {
    @Test
    public void roundsOnlyIntegerDimensions() {
        UIScaler original = new UIScaler(1f);
        UIScaler uut = new UIScaler(1.5f);

        assertThat(uut.scale(3)).isEqualTo(5);
        assertThat(uut.scale(3f)).isEqualTo(4.5f);
        assertThat(original.scale(3)).isEqualTo(3);
        assertThat(original.scale(3f)).isEqualTo(3f);
    }

    @Test
    public void preservesFontAttributesWhenScalingFractionalSizes() {
        Font original = new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 13).deriveFont(13.5f);
        UIScaler uut = new UIScaler(1.5f);

        Font scaled = uut.scale(original);

        assertThat(scaled.getSize2D()).isEqualTo(20.25f);
        assertThat(scaled.getFamily()).isEqualTo(original.getFamily());
        assertThat(scaled.getStyle()).isEqualTo(original.getStyle());
        assertThat(original.getSize2D()).isEqualTo(13.5f);
    }

    @Test
    public void scalesDashesWithoutRescalingStrokeWidth() {
        int[] pattern = {7, 3};
        UIScaler uut = new UIScaler(1.5f);

        BasicStroke stroke = uut.createStroke(2.5f, pattern, BasicStroke.JOIN_BEVEL);

        assertThat(stroke.getDashArray()).containsExactly(10.5f, 4.5f);
        assertThat(pattern).containsExactly(7, 3);
        assertThat(stroke.getLineWidth()).isEqualTo(2.5f);
        assertThat(stroke.getEndCap()).isEqualTo(BasicStroke.CAP_BUTT);
        assertThat(stroke.getLineJoin()).isEqualTo(BasicStroke.JOIN_BEVEL);
        assertThat(stroke.getMiterLimit()).isEqualTo(1f);
        assertThat(stroke.getDashPhase()).isZero();
    }

    @Test
    public void treatsMissingAndEmptyDashPatternsAsSolid() {
        UIScaler uut = new UIScaler(1.5f);

        assertThat(uut.createStroke(2f, null, BasicStroke.JOIN_MITER).getDashArray()).isNull();
        assertThat(uut.createStroke(2f, new int[0], BasicStroke.JOIN_MITER).getDashArray()).isNull();
    }
}
