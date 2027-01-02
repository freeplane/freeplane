package org.freeplane.core.ui.menubuilders.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.pixels;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.solidIcon;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.assertDisabledIconRendersAt125Percent;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.FreeplaneToolBar;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.generic.EntryAccessor;
import org.freeplane.core.ui.menubuilders.generic.ResourceAccessor;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.core.ui.svgicons.SVGIconTestSupport;
import org.freeplane.features.icon.factory.IconFactory;
import org.junit.Test;
import org.mockito.MockedStatic;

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
        SwingUtilities.invokeAndWait(() -> {
            ResourceController resources = mock(ResourceController.class);
            SVGIconTestSupport.configureIconProperties(resources);
            try (MockedStatic<ResourceController> resourceController = mockStatic(ResourceController.class)) {
                resourceController.when(ResourceController::getResourceController).thenReturn(resources);
                Icon svg = FreeplaneIconFactory.createSVGIcon(getClass().getResource("/images/undo.svg"), 16);
                ToolbarComponentProvider provider = new ToolbarComponentProvider(mock(ResourceAccessor.class));
                Entry entry = actionEntry("UndoAction", svg, false);
                new EntryAccessor().setIcon(entry, svg);
                AbstractButton undo = (AbstractButton) provider.createComponent(entry);
                undo.setEnabled(true);
                BufferedImage source = renderIcon(undo, svg, 1.25);
                BufferedImage enabled = renderIcon(undo, undo.getIcon(), 1.25);
                undo.setEnabled(false);
                BufferedImage disabled = renderIcon(undo, undo.getDisabledIcon(), 1.25);

                Icon expected = UIManager.getLookAndFeel().getDisabledIcon(undo, new ImageIcon(source));
                BufferedImage reference = expected == null ? source : renderIcon(undo, expected, 1);
                assertThat(pixels(enabled)).containsExactly(pixels(source));
                assertThat(pixels(disabled)).containsExactly(pixels(reference));
            }
        });
    }

    private BufferedImage renderIcon(AbstractButton button, Icon icon, double scale) {
        BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            icon.paintIcon(button, graphics, 0, 0);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    @Test
    public void paintsDisabledIconsAcrossToolbarFactories() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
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

                assertDisabledIconRendersAt125Percent((AbstractButton) provider.createComponent(large), 32);
                assertDisabledIconRendersAt125Percent((AbstractButton) provider.createComponent(toggle), 16);
                assertDisabledIconRendersAt125Percent(dropdownButton, 16);
                assertDisabledIconRendersAt125Percent(dropdownButton.addMenuAction(action), 16);
                assertDisabledIconRendersAt125Percent(FreeplaneToolBar.createButton(action), 16);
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
