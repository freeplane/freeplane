package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.Timer;

import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.features.styles.IStyle;

final class StylesPanelTestSupport {
    static final int TEST_WINDOW_HEIGHT = 300;

    private StylesPanelTestSupport() {}

    static void clickPreview(JList<StyleListItem> list, IStyle style) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final Rectangle cell = cellFor(list, style);
        click(list, cell.x + rowMetrics.rowInset + rowMetrics.edgeWidth + rowMetrics.padding, cell.y + cell.height / 2);
    }

    static void clickAssignAndRemove(JList<StyleListItem> list, IStyle style) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final Rectangle cell = cellFor(list, style);
        click(list, cell.x + cell.width - rowMetrics.rowInset - 3 * rowMetrics.menuSize / 2,
            cell.y + cell.height / 2);
    }

    private static Rectangle cellFor(JList<StyleListItem> list, IStyle style) {
        final int index = rowFor(list, style);
        return list.getCellBounds(index, index);
    }

    static void withFocusOutsideList(StylesPanel panel, Consumer<JButton> test) {
        final JFrame frame = new JFrame();
        try {
            final JButton outside = new JButton("Outside Styles");
            frame.add(outside, BorderLayout.NORTH);
            frame.add(panel, BorderLayout.CENTER);
            frame.setSize(600, TEST_WINDOW_HEIGHT);
            frame.setVisible(true);
            outside.requestFocusInWindow();
            awaitFocus(outside);
            test.accept(outside);
        }
        finally {
            frame.dispose();
        }
    }

    static void focus(JList<?> list, int eventId) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(list, new FocusEvent(list, eventId));
    }

    static void awaitFocus(Component component) {
        if (component.hasFocus())
            return;
        final SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        final long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        final Timer check = new Timer(20, e -> {
            if (component.hasFocus() || System.nanoTime() >= deadline)
                loop.exit();
        });
        check.start();
        loop.enter();
        check.stop();
        assertThat(component.hasFocus()).as("focus on %s", component.getClass().getSimpleName()).isTrue();
    }

    static void click(Component component, int x, int y) {
        component.dispatchEvent(new MouseEvent(component, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
            x, y, 1, false, MouseEvent.BUTTON1));
    }

    static int rowFor(JList<StyleListItem> list, IStyle style) {
        for (int i = 0; i < list.getModel().getSize(); i++) {
            if (style.equals(list.getModel().getElementAt(i).style))
                return i;
        }
        throw new AssertionError("Style row not found: " + style);
    }

    static JToggleButton followSelection(StylesPanel panel) {
        final BorderLayout layout = (BorderLayout) panel.getLayout();
        final JPanel bar = (JPanel) layout.getLayoutComponent(BorderLayout.NORTH);
        for (Component button : bar.getComponents())
            if (button instanceof JToggleButton)
                return (JToggleButton) button;
        throw new AssertionError("Follow selection toggle not found");
    }

    @SuppressWarnings("unchecked")
    static JList<StyleListItem> styleList(StylesPanel panel) {
        for (Component component : panel.getComponents()) {
            if (component instanceof JScrollPane) {
                final JViewport viewport = ((JScrollPane) component).getViewport();
                final JList<StyleListItem> list = (JList<StyleListItem>) viewport.getView();
                list.setSize(300, 400);
                if (viewport.getHeight() == 0)
                    viewport.setSize(list.getSize());
                return list;
            }
        }
        throw new AssertionError("Styles list not found");
    }

    static Component renderer(JList<StyleListItem> list, int row) {
        return list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(row),
            row, list.isSelectedIndex(row), false);
    }

    static BufferedImage paintRow(Component renderer, Rectangle bounds) {
        return paint(renderer, bounds.width, bounds.height);
    }

    static BufferedImage paint(Component component, int width, int height) {
        component.setSize(width, height);
        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            component.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    static class FrameChecks {
        private final int rowInset;
        private final int buttonSize;
        private final int gap;
        private final int verticalPadding;
        private final int strokeWidth;

        FrameChecks(float scale) {
            rowInset = Math.round(8 * scale);
            buttonSize = Math.round(18 * scale);
            gap = Math.round(6 * scale);
            verticalPadding = Math.round(12 * scale);
            strokeWidth = Math.round(2 * scale);
        }

        void assertCenteredRectangle(BufferedImage before, BufferedImage after, int frameInset) {
            final int width = before.getWidth();
            final int height = before.getHeight();
            final int buttons = width - rowInset - 2 * buttonSize;
            final int right = buttons - gap;
            final int top = verticalPadding / 2;
            final int bottom = top + height - verticalPadding;
            final Rectangle leftLine = new Rectangle(0, 0, -1, -1);
            final Rectangle rightLine = new Rectangle(0, 0, -1, -1);
            final Rectangle topLine = new Rectangle(0, 0, -1, -1);
            final Rectangle bottomLine = new Rectangle(0, 0, -1, -1);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (before.getRGB(x, y) == after.getRGB(x, y))
                        continue;
                    if (x >= buttons)
                        throw new AssertionError("Rectangle overlaps buttons at " + x + ", " + y);
                    if (x < frameInset || y < frameInset || y >= height - frameInset)
                        throw new AssertionError("Rectangle overlaps selection at " + x + ", " + y);
                    if (y >= top && y < bottom)
                        (x < width / 2 ? leftLine : rightLine).add(new Rectangle(x, y, 1, 1));
                    if (x >= rowInset && x < right)
                        (y < height / 2 ? topLine : bottomLine).add(new Rectangle(x, y, 1, 1));
                }
            }
            assertCenteredStroke("left", frameInset, rowInset, leftLine.x, leftLine.width);
            assertCenteredStroke("right", right, buttons, rightLine.x, rightLine.width);
            assertCenteredStroke("top", frameInset, top, topLine.y, topLine.height);
            assertCenteredStroke("bottom", bottom, height - frameInset, bottomLine.y, bottomLine.height);
        }

        private void assertCenteredStroke(String side, int start, int end, int position, int thickness) {
            assertThat(thickness).as("%s stroke width", side).isEqualTo(strokeWidth);
            final int before = position - start;
            final int after = end - position - thickness;
            assertThat(Math.abs(before - after)).as("%s gaps: %s and %s", side, before, after).isLessThanOrEqualTo(1);
        }
    }

    static BufferedImage assignmentIconOnWhite(String iconName, int size) {
        final BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, size, size);
            FreeplaneIconFactory.createSVGIcon(StylesPanelTestSupport.class.getResource("/images/" + iconName + ".svg"), size)
                .paintIcon(null, graphics, 0, 0);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    static JMenuItem menuItem(StylesPanel panel, IStyle style, String label) {
        for (Component component : panel.createStyleMenu(style).getComponents()) {
            if (component instanceof JMenuItem && label.equals(((JMenuItem) component).getText()))
                return (JMenuItem) component;
        }
        throw new AssertionError("Style menu item not found: " + label);
    }
}
