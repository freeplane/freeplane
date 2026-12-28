package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JToolTip;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

import org.freeplane.core.resources.ResourceController;

public final class TooltipTestSupport {
    public final JToolTip tooltip;
    public final JScrollPane scroll;
    public final JEditorPane editor;

    private TooltipTestSupport(JToolTip tooltip) {
        this.tooltip = tooltip;
        scroll = (JScrollPane) tooltip.getComponent(0);
        editor = (JEditorPane) scroll.getViewport().getView();
    }

    public static void limits(int width, int height) {
        lengthLimits(width + " px", height + " px");
    }

    static void lengthLimits(String width, String height) {
        lengthLimit("toolTipManager.max_tooltip_width", width);
        lengthLimit("toolTipManager.max_tooltip_height", height);
    }

    private static void lengthLimit(String key, String value) {
        ResourceController resources = ResourceController.getResourceController();
        when(resources.getProperty(key)).thenReturn(value);
        doCallRealMethod().when(resources).getLengthQuantityProperty(key);
        doCallRealMethod().when(resources).getLengthProperty(key);
    }

    public static TooltipTestSupport render(String html) {
        FreeplaneTooltip tip = new FreeplaneTooltip(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration(), FreeplaneTooltip.TEXT_HTML, false);
        return render(tip, html);
    }

    static TooltipTestSupport render(String html, Rectangle screenBounds, int usableWidth, float fontScale) {
        FreeplaneTooltip tip = new FreeplaneTooltip(FreeplaneTooltip.TEXT_HTML, false,
                () -> screenBounds, () -> usableWidth, fontScale);
        return render(tip, html);
    }

    private static TooltipTestSupport render(FreeplaneTooltip tip, String html) {
        tip.setTipText(html);
        tip.setSize(tip.getPreferredSize());
        tip.doLayout();
        TooltipTestSupport result = new TooltipTestSupport(tip);
        result.scroll.doLayout();
        result.scroll.getViewport().doLayout();
        return result;
    }

    public static void show(JFrame frame, Component focus) {
        frame.setVisible(true);
        focus.requestFocusInWindow();
        await(focus::isFocusOwner);
        assertThat(focus.isFocusOwner()).as("focus before hover").isTrue();
    }

    public static TooltipTestSupport hover(JComponent component, Point point) {
        enter(component, point);
        await(() -> currentTooltip() != null);
        processEvents(20);
        JToolTip tip = currentTooltip();
        assertThat(tip).as("visible tooltip for %s", component.getClass().getName()).isNotNull();
        return new TooltipTestSupport(tip);
    }

    public static void enter(JComponent component, Point point) {
        dispatch(component, MouseEvent.MOUSE_ENTERED, point);
    }

    public static void move(JComponent component, Point point) {
        dispatch(component, MouseEvent.MOUSE_MOVED, point);
    }

    public static void exit(JComponent component) {
        dispatch(component, MouseEvent.MOUSE_EXITED, new Point(-1, -1));
    }

    private static void dispatch(JComponent component, int id, Point point) {
        component.dispatchEvent(new MouseEvent(component, id, System.currentTimeMillis(), 0, point.x, point.y, 0, false));
    }

    public static TooltipTestSupport waitForReplacement(JToolTip previous) {
        await(() -> currentTooltip() != null && currentTooltip() != previous);
        assertThat(currentTooltip()).isNotNull().isNotSameAs(previous);
        return new TooltipTestSupport(currentTooltip());
    }

    public static JToolTip currentTooltip() {
        try {
            JToolTip tip = (JToolTip) MapViewTitleTestSupport.field(NodeTooltipManager.getSharedInstance(), "tip");
            return tip != null && tip.isShowing() ? tip : null;
        }
        catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    static void await(BooleanSupplier condition) {
        long end = System.nanoTime() + 4_000_000_000L;
        while (!condition.getAsBoolean() && System.nanoTime() < end)
            processEvents(20);
    }

    public static void processEvents(int milliseconds) {
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        Timer timer = new Timer(milliseconds, event -> loop.exit());
        timer.setRepeats(false);
        timer.start();
        loop.enter();
    }

    public String text() {
        Document document = editor.getDocument();
        try {
            return document.getText(0, document.getLength());
        }
        catch (BadLocationException e) {
            throw new AssertionError(e);
        }
    }

    public Rectangle position(int index) {
        try {
            return editor.modelToView(index);
        }
        catch (BadLocationException e) {
            throw new AssertionError(e);
        }
    }

    public List<Point> lineStarts(String words) {
        String text = text();
        int start = text.indexOf(words);
        assertThat(start).as("position of %s in %s", words, text).isNotNegative();
        List<Point> starts = new ArrayList<>();
        int previous = -1;
        for (int i = 0; i < words.length(); i++) {
            Rectangle position = position(start + i);
            if (previous != position.y)
                starts.add(new Point(i, position.x));
            previous = position.y;
        }
        return starts;
    }

    public void scrollRight() {
        assertThat(scroll.getHorizontalScrollBar().isVisible()).isTrue();
        scroll.getHorizontalScrollBar().setValue(scroll.getHorizontalScrollBar().getMaximum());
    }

    public void scrollDown() {
        assertThat(scroll.getVerticalScrollBar().getMaximum()).isGreaterThan(scroll.getVerticalScrollBar().getVisibleAmount());
        scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
    }
}
