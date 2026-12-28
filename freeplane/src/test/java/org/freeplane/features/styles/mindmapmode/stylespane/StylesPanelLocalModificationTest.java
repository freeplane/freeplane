package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsConfiguration;
import java.awt.KeyboardFocusManager;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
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
    private String expectedTooltip;
    private long waitStarted;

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

    private void hoverBadgeAtRowOffsetFromScreenTop(int offset, BiConsumer<Rectangle, Rectangle> check)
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
                    withFocusedList(frame, list, style, () -> {
                        viewport.setViewPosition(list.getCellBounds(row, row).getLocation());
                        final Point badge = center(badgeBounds(list, style));
                        final JToolTip tooltip = hoverUntilTooltipShows(list, badge, LocalModificationMenu.hintedTooltipFor(1));
                        check.accept(badgeOnScreen(list, style), screenBounds(tooltip));
                    });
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
                    final StylesPanel panel = fixture.openStylesPanel();
                    final JList<StyleListItem> list = StylesPanelTestSupport.styleList(panel);
                    frame.setContentPane(panel);
                    frame.setSize(600, 400);
                    withFocusedList(frame, list, style, () -> {
                        final Point badge = center(badgeBounds(list, style));
                        final String hint = LocalModificationMenu.hintedTooltipFor(1);
                        hoverUntilTooltipShows(list, badge, hint);

                        StylesPanelTestSupport.click(list, badge.x, badge.y);
                        final JPopupMenu menu = (JPopupMenu) MenuSelectionManager.defaultManager().getSelectedPath()[0];
                        assertThat(menu.isShowing()).isTrue();
                        assertThat(showingTooltip(hint)).as("badge tooltip after press").isNull();

                        assertThat(hoverAndWaitForTooltip(list, badge, hint, longerTooltipDelay() + 100))
                            .as("badge tooltip while menu is open").isNull();
                        assertThat(menu.isShowing()).isTrue();

                        final JButton restoreAll = (JButton) ((JPanel) menu.getComponent(0)).getComponent(1);
                        hoverUntilTooltipShows(restoreAll, new Point(restoreAll.getWidth() / 2, restoreAll.getHeight() / 2),
                            "format_panel.local_modifications_revert_all");
                        assertThat(showingTooltip(hint)).as("badge tooltip over Revert all").isNull();
                        restoreAll.dispatchEvent(new MouseEvent(restoreAll, MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, -1, -1, 0, false));

                        menu.setVisible(false);
                        hoverUntilTooltipShows(list, badge, hint);
                    });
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

    private void withFocusedList(JFrame frame, JList<StyleListItem> list, IStyle style, Runnable check) {
        frame.setVisible(true);
        list.requestFocusInWindow();
        waitStarted = System.nanoTime();
        try {
            StylesPanelTestSupport.awaitFocus(list);
            check.run();
        }
        catch (AssertionError failure) {
            throw new AssertionError(failure.getMessage() + diagnostics(frame, list, style), failure);
        }
    }

    private static Rectangle badgeOnScreen(JList<StyleListItem> list, IStyle style) {
        final Rectangle badge = badgeBounds(list, style);
        final Point origin = list.getLocationOnScreen();
        badge.translate(origin.x, origin.y);
        return badge;
    }

    private static Rectangle screenBounds(Component component) {
        return new Rectangle(component.getLocationOnScreen(), component.getSize());
    }

    private static Point center(Rectangle bounds) {
        return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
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

    private JToolTip hoverUntilTooltipShows(Component component, Point point, String text) {
        final JToolTip tooltip = hoverAndWaitForTooltip(component, point, text, longerTooltipDelay() + 3000);
        assertThat(tooltip).as("visible tooltip for %s", component.getClass().getSimpleName()).isNotNull();
        return tooltip;
    }

    private JToolTip hoverAndWaitForTooltip(Component component, Point point, String text, int timeoutMillis) {
        expectedTooltip = text;
        waitStarted = System.nanoTime();
        for (int id : new int[] {MouseEvent.MOUSE_ENTERED, MouseEvent.MOUSE_MOVED})
            component.dispatchEvent(new MouseEvent(component, id, System.currentTimeMillis(), 0, point.x, point.y, 0, false));

        JToolTip tooltip = showingTooltip(text);
        while (tooltip == null && elapsedMillis() < timeoutMillis) {
            processEventsFor(20);
            tooltip = showingTooltip(text);
        }
        return tooltip;
    }

    private long elapsedMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - waitStarted);
    }

    private static int longerTooltipDelay() {
        return Math.max(ToolTipManager.sharedInstance().getInitialDelay(),
            NodeTooltipManager.getSharedInstance().getInitialDelay());
    }

    private static void processEventsFor(int milliseconds) {
        final SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        final Timer timer = new Timer(milliseconds, event -> loop.exit());
        timer.setRepeats(false);
        timer.start();
        loop.enter();
    }

    private static JToolTip showingTooltip(String text) {
        return showingTooltips().stream().filter(tip -> text.equals(tip.getTipText())).findFirst().orElse(null);
    }

    private static List<JToolTip> showingTooltips() {
        final List<JToolTip> tooltips = new ArrayList<>();
        collectShowingTooltips(Window.getWindows(), tooltips);
        return tooltips;
    }

    private static void collectShowingTooltips(Component[] components, List<JToolTip> tooltips) {
        for (Component component : components) {
            if (!component.isShowing())
                continue;
            if (component instanceof JToolTip)
                tooltips.add((JToolTip) component);
            else if (component instanceof Container)
                collectShowingTooltips(((Container) component).getComponents(), tooltips);
        }
    }

    private String diagnostics(JFrame frame, JList<StyleListItem> list, IStyle style) {
        final KeyboardFocusManager focus = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        final PointerInfo pointer = MouseInfo.getPointerInfo();
        final List<String> visible = new ArrayList<>();
        for (JToolTip tip : showingTooltips())
            visible.add(tip.getTipText() + " " + screenBounds(tip) + " " + graphics(tip));
        return "\nTooltip text sought: " + expectedTooltip + "; visible tooltips: " + visible
            + "\nElapsed: " + elapsedMillis() + " ms; initial delays (ms): NodeTooltipManager="
            + NodeTooltipManager.getSharedInstance().getInitialDelay() + ", ToolTipManager="
            + ToolTipManager.sharedInstance().getInitialDelay()
            + "\nWindow: " + screenBounds(frame) + " " + graphics(frame)
            + "\nAvailable screen: " + UITools.getAvailableScreenBounds(frame)
            + "\nList: " + screenBounds(list) + "; badge: " + badgeOnScreen(list, style)
            + "\nPointer: " + (pointer == null ? null : pointer.getLocation())
            + "\nFocused window: " + focus.getFocusedWindow() + "\nFocus owner: " + focus.getFocusOwner()
            + "\nUITools.FONT_SCALE_FACTOR=" + UITools.FONT_SCALE_FACTOR
            + ", org.freeplane.windows.nativeDpiScaling=" + System.getProperty("org.freeplane.windows.nativeDpiScaling")
            + ", sun.java2d.uiScale=" + System.getProperty("sun.java2d.uiScale");
    }

    private static String graphics(Component component) {
        final GraphicsConfiguration config = component.getGraphicsConfiguration();
        return config == null ? "no graphics configuration"
            : config + " device=" + config.getDevice().getIDstring() + " " + config.getDefaultTransform();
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
