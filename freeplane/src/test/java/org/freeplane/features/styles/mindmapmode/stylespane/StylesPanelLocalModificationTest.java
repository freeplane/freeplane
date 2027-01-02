package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationMenu;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.junit.Test;

public class StylesPanelLocalModificationTest {
    @Test
    public void showsTooltipDirectlyAboveBadge() {
        Rectangle badge = new Rectangle(70, 50, 14, 14);

        assertThat(StyleModificationMarker.tooltipY(badge, 20, 30)).isEqualTo(30);
        assertThat(StyleModificationMarker.tooltipY(badge, 20, 10)).isEqualTo(30);
    }

    @Test
    public void showsTooltipDirectlyBelowBadgeWhenItDoesNotFitAbove() {
        Rectangle badge = new Rectangle(70, 50, 14, 14);

        assertThat(StyleModificationMarker.tooltipY(badge, 20, 31)).isEqualTo(64);
    }

    @Test
    public void dismissesBadgeHintBeforeRequestingTheLocalModificationMenu() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            IStyle style = fixture.addStyle("Current");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                        new LocalModificationTracker.Item("Font size", () -> {})));
                    BadgeMenuPanel uut = new BadgeMenuPanel(fixture.mode);
                    JList<StyleListItem> list = StylesPanelTestSupport.styleList(uut);
                    Rectangle badge = badgeBounds(list, style);
                    int x = (int) badge.getCenterX();
                    int y = (int) badge.getCenterY();
                    MouseEvent hover = new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false);
                    assertThat(list.getToolTipText(hover)).isEqualTo(LocalModificationMenu.hintedTooltipFor(1));

                    StylesPanelTestSupport.click(list, x, y);

                    assertThat(uut.actions).containsExactly("hide hint", "show menu");
                    assertThat(uut.menuNode).isSameAs(fixture.selected);
                    assertThat(uut.menuLocation).isEqualTo(new Point(badge.x, badge.y + badge.height));
                }
                finally {
                    LocalModificationTracker.publish(null, 0, Collections.emptyList());
                }
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
    }

    private static class BadgeMenuPanel extends StylesPanel {
        private static final long serialVersionUID = 1L;
        final List<String> actions = new ArrayList<>();
        Point menuLocation;
        NodeModel menuNode;

        BadgeMenuPanel(ModeController mode) {
            super(mode);
        }

        @Override
        void hideListTooltip() {
            actions.add("hide hint");
        }

        @Override
        void showLocalModificationMenu(int x, int y, NodeModel node) {
            actions.add("show menu");
            menuLocation = new Point(x, y);
            menuNode = node;
        }
    }

    private static Rectangle badgeBounds(JList<StyleListItem> list, IStyle style) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final int row = StylesPanelTestSupport.rowFor(list, style);
        final Rectangle cell = list.getCellBounds(row, row);
        final StyleRowLayout layout = new StyleRowLayout(cell.width, cell.height, 0, rowMetrics);
        final Rectangle marker = new StyleModificationMarker(rowMetrics.scaler).boundsIn(layout.style);
        marker.translate(cell.x, cell.y);
        return marker;
    }

    @Test
    public void appliesStyleAndClearsEachSelectedNodesOwnLocalValues() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle style = fixture.addStyle("Chosen style");
            final NodeModel primary = fixture.selected;
            final NodeModel secondary = new NodeModel(fixture.map);
            final NodeModel unselected = new NodeModel(fixture.map);
            secondary.setParent(fixture.root);
            unselected.setParent(fixture.root);
            primary.setText("Primary node");
            secondary.setText("Secondary node");
            NodeStyleModel.createNodeStyleModel(primary).setFontSize(24);
            EdgeModel.createEdgeModel(secondary).setColor(Color.BLUE);
            EdgeModel.createEdgeModel(unselected).setColor(Color.RED);
            fixture.select(primary, secondary);

            SwingUtilities.invokeAndWait(() -> {
                try {
                    LocalModificationTracker.publish(primary, 1, Collections.singletonList(
                        new LocalModificationTracker.Item("Font size", () -> {}, () -> {
                            throw new AssertionError("This command must not use the badge's Revert action");
                        })));
                    final StylesPanel panel = fixture.openStylesPanel();
                    StylesPanelTestSupport.menuItem(panel, style, "styles_panel.apply_style_and_reset").doClick(0);

                    assertThat(LogicalStyleModel.getStyle(primary)).isEqualTo(style);
                    assertThat(LogicalStyleModel.getStyle(secondary)).isEqualTo(style);
                    assertThat(NodeStyleModel.getFontSize(primary)).isNull();
                    assertThat(EdgeModel.getModel(secondary)).isNull();
                    assertThat(LogicalStyleModel.getStyle(unselected)).isNull();
                    assertThat(EdgeModel.getModel(unselected).getColor()).isEqualTo(Color.RED);
                    assertThat(primary.getText()).isEqualTo("Primary node");
                    assertThat(secondary.getText()).isEqualTo("Secondary node");

                    fixture.undo.undo();
                    assertThat(LogicalStyleModel.getStyle(primary)).isNull();
                    assertThat(LogicalStyleModel.getStyle(secondary)).isNull();
                    assertThat(NodeStyleModel.getFontSize(primary)).isEqualTo(24);
                    assertThat(EdgeModel.getModel(secondary).getColor()).isEqualTo(Color.BLUE);
                }
                finally {
                    LocalModificationTracker.publish(null, 0, Collections.emptyList());
                }
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
    }
}
