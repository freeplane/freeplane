package org.freeplane.view.swing.map;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.NodeModel;

class FoldedNodeCount {
    static final String SHOW_PROPERTY = "showFoldedNodeCount";
    static final String WHITE_LIMIT_PROPERTY = "foldedNodeCountWhiteLimit";
    static final String YELLOW_LIMIT_PROPERTY = "foldedNodeCountYellowLimit";
    static final String ORANGE_LIMIT_PROPERTY = "foldedNodeCountOrangeLimit";

    private static final int THOUSAND = 1000;
    private static final int MILLION = 1000 * 1000;

    private final int value;

    FoldedNodeCount(int value) {
        this.value = value;
    }

    static FoldedNodeCount of(NodeModel node) {
        return new FoldedNodeCount(countDescendants(node));
    }

    private static int countDescendants(NodeModel node) {
        int count = 0;
        for (NodeModel child : node.getChildren())
            count += (child.isHiddenSummary() ? 0 : 1) + countDescendants(child);
        return count;
    }

    static boolean isShown() {
        return ResourceController.getResourceController().getBooleanProperty(SHOW_PROPERTY);
    }

    static boolean isShownFor(NodeView nodeView) {
        return nodeView.isFolded() && isShown() && hasCountedDescendants(nodeView.getNode());
    }

    private static boolean hasCountedDescendants(NodeModel node) {
        for (NodeModel child : node.getChildren()) {
            if (!child.isHiddenSummary() || hasCountedDescendants(child))
                return true;
        }
        return false;
    }

    static boolean isPreference(String propertyName) {
        return SHOW_PROPERTY.equals(propertyName)
                || WHITE_LIMIT_PROPERTY.equals(propertyName)
                || YELLOW_LIMIT_PROPERTY.equals(propertyName)
                || ORANGE_LIMIT_PROPERTY.equals(propertyName);
    }

    int getValue() {
        return value;
    }

    String getLabel() {
        if (value < THOUSAND)
            return Integer.toString(value);
        return value < MILLION ? abbreviate(THOUSAND, "k") : abbreviate(MILLION, "M");
    }

    private String abbreviate(int unit, String suffix) {
        int units = value / unit;
        int tenths = value % unit / (unit / 10);
        return units < 10 && tenths > 0 ? units + "." + tenths + suffix : units + suffix;
    }
}
