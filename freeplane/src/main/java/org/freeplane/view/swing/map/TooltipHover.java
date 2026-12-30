package org.freeplane.view.swing.map;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

class TooltipHover {
    static class Target {
        final JComponent component;
        final Point location;
        MouseEvent event;
        private int row;
        private int column;

        Target(MouseEvent event) {
            component = (JComponent) event.getComponent();
            location = component.getToolTipLocation(event);
            update(event);
        }

        private Target(JComponent component) {
            this.component = component;
            location = component.getToolTipLocation(null);
        }

        boolean isSelected() {
            return event == null;
        }

        private String text() {
            return isSelected() ? component.getToolTipText() : component.getToolTipText(event);
        }

        private void update(MouseEvent event) {
            this.event = event;
            if (component instanceof JTable) {
                JTable table = (JTable) component;
                row = table.rowAtPoint(event.getPoint());
                column = table.columnAtPoint(event.getPoint());
            }
        }

        private boolean matches(MouseEvent event) {
            return component == event.getComponent() && isSameCell(event.getPoint());
        }

        private boolean isSameCell(Point point) {
            if (!(component instanceof JTable))
                return true;
            JTable table = (JTable) component;
            return row == table.rowAtPoint(point) && column == table.columnAtPoint(point);
        }
    }

    private Target displayed;
    private Target pending;
    private Point restingPointer;

    Target displayed() {
        return displayed;
    }

    Target pending() {
        return pending;
    }

    void select(JComponent component) {
        dismiss();
        restingPointer = null;
        pending = new Target(component);
    }

    void move(MouseEvent event, boolean popupShowing, boolean enabled) {
        if (isPointerResting(event))
            return;
        JComponent component = (JComponent) event.getComponent();
        if (displayed != null && popupShowing) {
            if (displayed.matches(event)) {
                cancel();
                return;
            }
            if (sharesNodeContent(component)) {
                if (pending != null && pending.matches(event))
                    pending.event = event;
                else {
                    Target next = new Target(event);
                    pending = next.row < 0 || next.column < 0 ? null : next;
                }
                return;
            }
            if (displayed.component == component)
                return;
        }
        else if (displayed == null && pending != null && !pending.isSelected() && pending.component == component) {
            pending.update(event);
            return;
        }
        displayed = null;
        pending = enabled ? new Target(event) : null;
    }

    private boolean isPointerResting(MouseEvent event) {
        Target target = displayed != null ? displayed : pending;
        if (target == null || !target.isSelected())
            return false;
        if (restingPointer == null)
            restingPointer = event.getLocationOnScreen();
        return restingPointer.equals(event.getLocationOnScreen());
    }

    void leave(Component component) {
        if (displayed != null && pending != null && pending.component == component)
            cancel();
    }

    void cancel() {
        pending = null;
    }

    void dismiss() {
        cancel();
        displayed = null;
    }

    String afterDelay(boolean menuOpen, Point pointer) {
        if (pending == null || menuOpen)
            return null;
        if (displayed != null && (!sharesNodeContent(pending.component) || !pending.isSameCell(pointer)))
            return null;
        return pending.text();
    }

    boolean show(Target target, Rectangle bounds) {
        if (target == null || pending != target || bounds == null)
            return false;
        displayed = target;
        pending = null;
        return true;
    }

    private boolean sharesNodeContent(JComponent component) {
        JComponent content = nodeContent(displayed.component);
        return content != null && content == nodeContent(component);
    }

    static JComponent nodeContent(JComponent component) {
        NodeView view = (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, component);
        if (view == null)
            return null;
        JComponent content = view.getContent();
        return content != null && SwingUtilities.isDescendingFrom(component, content) ? content : null;
    }
}
