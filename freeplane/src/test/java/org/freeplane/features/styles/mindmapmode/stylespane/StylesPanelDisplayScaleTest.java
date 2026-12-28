package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.assignmentIconOnWhite;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.click;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.focus;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.followSelection;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paint;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.edge.EdgeStyle;
import org.freeplane.features.icon.factory.IconFactory;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeBorderModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationMenu;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.StyleBoxModificationLayerTest;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.junit.Test;
import org.mockito.MockedStatic;

public class StylesPanelDisplayScaleTest {
    public static void main(String[] args) throws Exception {
        final float scale = Float.parseFloat(args[0]);
        // Supply the scale before any application code initializes UITools or uses LengthUnit.
        UITools.Defaults.DEFAULT_FONT_SCALING_FACTOR = scale;
        LengthUnit.setScalingFactor(scale);
        assertThat(UITools.FONT_SCALE_FACTOR).isEqualTo(scale);
        SwingUtilities.invokeAndWait(() -> verifyRow(scale));
        SwingUtilities.invokeAndWait(() -> verifyBadges(scale));
    }

    private static void verifyRow(float scale) {
        final StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture();
        try {
            final IStyle style = fixture.addStyle("HHHH");
            final NodeModel definition = fixture.definition(style);
            final NodeStyleModel font = NodeStyleModel.createNodeStyleModel(definition);
            font.setFontFamilyName(Font.SANS_SERIF);
            font.setFontSize(24);
            font.setColor(Color.RED);
            font.setBackgroundColor(Color.WHITE);
            font.setShape(NodeStyleShape.rectangle);
            NodeBorderModel.setBorderWidth(definition, new Quantity<>(4, LengthUnit.pt));
            NodeBorderModel.setBorderColor(definition, Color.BLUE);
            NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
            NodeBorderModel.setBorderDashMatchesEdgeDash(definition, false);
            final EdgeModel edge = EdgeModel.createEdgeModel(definition);
            edge.setWidth(4);
            edge.setColor(Color.GREEN);
            edge.setDash(Dash.DASHES);
            edge.setStyle(EdgeStyle.EDGESTYLE_LINEAR);
            NodeStyleModel.createNodeStyleModel(fixture.selected).setFontSize(32);

            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int row = rowFor(list, style);
            final Rectangle cell = list.getCellBounds(row, row);
            final BufferedImage image = paintRow(renderer(list, row), cell);
            assertThat(list.getPreferredScrollableViewportSize()).isEqualTo(
                new Dimension(Math.round(200 * scale), Math.round(400 * scale)));
            final Font expectedFont = new Font(Font.SANS_SERIF, Font.PLAIN, 24).deriveFont(24f * scale);
            final FontMetrics expectedMetrics = list.getFontMetrics(expectedFont);
            assertThat(cell.height).as("preview row height").isEqualTo(
                Math.max(Math.round(18 * scale), expectedMetrics.getHeight() + Math.round(6 * scale))
                    + Math.round(12 * scale));
            assertThat(colorBounds(image, Color.RED).getSize()).as("painted preview text").isEqualTo(
                colorBounds(paintPreviewText(style.toString(), expectedFont), Color.RED).getSize());
            final int borderSampleY = Math.round(12 * scale) / 2 + Math.round(2 * scale);
            assertThat(colorRun(image, Color.BLUE, cell.width / 2, borderSampleY, 0, 1))
                .as("converted point-based border width").isCloseTo(Math.round(4 * scale), within(1));
            final int edgeStart = Math.round(8 * scale);
            assertThat(colorRun(image, Color.GREEN, edgeStart + 2, cell.height / 2, 0, 1))
                .as("preview edge width").isCloseTo(Math.round(4 * scale), within(1));
            assertThat(colorRun(image, Color.GREEN, edgeStart + 2, cell.height / 2, 1, 0))
                .as("preview dash length").isCloseTo(Math.round(7 * scale), within(1));

            NodeBorderModel.setBorderDash(definition, Dash.DASHES);
            edge.setDash(Dash.CLOSE_DOTS);
            final BufferedImage dashedBorder = paintRow(renderer(list, row), cell);
            final int blue = Color.BLUE.getRGB();
            final int dashStart = IntStream.range(cell.width / 2, cell.width / 2 + Math.round(14 * scale) + 2)
                .filter(x -> dashedBorder.getRGB(x - 1, borderSampleY) != blue
                    && dashedBorder.getRGB(x, borderSampleY) == blue)
                .findFirst().orElseThrow(() -> new AssertionError("No dash begins along the top border"));
            assertThat(colorRun(dashedBorder, Color.BLUE, dashStart, borderSampleY, 1, 0))
                .as("border dash length independent of edge dash").isCloseTo(Math.round(7 * scale), within(1));

            final Point iconPixel = findAssignAndRemoveIcon(image, list.getBackground(), scale);
            final int menuX = cell.x + cell.width - Math.round(8 * scale) - Math.round(18 * scale) / 2;
            assertThat(list.getToolTipText(hover(list, menuX, cell.y + cell.height / 2))).isEqualTo("styles_panel.menu");
            assertThat(list.getToolTipText(hover(list, cell.x + iconPixel.x, cell.y + iconPixel.y)))
                .isEqualTo("styles_panel.assign_and_remove_overriding_local_formatting");
            final int top = Math.round(3 * scale);
            final int left = Math.round(4 * scale);
            focus(list, FocusEvent.FOCUS_GAINED);
            final BufferedImage focused = paintRow(renderer(list, row), cell);
            StylesPanelTestSupport.assertCenteredRectangle(dashedBorder, focused, 0);
            focus(list, FocusEvent.FOCUS_LOST);

            final int rowY = cell.y + cell.height / 2;
            final int previewX = cell.x + colorBounds(image, Color.RED).x;
            list.dispatchEvent(hover(list, previewX, rowY));
            final BufferedImage hovered = paintRow(renderer(list, row), cell);
            StylesPanelTestSupport.assertCenteredRectangle(dashedBorder, hovered, 0);
            final StyleRowLayout layout = new StyleRowLayout(cell.width, cell.height, 0);
            assertThat(colorRun(hovered, list.getForeground(), left, top, 1, 0))
                .as("solid hover rectangle").isCloseTo(layout.assignAndRemove.x - left - top + Math.round(2 * scale), within(1));
            list.dispatchEvent(hover(list, menuX, rowY));
            assertThat(paintRow(renderer(list, row), cell).getRGB(left, top)).isEqualTo(image.getRGB(left, top));
            list.dispatchEvent(hover(list, cell.x + edgeStart + 2, rowY));
            assertThat(paintRow(renderer(list, row), cell).getRGB(left, top)).isEqualTo(list.getForeground().getRGB());
            list.dispatchEvent(hover(list, cell.x + iconPixel.x, cell.y + iconPixel.y));
            assertThat(paintRow(renderer(list, row), cell).getRGB(left, top)).isEqualTo(image.getRGB(left, top));
            click(list, cell.x + iconPixel.x, cell.y + iconPixel.y);

            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(style);
            assertThat(NodeStyleModel.getFontSize(fixture.selected)).as("overriding local size was removed").isNull();
            assertThat(list.isSelectedIndex(row)).isTrue();
            list.dispatchEvent(hover(list, cell.x, rowY));
            final BufferedImage selected = paintRow(renderer(list, row), cell);
            focus(list, FocusEvent.FOCUS_GAINED);
            StylesPanelTestSupport.assertCenteredRectangle(selected, paintRow(renderer(list, row), cell), Math.round(4 * scale));
            list.dispatchEvent(hover(list, previewX, rowY));
            StylesPanelTestSupport.assertCenteredRectangle(selected, paintRow(renderer(list, row), cell), Math.round(4 * scale));
            focus(list, FocusEvent.FOCUS_LOST);
            verifyFollowSelection(fixture, scale);
        }
        finally {
            // Let the Styles tab finish its queued scroll and layout before restoring the controller.
            SwingUtilities.invokeLater(fixture::close);
        }
    }

