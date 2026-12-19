package org.freeplane.core.ui.menubuilders.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.paint;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.pixels;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.solidIcon;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.withLookAndFeel;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.FreeplaneToolBar;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.generic.EntryAccessor;
import org.freeplane.core.ui.menubuilders.generic.ResourceAccessor;
import org.freeplane.core.ui.svgicons.DisabledButtonIconTest.RecordingLookAndFeel;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.core.ui.svgicons.SVGIconTestSupport;
import org.freeplane.features.icon.factory.IconFactory;
import org.junit.Test;
import org.mockito.MockedStatic;

import com.formdev.flatlaf.FlatLightLaf;

public class ToolbarComponentProviderTest {
	@Test
	public void testName() throws Exception {
		ResourceAccessor resourceAccessorMock = mock(ResourceAccessor.class);
		final ToolbarComponentProvider toolbarComponentProvider = new ToolbarComponentProvider(resourceAccessorMock);
		final Entry entry = new Entry();
		final EntryAccessor entryAccessor = new EntryAccessor();
		final Component testComponent = new JPanel();
		entryAccessor.setComponent(entry, testComponent);
		assertThat(toolbarComponentProvider.createComponent(entry)).isEqualTo(testComponent);
	}

    @Test
    public void rendersDisabledUndoFromTheSvgAt125Percent() throws Exception {
        FlatLightLaf style = new FlatLightLaf();
        withLookAndFeel(style, () -> {
            ResourceController resources = mock(ResourceController.class);
            SVGIconTestSupport.configureIconProperties(resources);
            try (MockedStatic<ResourceController> resourceController = mockStatic(ResourceController.class)) {
                resourceController.when(ResourceController::getResourceController).thenReturn(resources);
                Icon svg = FreeplaneIconFactory.createSVGIcon(getClass().getResource("/images/undo.svg"), 16);
                ToolbarComponentProvider provider = new ToolbarComponentProvider(mock(ResourceAccessor.class));
                Entry entry = actionEntry("UndoAction", svg, false);
                new EntryAccessor().setIcon(entry, svg);
                AbstractButton undo = (AbstractButton) provider.createComponent(entry);
                undo.setText(null);
                undo.setEnabled(true);
                BufferedImage enabled = paint(undo, 1.25).getSubimage(14, 16, 20, 20);

                undo.setEnabled(false);
                BufferedImage disabled = paint(undo, 1.25).getSubimage(14, 16, 20, 20);

                BufferedImage source = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
                Graphics2D sourceGraphics = source.createGraphics();
                try {
                    sourceGraphics.scale(1.25, 1.25);
                    svg.paintIcon(undo, sourceGraphics, 0, 0);
                } finally {
                    sourceGraphics.dispose();
                }
                BufferedImage expected = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
                Graphics2D expectedGraphics = expected.createGraphics();
                try {
                    style.getDisabledIcon(undo, new ImageIcon(source)).paintIcon(undo, expectedGraphics, 0, 0);
                } finally {
                    expectedGraphics.dispose();
                }
                assertThat(pixels(enabled)).containsExactly(pixels(source));
                assertThat(pixels(disabled)).containsExactly(pixels(expected));
                assertThat(pixels(disabled)).isNotEqualTo(pixels(enabled));
            }
        });
    }

    @Test
    public void paintsDisabledIconsAcrossToolbarFactories() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            Icon source = solidIcon(16, 16, Color.BLUE);
            ResourceController resources = mock(ResourceController.class);
            SVGIconTestSupport.configureIconProperties(resources);
            when(resources.getIcon("dropdown.icon")).thenReturn(source);
            try (MockedStatic<ResourceController> resourceController = mockStatic(ResourceController.class)) {
                resourceController.when(ResourceController::getResourceController).thenReturn(resources);
                ToolbarComponentProvider provider = new ToolbarComponentProvider(mock(ResourceAccessor.class));
                Icon scalableSource = IconFactory.getInstance().getIcon(getClass().getResource("/images/undo.svg"),
                        new Quantity<>(16, LengthUnit.px));
                Entry large = actionEntry("large", scalableSource, false);
                large.setBuilders(Collections.singletonList("bigIcon"));
                Entry toggle = actionEntry("toggle", source, true);
                Entry dropdown = new Entry();
                dropdown.setBuilders(Collections.singletonList("dropdownMenu"));
                dropdown.setAttribute("icon", "dropdown.icon");
                JButtonWithDropdownMenu dropdownButton = (JButtonWithDropdownMenu) provider.createComponent(dropdown);
                AFreeplaneAction action = new EntryAccessor().getAction(actionEntry("action", source, false));

                AbstractButton[] buttons = {(AbstractButton) provider.createComponent(large),
                        (AbstractButton) provider.createComponent(toggle), dropdownButton,
                        dropdownButton.addMenuAction(action), FreeplaneToolBar.createButton(action)};
                for (AbstractButton button : buttons) {
                    button.setEnabled(false);
                    paint(button, 1.25);
                }

                Icon largeIcon = buttons[0].getIcon();
                Dimension largeDeviceSize = new Dimension((int) Math.ceil(largeIcon.getIconWidth() * 1.25),
                        (int) Math.ceil(largeIcon.getIconHeight() * 1.25));
                assertThat(style.inputSizes).containsExactly(largeDeviceSize, new Dimension(20, 20),
                        new Dimension(20, 20), new Dimension(20, 20), new Dimension(20, 20));
            }
        });
    }

    private Entry actionEntry(String name, Icon icon, boolean selectable) {
        AFreeplaneAction action = mock(AFreeplaneAction.class);
        when(action.getKey()).thenReturn(name);
        when(action.getValue(Action.SMALL_ICON)).thenReturn(icon);
        when(action.isSelectable()).thenReturn(selectable);
        Entry entry = new Entry();
        entry.setName(name);
        new EntryAccessor().setAction(entry, action);
        return entry;
    }
}
