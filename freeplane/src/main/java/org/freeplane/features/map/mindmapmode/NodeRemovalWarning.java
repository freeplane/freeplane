package org.freeplane.features.map.mindmapmode;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.filter.FilterController;
import org.freeplane.features.filter.condition.ASelectableCondition;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeStream;

class NodeRemovalWarning {
    static final String NODE_REMOVAL_LIMIT_PROPERTY = "node_removal_limit";
    static final String PROTECTION_FILTER_PROPERTY = "protection_filter";

    private final int nodeCount;
    private final int nodeRemovalLimit;
    private final String protectionFilterName;
    private final boolean containsProtectedNode;
    private final boolean isProtectionFilterMissing;

    static NodeRemovalWarning of(Collection<NodeModel> branches) {
        final ResourceController resourceController = ResourceController.getResourceController();
        return new NodeRemovalWarning(branches,
            resourceController.getIntProperty(NODE_REMOVAL_LIMIT_PROPERTY),
            resourceController.getProperty(PROTECTION_FILTER_PROPERTY),
            FilterController.getCurrentFilterController().getNamedConditions());
    }

    NodeRemovalWarning(Collection<NodeModel> branches, int nodeRemovalLimit, String protectionFilterName,
            Map<String, ASelectableCondition> namedConditions) {
        final List<NodeModel> removedNodes = branches.stream()
            .flatMap(NodeStream::of)
            .filter(node -> ! node.isHiddenSummary())
            .collect(Collectors.toList());
        final ASelectableCondition protectionFilter = namedConditions.get(protectionFilterName);
        this.nodeCount = removedNodes.size();
        this.nodeRemovalLimit = nodeRemovalLimit;
        this.protectionFilterName = protectionFilterName;
        this.containsProtectedNode = protectionFilter != null
                && removedNodes.stream().anyMatch(protectionFilter::checkNode);
        this.isProtectionFilterMissing = protectionFilter == null && ! protectionFilterName.isEmpty();
    }

    boolean isRequired() {
        return exceedsNodeRemovalLimit() || containsProtectedNode || isProtectionFilterMissing;
    }

    private boolean exceedsNodeRemovalLimit() {
        return nodeRemovalLimit > 0 && nodeCount > nodeRemovalLimit;
    }

    int getNodeCount() {
        return nodeCount;
    }

    String getProtectionFilterName() {
        return protectionFilterName;
    }

    boolean containsProtectedNode() {
        return containsProtectedNode;
    }

    boolean isProtectionFilterMissing() {
        return isProtectionFilterMissing;
    }
}
