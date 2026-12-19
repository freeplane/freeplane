package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JViewport;

import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.features.styles.IStyle;

final class StylesPanelTestSupport {
    private StylesPanelTestSupport() {}

    static void clickPreview(JList<StyleListItem> list, IStyle style) {
        final Rectangle cell = cellFor(list, style);
        click(list, cell.x + StyleRowLayout.ROW_INSET + StyleRowLayout.EDGE_WIDTH + StyleRowLayout.PADDING, cell.y + cell.height / 2);
    }

    static void clickAssignAndRemove(JList<StyleListItem> list, IStyle style) {
        final Rectangle cell = cellFor(list, style);
        click(list, cell.x + cell.width - StyleRowLayout.ROW_INSET - 3 * StyleRowLayout.MENU_SIZE / 2,
            cell.y + cell.height / 2);
    }

    private static Rectangle cellFor(JList<StyleListItem> list, IStyle style) {
        final int index = rowFor(list, style);
        return list.getCellBounds(index, index);
    }

    static void click(JList<?> list, int x, int y) {
        list.dispatchEvent(new MouseEvent(list, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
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
