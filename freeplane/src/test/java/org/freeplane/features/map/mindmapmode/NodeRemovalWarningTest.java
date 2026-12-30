package org.freeplane.features.map.mindmapmode;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.junit.Test;

public class NodeRemovalWarningTest {
    private final MapFake map = new MapFake();

    @Test
    public void isNotRequiredWhenLimitIsZero() {
        assertThat(NodeRemovalWarning.of(singletonList(branchOf(3)), 0).isRequired()).isFalse();
    }

    @Test
    public void isNotRequiredWhenSizeEqualsLimit() {
        assertThat(NodeRemovalWarning.of(singletonList(branchOf(3)), 3).isRequired()).isFalse();
    }

    @Test
    public void isRequiredWhenSizeExceedsLimit() {
        assertThat(NodeRemovalWarning.of(singletonList(branchOf(4)), 3).isRequired()).isTrue();
    }

    @Test
    public void countsDescendantsOfAllBranches() {
        final NodeModel foldedBranch = branchOf(4);
        foldedBranch.setFolded(true);

        assertThat(NodeRemovalWarning.of(asList(foldedBranch, branchOf(2)), 0).getNodeCount()).isEqualTo(6);
    }

    @Test
    public void doesNotCountHiddenSummaryNodes() {
        final NodeModel branch = branchOf(2);
        branch.insert(map.createGroupBeginNode());

        assertThat(NodeRemovalWarning.of(singletonList(branch), 0).getNodeCount()).isEqualTo(2);
    }

    private NodeModel branchOf(int nodeCount) {
        final NodeModel branch = map.addNode("branch");
        NodeModel parent = branch;
        for (int i = 1; i < nodeCount; i++) {
            final NodeModel child = map.createNode("descendant " + i);
            parent.insert(child);
            parent = child;
        }
        return branch;
    }
}
