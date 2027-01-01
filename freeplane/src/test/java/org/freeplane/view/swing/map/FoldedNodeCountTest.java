package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.SummaryNodeFlag;
import org.junit.Test;

public class FoldedNodeCountTest {
    private final NodeModel root = new NodeModel("root", null);

    @Test
    public void countsAllDescendants() {
        NodeModel child = add(root, "child");
        add(child, "grandchild");
        add(root, "other child");

        assertThat(FoldedNodeCount.of(root).getValue()).isEqualTo(3);
    }

    @Test
    public void ignoresHiddenSummaryNodes() {
        add(root, "child");
        NodeModel summary = add(root, "");
        summary.addExtension(SummaryNodeFlag.SUMMARY);
        add(summary, "summary text");
        assertThat(summary.isHiddenSummary()).isTrue();

        assertThat(FoldedNodeCount.of(root).getValue()).isEqualTo(2);
    }

    @Test
    public void isZeroWithoutChildren() {
        assertThat(FoldedNodeCount.of(root).getValue()).isZero();
    }

    @Test
    public void abbreviatesLargeNumbers() {
        assertThat(label(999)).isEqualTo("999");
        assertThat(label(1000)).isEqualTo("1k");
        assertThat(label(4612)).isEqualTo("4.6k");
        assertThat(label(9999)).isEqualTo("9.9k");
        assertThat(label(10000)).isEqualTo("10k");
        assertThat(label(999999)).isEqualTo("999k");
        assertThat(label(1000000)).isEqualTo("1M");
        assertThat(label(1200000)).isEqualTo("1.2M");
    }

    private String label(int count) {
        return new FoldedNodeCount(count).getLabel();
    }

    private NodeModel add(NodeModel parent, String text) {
        NodeModel child = new NodeModel(text, null);
        parent.insert(child);
        return child;
    }
}
