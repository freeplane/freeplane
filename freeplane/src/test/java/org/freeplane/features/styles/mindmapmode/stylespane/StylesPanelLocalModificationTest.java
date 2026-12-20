package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.function.BiConsumer;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToolTip;
import javax.swing.JViewport;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationMenu;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.freeplane.view.swing.map.NodeTooltipManager;
import org.junit.Test;

public class StylesPanelLocalModificationTest {
    @Test
    public void showsTooltipDirectlyAboveBadge() throws Exception {
        hoverBadgeAtRowOffsetFromScreenTop(100, (badge, tooltip) ->
            assertThat(tooltip.y + tooltip.height).isEqualTo(badge.y));
    }

    @Test
    public void showsTooltipDirectlyBelowBadgeWhenItDoesNotFitAbove() throws Exception {
        hoverBadgeAtRowOffsetFromScreenTop(0, (badge, tooltip) ->
            assertThat(tooltip.y).isEqualTo(badge.y + badge.height));
    }

    private static void hoverBadgeAtRowOffsetFromScreenTop(int offset, BiConsumer<Rectangle, Rectangle> check)
            throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle style = fixture.addStyle("Current");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
            SwingUtilities.invokeAndWait(() -> {
                final JFrame frame = new JFrame();
                try {
                    LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                        new LocalModificationTracker.Item("Font size", () -> {})));
                    final JList<StyleListItem> list = StylesPanelTestSupport.styleList(fixture.openStylesPanel());
                    final JViewport viewport = new JViewport();
                    viewport.setView(list);
                    final Rectangle screen = UITools.getAvailableScreenBounds(frame);
                    frame.setUndecorated(true);
                    frame.setContentPane(viewport);
                    frame.setLocation(screen.x, screen.y + offset);
                    final int row = StylesPanelTestSupport.rowFor(list, style);
                    frame.setSize(list.getWidth(), list.getCellBounds(row, row).height);
                    showAndFocus(frame, list);
                    viewport.setViewPosition(list.getCellBounds(row, row).getLocation());

                    final Rectangle badge = badgeBounds(list, style);
                    hover(list, center(badge));
                    final JToolTip tooltip = findShowingTooltip(LocalModificationMenu.hintedTooltipFor(1), Window.getWindows());
                    assertThat(tooltip).isNotNull();
                    final Point origin = list.getLocationOnScreen();
                    badge.translate(origin.x, origin.y);
                    check.accept(badge, new Rectangle(tooltip.getLocationOnScreen(), tooltip.getSize()));
                }
                finally {
                    NodeTooltipManager.getSharedInstance().hideTipWindow();
                    frame.dispose();
                    LocalModificationTracker.publish(null, 0, Collections.emptyList());
                }
            });
        }
    }

    @Test
    public void hidesBadgeTooltipWhileLocalModificationMenuIsOpen() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle style = fixture.addStyle("Current");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
            SwingUtilities.invokeAndWait(() -> {
                final JFrame frame = new JFrame();
                try {
                    LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                        new LocalModificationTracker.Item("Font size", () -> {})));
                    final JList<StyleListItem> list = showStyles(frame, fixture.openStylesPanel());
                    final Point badge = badgeCenter(list, style);
                    final String hint = LocalModificationMenu.hintedTooltipFor(1);

                    hover(list, badge);
                    assertThat(isTooltipShowing(hint)).isTrue();

                    StylesPanelTestSupport.click(list, badge.x, badge.y);
                    final JPopupMenu menu = (JPopupMenu) MenuSelectionManager.defaultManager().getSelectedPath()[0];
                    assertThat(menu.isShowing()).isTrue();
                    assertThat(isTooltipShowing(hint)).as("badge tooltip after press").isFalse();

                    hover(list, badge);
                    assertThat(isTooltipShowing(hint)).as("badge tooltip while menu is open").isFalse();
                    assertThat(menu.isShowing()).isTrue();

                    final JButton restoreAll = (JButton) ((JPanel) menu.getComponent(0)).getComponent(1);
                    hover(restoreAll, new Point(restoreAll.getWidth() / 2, restoreAll.getHeight() / 2));
                    assertThat(isTooltipShowing("format_panel.local_modifications_revert_all")).isTrue();
                    assertThat(isTooltipShowing(hint)).isFalse();
                    restoreAll.dispatchEvent(new MouseEvent(restoreAll, MouseEvent.MOUSE_EXITED,
                        System.currentTimeMillis(), 0, -1, -1, 0, false));

                    menu.setVisible(false);
                    hover(list, badge);
                    assertThat(isTooltipShowing(hint)).isTrue();
                }
                finally {
                    NodeTooltipManager.getSharedInstance().hideTipWindow();
                    MenuSelectionManager.defaultManager().clearSelectedPath();
                    frame.dispose();
                    LocalModificationTracker.publish(null, 0, Collections.emptyList());
                }
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
    }

    private static JList<StyleListItem> showStyles(JFrame frame, StylesPanel panel) {
        final JList<StyleListItem> list = StylesPanelTestSupport.styleList(panel);
        frame.setContentPane(panel);
        frame.setSize(600, 400);
        showAndFocus(frame, list);
        return list;
    }

    private static void showAndFocus(JFrame frame, JList<?> list) {
        frame.setVisible(true);
        list.requestFocusInWindow();
        for (int i = 0; i < 100 && frame.getFocusOwner() == null; i++)
            processEventsFor(20);
        assertThat(frame.getFocusOwner()).as("focused Styles window").isNotNull();
    }

    private static Point badgeCenter(JList<StyleListItem> list, IStyle style) {
        return center(badgeBounds(list, style));
    }

    private static Point center(Rectangle bounds) {
        return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
    }

    private static Rectangle badgeBounds(JList<StyleListItem> list, IStyle style) {
        final int row = StylesPanelTestSupport.rowFor(list, style);
        final Rectangle cell = list.getCellBounds(row, row);
        final StyleRowLayout layout = new StyleRowLayout(cell.width, cell.height, 0);
        final Rectangle marker = StyleModificationMarker.boundsIn(layout.style);
        marker.translate(cell.x, cell.y);
        return marker;
    }

    private static void hover(Component component, Point point) {
        for (int id : new int[] {MouseEvent.MOUSE_ENTERED, MouseEvent.MOUSE_MOVED})
            component.dispatchEvent(new MouseEvent(component, id, System.currentTimeMillis(), 0, point.x, point.y, 0, false));
        final int longerTooltipDelay = Math.max(ToolTipManager.sharedInstance().getInitialDelay(),
            NodeTooltipManager.getSharedInstance().getInitialDelay());
        processEventsFor(longerTooltipDelay + 100);
    }

    private static void processEventsFor(int milliseconds) {
        final SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        final Timer timer = new Timer(milliseconds, event -> loop.exit());
        timer.setRepeats(false);
        timer.start();
        loop.enter();
    }

    private static boolean isTooltipShowing(String text) {
        return findShowingTooltip(text, Window.getWindows()) != null;
    }

    private static JToolTip findShowingTooltip(String text, Component[] components) {
        for (Component component : components) {
            if (!component.isShowing())
                continue;
            if (component instanceof JToolTip && text.equals(((JToolTip) component).getTipText()))
                return (JToolTip) component;
            if (component instanceof Container) {
                final JToolTip tooltip = findShowingTooltip(text, ((Container) component).getComponents());
                if (tooltip != null)
                    return tooltip;
            }
        }
        return null;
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
