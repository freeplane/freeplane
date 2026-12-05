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
	public static JLayer<JComponent> wrapStyleSelector(JComboBox<?> box, NodeModel node) {
		return StyleBoxModificationLayer.wrap(box, () -> node);
	}

	@Test
	public void markerStaysInsideBoxLeftOfArrow() {
		final JLayer<JComponent> layer = layoutSelector(new JComboBox<>());
		final Rectangle marker = StyleBoxModificationLayer.markerBounds(layer);

		assertThat(layer.getBounds().contains(marker)).isTrue();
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
				final Rectangle formerMarker = StyleBoxModificationLayer.markerBounds(layer);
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
		final JLayer<JComponent> layer = layoutSelector(new JComboBox<>());
		final Rectangle marker = StyleBoxModificationLayer.markerBounds(layer);

		assertThat(marker.y).isEqualTo((layer.getHeight() - marker.height) / 2);
	}

	private static JLayer<JComponent> layoutSelector(JComponent box) {
		final JLayer<JComponent> layer = new JLayer<>(box);
		layer.setSize(200, 32);
		layer.doLayout();
		box.doLayout();
		return layer;
	}
}