    private static void verifyFollowSelection(StyleAssignmentTestFixture fixture, float scale) {
        final ResourceController resources = ResourceController.getResourceController();
        final String iconPath = "/images/sync.svg" + ResourceController.USE_ACCENT_COLOR_QUERY;
        final URL url = StylesPanelDisplayScaleTest.class.getResource("/images/sync.svg");
        final Icon icon = IconFactory.getInstance().getIcon(url, IconFactory.DEFAULT_UI_ICON_HEIGHT);
        when(resources.getIcon(iconPath)).thenReturn(icon);
        for (int i = 0; i < 6; i++)
            fixture.addStyle("Before " + i);
        final IStyle current = fixture.addStyle("Current");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        final StylesPanel panel = fixture.openStylesPanel();
        final JList<StyleListItem> list = styleList(panel);
        final JToggleButton toggle = followSelection(panel);
        panel.setSize(Math.round(600 * scale), Math.round(320 * scale));
        panel.doLayout();
        toggle.getParent().doLayout();
        final int right = toggle.getX() + toggle.getWidth();
        for (int width = right; width >= right - Math.round(12 * scale); width--) {
            panel.setSize(width, panel.getHeight());
            panel.doLayout();
            toggle.getParent().doLayout();
            assertThat(new Rectangle(toggle.getParent().getSize()).contains(toggle.getBounds()))
                .as("Follow selection fits at width %s", width).isTrue();
        }
        assertThat(toggle.getIcon()).isSameAs(icon);
        final int width = toggle.getWidth();
        final int height = toggle.getHeight();
        final BufferedImage rendered = paint(toggle, width, height);
        toggle.setIcon(null);
        final BufferedImage empty = paint(toggle, width, height);
        toggle.setIcon(icon);
        assertThat(rendered.getRGB(0, 0, width, height, null, 0, width))
            .isNotEqualTo(empty.getRGB(0, 0, width, height, null, 0, width));
        final JViewport viewport = (JViewport) list.getParent();
        viewport.setSize(panel.getWidth(), Math.round(80 * scale));
        viewport.doLayout();
        final int index = rowFor(list, current);
        final Rectangle cell = list.getCellBounds(index, index);
        assertThat(viewport.getViewRect().intersects(cell)).isFalse();

        toggle.dispatchEvent(press(toggle, new Rectangle(toggle.getSize())));
        toggle.dispatchEvent(new MouseEvent(toggle, MouseEvent.MOUSE_RELEASED, 0, 0,
            rendered.getWidth() / 2, rendered.getHeight() / 2, 1, false, MouseEvent.BUTTON1));

        assertThat(toggle.isSelected()).isTrue();
        assertThat(viewport.getViewRect().contains(cell)).isTrue();
    }

