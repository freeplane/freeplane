package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.SwingUtilities;

import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.NodeModel;
import org.junit.Test;
import org.mockito.MockedStatic;

public class StyleBoxModificationLayerTest {
	@Test
	public void markerStaysInsideBoxLeftOfArrow() {
		final Rectangle marker = StyleBoxModificationLayer.markerBounds(200, 24);

		assertThat(new Rectangle(0, 0, 200, 24).contains(marker)).isTrue();
		assertThat(marker.x + marker.width).isLessThan(200 - 10);
	}

	@Test
	public void exposesZeroCountTooltipWithoutInterceptingTheSelector() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final String tooltip = "The primary selected node has no local modifications";
			final NodeModel node = mock(NodeModel.class);
			final AtomicBoolean clickReachedSelector = new AtomicBoolean();
			final JComboBox<String> box = new JComboBox<>(new String[] {"Default"});
			box.addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent event) {
					clickReachedSelector.set(!event.isConsumed());
				}
			});
			try (MockedStatic<TextUtils> text = mockStatic(TextUtils.class)) {
				text.when(() -> TextUtils.getText("format_panel.local_modifications_none")).thenReturn(tooltip);
				final JLayer<JComponent> layer = StyleBoxModificationLayer.wrap(box, () -> node);
				layer.setSize(240, 32);
				layer.doLayout();
				final Rectangle formerMarker = StyleBoxModificationLayer.markerBounds(layer.getWidth(), layer.getHeight());
				final MouseEvent moved = new MouseEvent(box, MouseEvent.MOUSE_MOVED, 0, 0,
				    formerMarker.x + 1, formerMarker.y + 1, 0, false);
				layer.getUI().eventDispatched(moved, layer);

				assertThat(box.getToolTipText(moved)).isEqualTo(tooltip);
				final MouseEvent pressed = new MouseEvent(box, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
				    moved.getX(), moved.getY(), 1, false, MouseEvent.BUTTON1);
				layer.getUI().eventDispatched(pressed, layer);
				assertThat(pressed.isConsumed()).isFalse();
				box.dispatchEvent(pressed);
				assertThat(clickReachedSelector.get()).isTrue();
			}
		});
	}

	@Test
	public void markerIsCenteredVertically() {
		final Rectangle marker = StyleBoxModificationLayer.markerBounds(200, 24);

		assertThat(marker.y * 2 + marker.height).isEqualTo(24);
	}
}
