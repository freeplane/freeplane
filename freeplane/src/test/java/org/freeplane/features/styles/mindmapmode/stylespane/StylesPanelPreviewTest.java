package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.ColorUtils;
import org.freeplane.features.cloud.CloudModel;
import org.freeplane.features.edge.AutomaticEdgeColor;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.edge.EdgeStyle;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeBorderModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.AutomaticLayoutController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleCondition;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelPreviewTest {
    private StylePreviewTestFixture fixture;
    private final StyleLookReader reader = new StyleLookReader();

    @Before
    public void setUp() {
        fixture = new StylePreviewTestFixture();
    }

    @After
    public void tearDown() throws Exception {
        if (fixture != null) {
            try {
                SwingUtilities.invokeAndWait(() -> {});
            }
            finally {
                fixture.close();
            }
        }
    }

    @Test
    public void paintsTheFullStyleFontAndFitsTheRow() throws Exception {
        final IStyle style = fixture.addStyle("Preview");
        final NodeStyleModel font = format(fixture.definition(style));
        font.setFontFamilyName(Font.SERIF);
        font.setFontSize(40);
        font.setBold(true);
        font.setItalic(true);
        font.setUnderlined(true);
        font.setStrikedThrough(true);
        font.setColor(Color.RED);
        final StyleLook look = preview(style);

        assertThat(look.font.getFamily()).isEqualTo(Font.SERIF);
        assertThat(look.font.getSize()).isEqualTo(40);
        assertThat(look.font.isBold()).isTrue();
        assertThat(look.font.isItalic()).isTrue();
        assertThat(look.font.getAttributes().get(TextAttribute.UNDERLINE)).isEqualTo(TextAttribute.UNDERLINE_ON);
        assertThat(look.font.getAttributes().get(TextAttribute.STRIKETHROUGH)).isEqualTo(TextAttribute.STRIKETHROUGH_ON);
        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final int row = rowFor(list, style);
            final int height = list.getCellBounds(row, row).height;
            assertThat(height).isGreaterThan(list.getFontMetrics(UITools.scale(look.font)).getHeight());
            assertThat(paintRow(list, row, height)).contains(Color.RED.getRGB());
            final int headingHeight = list.getCellBounds(0, 0).height;
            assertThat(headingHeight).isLessThan(height);
        });
    }

    @Test
    public void resolvesFontAttributesIndependently() {
        final IStyle style = fixture.addStyle("Not bold");
        format(fixture.definition(style)).setBold(false);
        final NodeStyleModel local = format(fixture.selected);
        local.setBold(true);
        local.setFontFamilyName(Font.SANS_SERIF);
        local.setFontSize(26);
        local.setItalic(false);
        local.setUnderlined(false);
        final IStyle defaultStyle = MapStyleModel.DEFAULT_STYLE;
        format(fixture.addStyle(defaultStyle)).setStrikedThrough(true);

        final Font mixed = preview(style).font;
        assertThat(mixed.isBold()).isFalse();
        assertThat(mixed.getSize()).isEqualTo(26);
        assertThat(mixed.getAttributes().get(TextAttribute.STRIKETHROUGH)).isEqualTo(TextAttribute.STRIKETHROUGH_ON);

        final Font onlyStrikethrough = reader.readPreview(fixture.map, defaultStyle, null).font;
        assertThat(onlyStrikethrough.getAttributes().get(TextAttribute.STRIKETHROUGH))
            .isEqualTo(TextAttribute.STRIKETHROUGH_ON);
    }

    @Test
    public void remeasuresRowsWhenTheSelectedNodesFontSizeChanges() throws Exception {
        final IStyle style = fixture.addStyle("Uses local size");
        final NodeStyleModel local = format(fixture.selected);
        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            final int index = rowFor(list, style);
            final int original = list.getCellBounds(index, index).height;

            local.setFontSize(42);
            panel.onSelect(fixture.selected);
            final int larger = list.getCellBounds(index, index).height;

            local.setFontSize(null);
            panel.nodeChanged(null);
            final int restored = list.getCellBounds(index, index).height;
            assertThat(larger).isGreaterThan(original);
            assertThat(restored).isEqualTo(original);
        });
    }

    @Test
    public void usesDirectStyleValuesBeforeLocalValuesForBackgroundAndCloud() {
        final NodeModel parent = new NodeModel(fixture.map);
        parent.setParent(fixture.root);
        fixture.selected.setParent(parent);
        final Color outerCloud = new Color(32, 96, 0, 87);
        final Color innerCloud = new Color(255, 0, 0, 90);
        final Color localCloud = new Color(0, 128, 128, 125);
        final Color styleCloud = new Color(0, 128, 0, 120);
        final Color localBackground = new Color(200, 190, 0, 150);
        final Color styleBackground = new Color(0, 0, 255, 115);
        CloudModel.createModel(fixture.root).setColor(outerCloud);
        CloudModel.createModel(parent).setColor(innerCloud);
        CloudModel.createModel(fixture.selected).setColor(localCloud);
        format(fixture.selected).setBackgroundColor(localBackground);
        final IStyle both = fixture.addStyle("Cloud and background");
        CloudModel.createModel(fixture.definition(both)).setColor(styleCloud);
        format(fixture.definition(both)).setBackgroundColor(styleBackground);
        final IStyle backgroundOnly = fixture.addStyle("Background only");
        format(fixture.definition(backgroundOnly)).setBackgroundColor(styleBackground);
        final IStyle cloudOnly = fixture.addStyle("Cloud only");
        CloudModel.createModel(fixture.definition(cloudOnly)).setColor(styleCloud);

        final Color ancestors = blend(innerCloud, blend(outerCloud, Color.WHITE));
        assertThat(preview(both).background).isEqualTo(blend(styleBackground, blend(styleCloud, ancestors)));
        assertThat(preview(backgroundOnly).background).isEqualTo(blend(styleBackground, blend(localCloud, ancestors)));
        assertThat(preview(cloudOnly).background).isEqualTo(blend(localBackground, blend(styleCloud, ancestors)));
    }

    @Test
    public void paintsDottedYellowBorderWhenColorAndDashMatchEdge() throws Exception {
        final NodeModel defaultStyle = fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
        NodeBorderModel.setBorderDashMatchesEdgeDash(defaultStyle, true);
        NodeBorderModel.setBorderColor(defaultStyle, Color.GREEN);
        final IStyle style = fixture.addStyle("One");
        final NodeModel definition = fixture.definition(style);
        NodeStyleModel.setShape(definition, NodeStyleShape.rectangle);
        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, true);
        NodeBorderModel.setBorderWidth(definition, new Quantity<>(5, LengthUnit.px));
        final EdgeModel edge = EdgeModel.createEdgeModel(definition);
        edge.setColor(Color.YELLOW);
        edge.setDash(Dash.CLOSE_DOTS);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            list.setBackground(Color.WHITE);
            final int row = rowFor(list, style);
            final int height = list.getCellBounds(row, row).height;
            final int width = list.getWidth();
            final int[] pixels = paintRow(list, row, height);
            final int borderY = StyleRowLayout.ROW_VERTICAL_PADDING / 2 + StyleRowLayout.scaled(2);
            final int middle = borderY * width + width / 2;

            assertThat(Arrays.copyOfRange(pixels, middle - 40, middle + 40))
                .as("top border, excluding the edge sample and the corners")
                .contains(Color.YELLOW.getRGB(), Color.WHITE.getRGB())
                .doesNotContain(Color.GREEN.getRGB());
        });
    }

    @Test
    public void resolvesBorderColorAndDashIndependently() {
        final IStyle style = fixture.addStyle("Border and edge");
        final NodeModel definition = fixture.definition(style);
        final EdgeModel edge = EdgeModel.createEdgeModel(definition);
        edge.setColor(Color.YELLOW);
        edge.setDash(Dash.CLOSE_DOTS);
        NodeBorderModel.setBorderColor(definition, Color.BLUE);
        NodeBorderModel.setBorderDash(definition, Dash.DASHES);

        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, true);
        NodeBorderModel.setBorderDashMatchesEdgeDash(definition, false);
        final StyleLook matchingColor = reader.readPreview(fixture.map, style, null);

        assertThat(matchingColor.border).isEqualTo(Color.YELLOW);
        assertThat(matchingColor.borderDash).isEqualTo(Dash.DASHES);

        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
        NodeBorderModel.setBorderDashMatchesEdgeDash(definition, true);
        final StyleLook matchingDash = reader.readPreview(fixture.map, style, null);

        assertThat(matchingDash.border).isEqualTo(Color.BLUE);
        assertThat(matchingDash.borderDash).isEqualTo(Dash.CLOSE_DOTS);
    }

    @Test
    public void resolvesEachDrawnShapeBorderAndEdgeProperty() {
        final IStyle style = fixture.addStyle("Shape and Edge line type");
        NodeStyleModel.setShape(fixture.definition(style), NodeStyleShape.rectangle);
        EdgeModel.createEdgeModel(fixture.definition(style)).setDash(Dash.DASHES);
        NodeBorderModel.setBorderColor(fixture.selected, Color.MAGENTA);
        NodeBorderModel.setBorderColorMatchesEdgeColor(fixture.selected, false);
        NodeBorderModel.setBorderWidthMatchesEdgeWidth(fixture.selected, true);
        EdgeModel.createEdgeModel(fixture.selected).setWidth(4);
        EdgeModel.createEdgeModel(fixture.addStyle(MapStyleModel.DEFAULT_STYLE)).setStyle(EdgeStyle.EDGESTYLE_LINEAR);

        final StyleLook look = preview(style);
        assertThat(look.shape).isEqualTo(NodeStyleShape.rectangle);
        assertThat(look.border).isEqualTo(Color.MAGENTA);
        assertThat(look.borderWidth).isEqualTo(4 * UITools.FONT_SCALE_FACTOR);
        assertThat(look.edge.width).isEqualTo(4);
        assertThat(look.edge.style).isEqualTo(EdgeStyle.EDGESTYLE_LINEAR);
        assertThat(look.edge.dash).isEqualTo(Dash.DASHES);
    }

    @Test
    public void showsDirectStyleEdgeColorWithAutomaticEdgeColorEnabled() {
        final IStyle style = MapStyleModel.DEFAULT_STYLE;
        EdgeModel.createEdgeModel(fixture.addStyle(style)).setColor(Color.BLUE);
        fixture.root.addExtension(new AutomaticEdgeColor(AutomaticEdgeColor.Rule.FOR_LEVELS, 0));
        when(fixture.mode.getExtension(AutomaticLayoutController.class)).thenReturn(mock(AutomaticLayoutController.class));
        final Color before = fixture.edges.getColor(fixture.selected, StyleOption.FOR_UNSELECTED_NODE);
        assertThat(before).isNotEqualTo(Color.BLUE);

        assertThat(preview(style).edge.color).isEqualTo(Color.BLUE);
        assertThat(fixture.edges.getColor(fixture.selected, StyleOption.FOR_UNSELECTED_NODE)).isEqualTo(before);
    }

    @Test
    public void evaluatesFallbackRulesAgainstTheCurrentAssignment() {
        final IStyle oldStyle = fixture.addStyle("Old style");
        format(fixture.definition(oldStyle)).setBackgroundColor(Color.YELLOW);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(oldStyle);
        final IStyle matched = fixture.addStyle("Conditional match");
        format(fixture.definition(matched)).setColor(Color.CYAN);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true,
            new StyleCondition(oldStyle), matched, false);
        final IStyle target = fixture.addStyle("Previewed style");

        final StyleLook look = preview(target);
        assertThat(look.foreground).isEqualTo(Color.CYAN);
        assertThat(look.background).isEqualTo(Color.WHITE);
        assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(oldStyle);
        assertThat(fixture.selection.getSelected()).isSameAs(fixture.selected);
        assertThat(fixture.logicalStyles.getStyles(fixture.selected, StyleOption.STYLES_ONLY)).containsExactly(
            oldStyle, matched, MapStyleModel.DEFAULT_STYLE);
    }

    @Test
    public void usesTheMapBackgroundWhenNoNodeIsSelected() {
        final IStyle style = fixture.addStyle("No selected node");
        final Color cloud = new Color(0, 128, 0, 125);
        final Color background = new Color(0, 0, 255, 100);
        CloudModel.createModel(fixture.definition(style)).setColor(cloud);
        format(fixture.definition(style)).setBackgroundColor(background);

        final StyleLook look = reader.readPreview(fixture.map, style, null);
        assertThat(look.background).isEqualTo(blend(background, blend(cloud, Color.WHITE)));
    }

    private static Color blend(Color color, Color background) {
        return ColorUtils.blendColors(color, background);
    }

    private static NodeStyleModel format(NodeModel node) {
        return NodeStyleModel.createNodeStyleModel(node);
    }

    private StyleLook preview(IStyle style) {
        return reader.readPreview(fixture.map, style, fixture.selected);
    }

    @SuppressWarnings("unchecked")
    private static JList<StyleListItem> styleList(StylesPanel panel) {
        final JScrollPane scroll = (JScrollPane) Arrays.stream(panel.getComponents())
            .filter(JScrollPane.class::isInstance).findFirst().get();
        final JList<StyleListItem> list = (JList<StyleListItem>) scroll.getViewport().getView();
        list.setSize(300, 400);
        return list;
    }

    private static int rowFor(JList<StyleListItem> list, IStyle style) {
        for (int i = 0; i < list.getModel().getSize(); i++) {
            if (style.equals(list.getModel().getElementAt(i).style))
                return i;
        }
        throw new AssertionError("Style row not found: " + style);
    }

    private static int[] paintRow(JList<StyleListItem> list, int index, int height) {
        final int width = list.getWidth();
        final Component row = list.getCellRenderer().getListCellRendererComponent(list,
            list.getModel().getElementAt(index), index, false, false);
        row.setSize(width, height);
        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            row.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
        return image.getRGB(0, 0, width, height, null, 0, width);
    }
}
