package org.freeplane.features.styles;

import org.freeplane.features.map.NodeModel;

public final class PredefinedStyleTestSupport {
    private PredefinedStyleTestSupport() {}

    public static NodeModel predefinedStyleNode(IStyle style) {
        final StyleMapModel map = new StyleMapModel(null, null, null, null);
        final NodeModel root = new NodeModel(map);
        map.setRoot(root);
        map.addExtension(MapStyleModel.class, new MapStyleModel());
        final NodeModel predefined = new NodeModel(new StyleTranslatedObject(MapStyleModel.STYLES_PREDEFINED), map);
        root.insert(predefined);
        final NodeModel node = new NodeModel(style, map);
        predefined.insert(node);
        return node;
    }
}