    private static BufferedImage paintPreviewText(String text, Font font) {
        final BufferedImage image = new BufferedImage(200, 80, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.RED);
            g.setFont(font);
            g.drawString(text, 0, g.getFontMetrics().getAscent());
        }
        finally {
            g.dispose();
        }
        return image;
    }

    private static Point findAssignAndRemoveIcon(BufferedImage row, Color background, float scale) {
        final int size = Math.round(17 * scale);
        final int buttonSize = Math.round(18 * scale);
        final int x = row.getWidth() - Math.round(8 * scale) - 2 * buttonSize + (buttonSize - size) / 2;
        final int y = (row.getHeight() - buttonSize) / 2 + (buttonSize - size) / 2;
        final URL resource = ResourceController.getResourceController().getIconResource(
            "/images/stylePaneAssignAndRemove.svg" + ResourceController.USE_ACCENT_COLOR_QUERY);
        final Icon icon = FreeplaneIconFactory.createSVGIcon(resource, size);
        final BufferedImage expected = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = expected.createGraphics();
        try {
            g.setColor(background);
            g.fillRect(0, 0, size, size);
            icon.paintIcon(null, g, 0, 0);
        }
        finally {
            g.dispose();
        }
        assertThat(row.getRGB(x, y, size, size, null, 0, size)).as("painted Assign and remove icon")
            .containsExactly(expected.getRGB(0, 0, size, size, null, 0, size));
        for (int dx = 0; dx < size; dx++)
            for (int dy = 0; dy < size; dy++)
                if (expected.getRGB(dx, dy) != background.getRGB())
                    return new Point(x + dx, y + dy);
        throw new AssertionError("Assign and remove icon is blank");
    }

    private static void verifyBadges(float scale) {
        final StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture();
        try {
            final IStyle style = fixture.addStyle("Current");
            final IStyle other = fixture.addStyle("Other");
            final NodeModel definition = fixture.definition(style);
            final String details = "Details of this style";
            final DetailModel detail = DetailModel.createDetailText(definition);
            detail.setText(details);
            final TextController textController = mock(TextController.class);
            when(fixture.mode.getExtension(TextController.class)).thenReturn(textController);
            when(textController.getTransformedObjectNoFormattingNoThrow(definition, detail, details)).thenReturn(details);
            final Color previewColor = new Color(0x9a2720);
            final NodeStyleModel font = NodeStyleModel.createNodeStyleModel(definition);
            font.setColor(previewColor);
            final EdgeModel edge = EdgeModel.createEdgeModel(definition);
            edge.setColor(Color.GREEN);
            edge.setWidth(3);
            edge.setStyle(EdgeStyle.EDGESTYLE_LINEAR);
            font.setFontFamilyName(Font.SANS_SERIF);
            font.setFontSize(16);
            font.setShape(NodeStyleShape.rectangle);
            font.setBackgroundColor(Color.WHITE);
            NodeBorderModel.setBorderWidth(definition, new Quantity<>(8, LengthUnit.pt));
            NodeBorderModel.setBorderColor(definition, Color.MAGENTA);
            NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
            LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
            LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                new LocalModificationTracker.Item("Font size", () -> {})));
            try {
                final StylesPanel panel = fixture.openStylesPanel();
                final JList<StyleListItem> list = styleList(panel);
                list.setForeground(Color.BLUE);
                list.setBackground(new Color(0x50F060));
                list.setFont(list.getFont().deriveFont(22f * scale));
                list.setSize(Math.round(130 * scale), list.getHeight());
                final int row = rowFor(list, style);
                final Rectangle cell = list.getCellBounds(row, row);
                final BufferedImage rendered = paintRow(renderer(list, row), cell);
                final Rectangle stylesBadge = verifyBadgeColors(rendered, Color.BLUE, Color.WHITE);
                final int verticalPadding = Math.round(12 * scale);
                final Font styleFont = new Font(Font.SANS_SERIF, Font.PLAIN, 16).deriveFont(16f * scale);
                final int previewHeight = list.getFontMetrics(styleFont).getHeight() + Math.round(6 * scale);
                assertThat(cell.height).as("current row preserves its minimized height")
                    .isEqualTo(previewHeight + verticalPadding);
                assertThat(renderer(list, row).getPreferredSize().height).as("current renderer keeps its text-height allowance")
                    .isEqualTo(list.getFontMetrics(list.getFont()).getHeight() + Math.round(6 * scale) + verticalPadding);
                final int border = Math.round(8 * scale);
                final int starSize = Math.min(Math.round(14 * scale), previewHeight - 2 * border - 2);
                assertThat(starSize).isPositive();
                final Rectangle preview = new StyleRowLayout(cell.width, cell.height, 0).style;
                final int starX = StyleModificationMarker.boundsIn(preview).x - starSize;
                assertThat(starX + starSize).isLessThanOrEqualTo(stylesBadge.x);
                final int starY = verticalPadding / 2 + (previewHeight - starSize) / 2;
                final BufferedImage expectedStar = assignmentIconOnWhite("styleAssignmentExplicit", starSize);
                assertThat(rendered.getRGB(starX, starY, starSize, starSize, null, 0, starSize))
                    .as("whole star inside the thick border and left of the local modification marker")
                    .containsExactly(expectedStar.getRGB(0, 0, starSize, starSize, null, 0, starSize));
                assertThat(rendered.getRGB(starX, verticalPadding / 2 + border - 2))
                    .as("top border is not covered")
                    .isEqualTo(Color.MAGENTA.getRGB());

                final int edgeWidth = Math.round(28 * scale);
                final int markWidth = Math.round(12 * scale);
                final int markTop = (cell.height - markWidth) / 2;
                final Rectangle markSlot = new Rectangle(edgeWidth, markTop, markWidth, markWidth);
                final Color markColor = list.getSelectionForeground();
                final Point down = paintedMark(rendered, markSlot, markColor);
                final Rectangle paintedEdge = colorBounds(rendered, Color.GREEN);
                final Rectangle paintedBorder = colorBounds(rendered, Color.MAGENTA);
                assertThat(down.x).isGreaterThanOrEqualTo(paintedEdge.x + paintedEdge.width);
                assertThat(down.x).isLessThan(paintedBorder.x);
                click(list, cell.x + down.x, cell.y + down.y);
                final Rectangle expandedCell = list.getCellBounds(row, row);
                final BufferedImage expanded = paintRow(renderer(list, row), expandedCell);
                assertThat(expandedCell.height).isGreaterThan(cell.height);
                assertThat(expanded.getRGB(starX, starY, starSize, starSize, null, 0, starSize))
                    .containsExactly(expectedStar.getRGB(0, 0, starSize, starSize, null, 0, starSize));
                assertThat(expanded.getRGB(0, 0, edgeWidth, cell.height, null, 0, edgeWidth))
                    .containsExactly(rendered.getRGB(0, 0, edgeWidth, cell.height, null, 0, edgeWidth));
                assertThat(expanded.getRGB(stylesBadge.x, stylesBadge.y, stylesBadge.width, stylesBadge.height, null, 0, stylesBadge.width))
                    .containsExactly(rendered.getRGB(stylesBadge.x, stylesBadge.y, stylesBadge.width, stylesBadge.height, null, 0, stylesBadge.width));
                final int menuX = cell.x + cell.width - Math.round(8 * scale) - Math.round(18 * scale) / 2;
                final int rowY = cell.y + cell.height / 2;
                assertThat(list.getToolTipText(hover(list, menuX, rowY))).isEqualTo("styles_panel.menu");
                assertThat(list.getToolTipText(hover(list, menuX - Math.round(18 * scale), rowY)))
                    .isEqualTo("styles_panel.assign_and_remove_overriding_local_formatting");
                assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(style);
                final Point up = paintedMark(expanded, markSlot, markColor);
                assertThat(up.x).isEqualTo(down.x);
                click(list, expandedCell.x + up.x, expandedCell.y + up.y);
                assertThat(list.getCellBounds(row, row).height).isEqualTo(cell.height);

                final JComboBox<IStyle> selector = new JComboBox<>(new IStyle[] {style});
                selector.setForeground(Color.YELLOW);
                selector.setBackground(new Color(0x15F438));
                final JLayer<JComponent> layer = StyleBoxModificationLayerTest.wrapStyleSelector(selector, fixture.selected);
                new JPanel().add(layer);
                layer.setSize(300, Math.round(32 * scale));
                layer.doLayout();
                selector.doLayout();
                final Rectangle formatBadge = verifyBadgeColors(paint(layer, layer.getWidth(), layer.getHeight()),
                    Color.YELLOW, Color.BLACK);
                final JButton selectorButton = Arrays.stream(selector.getComponents()).filter(JButton.class::isInstance)
                    .map(JButton.class::cast).findFirst().orElseThrow(() -> new AssertionError("Format selector arrow not found"));
                final Rectangle arrow = new Rectangle(selectorButton.getSize());
                if (selectorButton.getX() < selector.getWidth() / 2) {
                    arrow.width = Math.round(22 * scale);
                    arrow.x = selectorButton.getWidth() - arrow.width;
                }

                final int size = Math.round(14 * scale);
                assertThat(stylesBadge.width).as("Styles badge diameter").isCloseTo(size, within(2));
                assertThat(formatBadge.width).as("Format badge diameter").isEqualTo(stylesBadge.width);
                assertThat(formatBadge.x + formatBadge.width).isLessThanOrEqualTo(selectorButton.getX() + arrow.x);
                try (MockedStatic<LocalModificationMenu> menu = mockStatic(LocalModificationMenu.class, CALLS_REAL_METHODS)) {
                    menu.when(() -> LocalModificationMenu.show(any(), anyInt(), anyInt(), any())).thenAnswer(call -> null);
                    click(list, cell.x + stylesBadge.x + stylesBadge.width / 2, cell.y + stylesBadge.y + stylesBadge.height / 2);
                    final MouseEvent badgePress = press(selector, formatBadge);
                    layer.getUI().eventDispatched(badgePress, layer);
                    assertThat(badgePress.isConsumed()).isTrue();
                    final MouseEvent arrowPress = press(selectorButton, arrow);
                    layer.getUI().eventDispatched(arrowPress, layer);
                    assertThat(arrowPress.isConsumed()).isFalse();
                    menu.verify(() -> LocalModificationMenu.show(eq(list), anyInt(), anyInt(), same(fixture.selected)));
                    menu.verify(() -> LocalModificationMenu.show(eq(layer), anyInt(), anyInt(), same(fixture.selected)));
                }

                list.setSize(Math.round(86 * scale), list.getHeight());
                LogicalStyleModel.createExtension(fixture.selected).setStyle(other);
                panel.nodeChanged(null);
                final Rectangle narrowCell = list.getCellBounds(row, row);
                final BufferedImage narrow = paintRow(renderer(list, row), narrowCell);
                final Rectangle edgeSample = colorBounds(narrow, Color.GREEN);
                final Point narrowMark = paintedMark(narrow, markSlot, list.getForeground());
                assertThat(narrowMark.x).isGreaterThanOrEqualTo(edgeSample.x + edgeSample.width);
                click(list, narrowCell.x + (int) edgeSample.getCenterX(), narrowCell.y + (int) edgeSample.getCenterY());
                assertThat(LogicalStyleModel.getStyle(fixture.selected)).as("the edge assigns even when the mark uses all the preview width")
                    .isEqualTo(style);
                assertThat(list.getCellBounds(row, row).height).isEqualTo(cell.height);

                list.setSize(Math.round(200 * scale), list.getHeight());
                LogicalStyleModel.createExtension(fixture.selected).setStyle(other);
                panel.nodeChanged(null);
                final Rectangle unassignedCell = list.getCellBounds(row, row);
                final BufferedImage unassigned = paintRow(renderer(list, row), unassignedCell);
                final Rectangle name = colorBounds(unassigned, previewColor);
                click(list, unassignedCell.x + (int) name.getCenterX(), unassignedCell.y + (int) name.getCenterY());
                assertThat(LogicalStyleModel.getStyle(fixture.selected)).as("clicking the painted name assigns the style")
                    .isEqualTo(style);
                assertThat(list.getCellBounds(row, row).height).isEqualTo(cell.height);
            }
            finally {
                LocalModificationTracker.publish(null, 0, Collections.emptyList());
            }
        }
        finally {
            SwingUtilities.invokeLater(fixture::close);
        }
    }

    private static Point paintedMark(BufferedImage row, Rectangle slot, Color color) {
        final Rectangle mark = colorBounds(row.getSubimage(slot.x, slot.y, slot.width, slot.height), color);
        final Point point = new Point(slot.x + (int) mark.getCenterX(), slot.y + (int) mark.getCenterY());
        assertThat(row.getRGB(point.x, point.y)).isEqualTo(color.getRGB());
        return point;
    }

    private static Rectangle verifyBadgeColors(BufferedImage image, Color background, Color countColor) {
        // Exclude the style name, which can use the same foreground color as the badge.
        final int rightHalfX = image.getWidth() / 2;
        final BufferedImage rightHalf = image.getSubimage(rightHalfX, 0, image.getWidth() - rightHalfX, image.getHeight());
        final Rectangle badge = colorBounds(rightHalf, background);
        badge.translate(rightHalfX, 0);

        // Blue-to-white and yellow-to-black blends keep blue unchanged and red equal to green.
        final Rectangle countArea = new Rectangle(badge);
        countArea.grow(-badge.width / 4, -badge.height / 4);
        final int[] countPixels = image.getRGB(countArea.x, countArea.y, countArea.width, countArea.height,
            null, 0, countArea.width);
        assertThat(Arrays.stream(countPixels).mapToObj(Color::new).anyMatch(pixel ->
            pixel.getBlue() == countColor.getBlue() && pixel.getRed() == pixel.getGreen()
                && pixel.getRed() != background.getRed()))
            .as("badge count uses %s on %s", countColor, background).isTrue();
        return badge;
    }

    private static MouseEvent hover(JComponent component, int x, int y) {
        return new MouseEvent(component, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false);
    }

    private static MouseEvent press(JComponent component, Rectangle bounds) {
        return new MouseEvent(component, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
            bounds.x + bounds.width / 2, bounds.y + bounds.height / 2, 1, false, MouseEvent.BUTTON1);
    }

    private static Rectangle colorBounds(BufferedImage image, Color color) {
        final Rectangle bounds = new Rectangle(0, 0, -1, -1);
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if (image.getRGB(x, y) == color.getRGB())
                    bounds.add(new Rectangle(x, y, 1, 1));
        assertThat(bounds.isEmpty()).as("image contains %s", color).isFalse();
        return bounds;
    }

    private static int colorRun(BufferedImage image, Color color, int x, int y, int dx, int dy) {
        assertThat(image.getRGB(x, y)).as("stroke at (%s, %s)", x, y).isEqualTo(color.getRGB());
        return countColor(image, color, x, y, dx, dy) + countColor(image, color, x - dx, y - dy, -dx, -dy);
    }

    private static int countColor(BufferedImage image, Color color, int x, int y, int dx, int dy) {
        int count = 0;
        while (x >= 0 && x < image.getWidth() && y >= 0 && y < image.getHeight()
                && image.getRGB(x, y) == color.getRGB()) {
            count++;
            x += dx;
            y += dy;
        }
        return count;
    }

    @Test
    public void scalesStylesTabAndFormatBadge() throws Exception {
        final Path java = Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java");
        final String classpath = testClasspath();
        final Path log = Files.createTempFile("freeplane-styles-display-scale", ".log");
        try {
            for (String scale : new String[] {"1", "1.5"}) {
                final Process process = new ProcessBuilder(java.toString(), "-Djava.awt.headless=" + GraphicsEnvironment.isHeadless(),
                    "-cp", classpath, StylesPanelDisplayScaleTest.class.getName(), scale)
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start();
                if (!process.waitFor(60, TimeUnit.SECONDS)) {
                    process.destroyForcibly().waitFor();
                    throw new AssertionError("Timed out at scale " + scale + ":\n" + readLog(log));
                }
                assertThat(process.exitValue()).as("scale %s output:%n%s", scale, readLog(log)).isZero();
            }
        }
        finally {
            Files.deleteIfExists(log);
        }
    }

    private static String readLog(Path log) throws Exception {
        return new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
    }

    private static String testClasspath() throws Exception {
        final Set<String> entries = new LinkedHashSet<>();
        for (ClassLoader loader = StylesPanelDisplayScaleTest.class.getClassLoader(); loader != null; loader = loader.getParent())
            if (loader instanceof URLClassLoader)
                for (URL url : ((URLClassLoader) loader).getURLs())
                    if ("file".equals(url.getProtocol()))
                        entries.add(Paths.get(url.toURI()).toString());
        entries.add(System.getProperty("java.class.path"));
        return String.join(File.pathSeparator, entries);
    }
}
