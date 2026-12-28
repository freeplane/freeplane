package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicComboBoxUI;

import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.NodeModel;
import org.junit.Test;
import org.mockito.MockedStatic;

public class StyleBoxModificationLayerTest {
	@Test
	public void markerStaysInsideBoxLeftOfArrow() {
		final StyleBoxModificationLayer uut = new StyleBoxModificationLayer(() -> null, UITools.DEFAULT_SCALER);
		final JLayer<JComponent> layer = layoutSelector(new JComboBox<>(), uut);
		final Rectangle marker = uut.markerBounds(layer);

		assertThat(layer.getBounds().contains(marker)).isTrue();
		assertThat(marker.x + marker.width).isLessThan(200 - 10);
	}

	@Test
	public void markerFollowsSelectorLayoutChanges() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JComboBox<?> box = new JComboBox<>();
			box.setUI(new BasicComboBoxUI());
			for (float scale : new float[] {1f, 1.5f}) {
				final StyleBoxModificationLayer uut = new StyleBoxModificationLayer(() -> null, new UIScaler(scale));
				final JLayer<JComponent> layer = layoutSelector(box, uut);
				final AbstractButton button = Arrays.stream(box.getComponents())
				    .filter(AbstractButton.class::isInstance)
				    .map(AbstractButton.class::cast)
				    .findFirst().get();
				final Rectangle arrowBounds = new Rectangle(140, 0, 60, box.getHeight());
				button.setBounds(arrowBounds);
				final Rectangle besideArrow = uut.markerBounds(layer);

				assertThat(layer.getBounds().contains(besideArrow)).isTrue();
				assertThat(besideArrow.x + besideArrow.width).isEqualTo(arrowBounds.x - Math.round(2 * scale));

				button.setBounds(0, 0, box.getWidth(), box.getHeight());
				final Rectangle insideSelector = uut.markerBounds(layer);

				assertThat(layer.getBounds().contains(insideSelector)).isTrue();
				assertThat(insideSelector.x).isGreaterThan(besideArrow.x);
				assertThat(insideSelector.x + insideSelector.width).isEqualTo(box.getWidth() - Math.round(22 * scale));

				button.setBounds(arrowBounds);
				assertThat(uut.markerBounds(layer)).isEqualTo(besideArrow);
			}
		});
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
				final StyleBoxModificationLayer uut = new StyleBoxModificationLayer(() -> node, UITools.DEFAULT_SCALER);
				final JLayer<JComponent> layer = uut.wrap(box);
				layer.setSize(240, 32);
				layer.doLayout();
				final Rectangle formerMarker = uut.markerBounds(layer);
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
		final StyleBoxModificationLayer uut = new StyleBoxModificationLayer(() -> null, UITools.DEFAULT_SCALER);
		final JLayer<JComponent> layer = layoutSelector(new JComboBox<>(), uut);
		final Rectangle marker = uut.markerBounds(layer);

		assertThat(marker.y).isEqualTo((layer.getHeight() - marker.height) / 2);
	}

	private static JLayer<JComponent> layoutSelector(JComponent box, StyleBoxModificationLayer uut) {
		final JLayer<JComponent> layer = new JLayer<>(box, uut);
		layer.setSize(200, 32);
		layer.doLayout();
		box.doLayout();
		return layer;
	}
}
