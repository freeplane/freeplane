package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.view.swing.map.FoldedNodeCountBand.ORANGE;
import static org.freeplane.view.swing.map.FoldedNodeCountBand.RED;
import static org.freeplane.view.swing.map.FoldedNodeCountBand.WHITE;
import static org.freeplane.view.swing.map.FoldedNodeCountBand.YELLOW;

import org.junit.Test;

public class FoldedNodeCountBandTest {
    @Test
    public void changesAboveEachLimit() {
        assertThat(FoldedNodeCountBand.of(10, 10, 99, 999)).isEqualTo(WHITE);
        assertThat(FoldedNodeCountBand.of(11, 10, 99, 999)).isEqualTo(YELLOW);
        assertThat(FoldedNodeCountBand.of(99, 10, 99, 999)).isEqualTo(YELLOW);
        assertThat(FoldedNodeCountBand.of(100, 10, 99, 999)).isEqualTo(ORANGE);
        assertThat(FoldedNodeCountBand.of(999, 10, 99, 999)).isEqualTo(ORANGE);
        assertThat(FoldedNodeCountBand.of(1000, 10, 99, 999)).isEqualTo(RED);
    }

    @Test
    public void followsChosenLimits() {
        assertThat(FoldedNodeCountBand.of(4612, 100, 1000, 5000)).isEqualTo(ORANGE);
    }

    @Test
    public void skipsBandWithLowerLimit() {
        assertThat(FoldedNodeCountBand.of(10, 10, 5, 999)).isEqualTo(WHITE);
        assertThat(FoldedNodeCountBand.of(11, 10, 5, 999)).isEqualTo(ORANGE);
    }
}
