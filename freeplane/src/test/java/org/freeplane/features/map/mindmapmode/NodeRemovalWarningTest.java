package org.freeplane.features.map.mindmapmode;

import static java.util.Arrays.asList;
import static java.util.Collections.emptyMap;
import static java.util.Collections.singletonList;
import static java.util.Collections.singletonMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collection;

import org.freeplane.features.filter.condition.ASelectableCondition;
import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.junit.Test;

public class NodeRemovalWarningTest {
    private final MapFake map = new MapFake();

    @Test
    public void isNotRequiredWhenLimitIsZero() {
        assertThat(warning(singletonList(branchOf(3)), 0).isRequired()).isFalse();
    }

    @Test
    public void isNotRequiredWhenSizeEqualsLimit() {
        assertThat(warning(singletonList(branchOf(3)), 3).isRequired()).isFalse();
    }

    @Test
    public void isRequiredWhenSizeExceedsLimit() {
        assertThat(warning(singletonList(branchOf(4)), 3).isRequired()).isTrue();
    }

    @Test
    public void countsDescendantsOfAllBranches() {
        final NodeModel foldedBranch = branchOf(4);
        foldedBranch.setFolded(true);

        assertThat(warning(asList(foldedBranch, branchOf(2)), 0).getNodeCount()).isEqualTo(6);
    }

    @Test
    public void doesNotCountHiddenSummaryNodes() {
        final NodeModel branch = branchOf(2);
        branch.insert(map.createGroupBeginNode());

        assertThat(warning(singletonList(branch), 0).getNodeCount()).isEqualTo(2);
    }

    @Test
    public void isRequiredWhenDescendantMatchesProtectionFilter() {
        final NodeModel foldedBranch = branchOf(3);
        foldedBranch.setFolded(true);

        final NodeRemovalWarning warning = warning(foldedBranch, "protected", matching("descendant 2"));

        assertThat(warning.containsProtectedNode()).isTrue();
        assertThat(warning.isRequired()).isTrue();
    }

    @Test
    public void isNotRequiredWhenNothingMatchesProtectionFilter() {
        assertThat(warning(branchOf(3), "protected", matching("other")).isRequired()).isFalse();
    }

    @Test
    public void isRequiredWhenProtectionFilterIsMissing() {
        final NodeRemovalWarning warning = warning(branchOf(1), "renamed", matching("other"));

        assertThat(warning.isProtectionFilterMissing()).isTrue();
        assertThat(warning.isRequired()).isTrue();
    }

    @Test
    public void ignoresProtectionFilterWhenNameIsEmpty() {
        assertThat(warning(branchOf(1), "", matching("branch")).isRequired()).isFalse();
    }

    private NodeRemovalWarning warning(Collection<NodeModel> branches, int nodeRemovalLimit) {
        return new NodeRemovalWarning(branches, nodeRemovalLimit, "", emptyMap());
    }

    private NodeRemovalWarning warning(NodeModel branch, String protectionFilterName, ASelectableCondition condition) {
        return new NodeRemovalWarning(singletonList(branch), 0, protectionFilterName,
            singletonMap("protected", condition));
    }

    private ASelectableCondition matching(String text) {
        final ASelectableCondition condition = mock(ASelectableCondition.class);
        when(condition.checkNode(any())).thenAnswer(
            invocation -> text.equals(invocation.<NodeModel>getArgument(0).getText()));
        return condition;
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
