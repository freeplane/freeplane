package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import javax.swing.SwingUtilities;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeGeometryModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.mindmapmode.stylespane.StylePreviewTestFixture;
import org.junit.Test;

public class NodeViewFactoryTest {
    @Test
    public void keepsTheUnselectedParentShapeForInheritedViews() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
                final NodeView parent = view(fixture, "Parent", NodeStyleShape.rectangle);
                final NodeView child = view(fixture, "Child", NodeStyleShape.as_parent);
                when(child.getParentNodeView()).thenReturn(parent);
                final NodeViewFactory factory = NodeViewFactory.getInstance();
                factory.updateViewPainter(parent);
                factory.updateViewPainter(child);
                assertThat(child.getMainView().getShapeConfiguration()).isSameAs(parent.getMainView().getShapeConfiguration());

                when(parent.isSelected()).thenReturn(true);
                parent.getMainView().setPainter(new OvalPainter(parent.getMainView(), NodeGeometryModel.DEFAULT_ROOT_OVAL));
                factory.updateViewPainter(child);

                assertThat(child.getMainView().getShapeConfiguration().getShape()).isEqualTo(NodeStyleShape.rectangle);
            }
        });
    }

    @Test
    public void updatesCombinedShapeWhenTheViewFolds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
                final NodeView node = view(fixture, "Combined", NodeStyleShape.combined);
                final NodeViewFactory factory = NodeViewFactory.getInstance();
                factory.updateViewPainter(node);
                assertThat(node.getMainView().getShapeConfiguration().getShape()).isEqualTo(NodeStyleShape.fork);

                when(node.isFolded()).thenReturn(true);
                factory.updateViewPainter(node);
                assertThat(node.getMainView().getShapeConfiguration().getShape()).isEqualTo(NodeStyleShape.bubble);
            }
        });
    }

    private static NodeView view(StylePreviewTestFixture fixture, String name, NodeStyleShape shape) {
        final NodeModel node = fixture.definition(fixture.addStyle(name));
        NodeStyleModel.setShape(node, shape);
        when(ResourceController.getResourceController().getProperty("show_connectors")).thenReturn("true");
        final MapView map = mock(MapView.class);
        when(map.getModeController()).thenReturn(fixture.mode);
        final NodeView view = mock(NodeView.class);
        when(view.getNode()).thenReturn(node);
        when(view.getMap()).thenReturn(map);
        when(view.getStyleOption()).thenReturn(StyleOption.FOR_UNSELECTED_NODE);
        final MainView main = new MainView();
        when(view.getMainView()).thenReturn(main);
        return view;
    }
}
