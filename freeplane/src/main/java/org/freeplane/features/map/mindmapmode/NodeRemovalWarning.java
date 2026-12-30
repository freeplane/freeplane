package org.freeplane.features.map.mindmapmode;

import java.util.Collection;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeStream;

class NodeRemovalWarning {
    static final String NODE_REMOVAL_LIMIT_PROPERTY = "node_removal_limit";

    private final int nodeCount;
    private final int nodeRemovalLimit;

    static NodeRemovalWarning of(Collection<NodeModel> branches) {
        return of(branches, ResourceController.getResourceController().getIntProperty(NODE_REMOVAL_LIMIT_PROPERTY));
    }

    static NodeRemovalWarning of(Collection<NodeModel> branches, int nodeRemovalLimit) {
        final long nodeCount = branches.stream()
            .flatMap(NodeStream::of)
            .filter(node -> ! node.isHiddenSummary())
            .count();
        return new NodeRemovalWarning((int) nodeCount, nodeRemovalLimit);
    }

    private NodeRemovalWarning(int nodeCount, int nodeRemovalLimit) {
        this.nodeCount = nodeCount;
        this.nodeRemovalLimit = nodeRemovalLimit;
    }

    boolean isRequired() {
        return nodeRemovalLimit > 0 && nodeCount > nodeRemovalLimit;
    }

    int getNodeCount() {
        return nodeCount;
    }
}
