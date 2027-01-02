package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;

import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.Test;

public class ZoomableLabelUITest {
    @Test
    public void requestsNewLayoutWhenMonitorScaleChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingLabel label = new RecordingLabel();
            GraphicsConfiguration normal = screen(1, 1);
            GraphicsConfiguration scaled = screen(1.25, 1.25);

            label.move(scaled, normal);
            label.assertLayoutAndRepaintRequested();
            label.move(normal, scaled);
            label.assertLayoutAndRepaintRequested();
            label.move(normal, screen(1.25, 1));
            label.assertLayoutAndRepaintRequested();
            label.move(normal, screen(1, 1.25));
            label.assertLayoutAndRepaintRequested();
        });
    }

    @Test
    public void keepsLayoutWhenMonitorScaleIsUnchanged() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingLabel label = new RecordingLabel();
            GraphicsConfiguration other = screen(1.25, 1.25);
            when(other.getBounds()).thenReturn(new Rectangle(1920, 0, 1920, 1080));

            label.move(screen(1.25, 1.25), other);

            label.assertNoLayoutOrRepaintRequested();
        });
    }

    @Test
    public void handlesAttachmentAndDetachmentWithoutAScaleChange() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingLabel label = new RecordingLabel();
            GraphicsConfiguration screen = screen(1.25, 1.25);

            label.move(null, screen);
            label.assertNoLayoutOrRepaintRequested();
            label.move(screen, null);
            label.assertNoLayoutOrRepaintRequested();

            label.setText("<html>Node</html>");
            Object renderer = label.getClientProperty(BasicHTML.propertyKey);
            label.move(null, screen);
            assertThat(label.getClientProperty(BasicHTML.propertyKey)).isNotNull().isNotSameAs(renderer);
        });
    }

    @Test
    public void keepsTheEditorLayoutDuringAMonitorMove() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingLabel label = new RecordingLabel();
            Dimension editorSize = new Dimension(220, 40);
            label.preserveLayout(editorSize);
            Rectangle text = new Rectangle(label.getUI().getTextR(label));
            label.setText("Longer text while editing");

            label.move(screen(1.25, 1.25), screen(1, 1));

            assertThat(label.getPreferredSize()).isEqualTo(editorSize);
            assertThat(label.getUI().getTextR(label)).isEqualTo(text);
            label.preserveLayout(null);
            assertThat(label.getUI().getTextR(label).width).isGreaterThan(text.width);
        });
    }

    private static GraphicsConfiguration screen(double xScale, double yScale) {
        GraphicsConfiguration screen = mock(GraphicsConfiguration.class);
        when(screen.getDefaultTransform()).thenReturn(AffineTransform.getScaleInstance(xScale, yScale));
        when(screen.getBounds()).thenReturn(new Rectangle(0, 0, 1920, 1080));
        return screen;
    }

    private static class RecordingLabel extends ZoomableLabel {
        private boolean layoutRequested;
        private boolean repaintRequested;

        RecordingLabel() {
            setFont(new Font(Font.DIALOG, Font.PLAIN, 13));
            setMaximumWidth(Integer.MAX_VALUE);
            setText("Node");
        }

        void move(GraphicsConfiguration from, GraphicsConfiguration to) {
            layoutRequested = repaintRequested = false;
            firePropertyChange("graphicsConfiguration", from, to);
        }

        @Override
        protected float getZoom() {
            return 1f;
        }

        @Override
        protected boolean useFractionalMetrics() {
            return false;
        }

        @Override
        public void revalidate() {
            layoutRequested = true;
        }

        @Override
        public void repaint() {
            repaintRequested = true;
        }

        void assertLayoutAndRepaintRequested() {
            assertThat(layoutRequested).as("layout requested").isTrue();
            assertThat(repaintRequested).as("repaint requested").isTrue();
        }

        void assertNoLayoutOrRepaintRequested() {
            assertThat(layoutRequested).as("layout requested").isFalse();
            assertThat(repaintRequested).as("repaint requested").isFalse();
        }
    }
}
