package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.click;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.ImageIcon;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JToolTip;
import javax.swing.JViewport;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.HtmlLayoutTestSupport;
import org.freeplane.core.util.ColorUtils;
import org.freeplane.features.attribute.Attribute;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.cloud.CloudModel;
import org.freeplane.features.cloud.CloudShape;
import org.freeplane.features.edge.AutomaticEdgeColor;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.edge.EdgeStyle;
import org.freeplane.features.icon.NamedIcon;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.nodestyle.NodeBorderModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.styles.AutomaticLayoutController;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.PredefinedStyleTestSupport;
import org.freeplane.features.styles.StyleCondition;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.RecordingStylesPanel;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.view.swing.map.FreeplaneTooltip;
import org.freeplane.view.swing.map.TooltipTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelPreviewTest {
    private static final Color PREVIEW_TEXT = new Color(0xad0187);
    private static final Color DETAILS_TEXT = new Color(0xe12c09);
    private static final Color NOTE_TEXT = new Color(0x0038c5);
    private static final Color CLOUD = new Color(0x41b7ec);
    private static final Color[] ICON_COLORS = {Color.RED, Color.BLUE, Color.ORANGE, Color.MAGENTA, Color.CYAN};

    private StylePreviewTestFixture fixture;
    private TextController textController;
    private StyleLookReader reader;

    private StyleRowMetrics rowMetrics;

    @Before
    public void setUp() throws Exception {
        fixture = new StylePreviewTestFixture();
        rowMetrics = new StyleRowMetrics();
        reader = new StyleLookReader(rowMetrics);
        textController = mock(TextController.class);
        when(fixture.mode.getExtension(TextController.class)).thenReturn(textController);
        when(textController.getTransformedObjectNoFormattingNoThrow(any(), any(), any()))
            .thenAnswer(call -> call.getArgument(2));
        when(textController.getTransformedText(any(), any(), any())).thenAnswer(call -> call.getArgument(2).toString());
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
        final NodeModel definition = fixture.definition(style);
        format(definition).setBold(false);
        format(fixture.selected).setFontSize(26);
        final NodeModel defaults = fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
        format(defaults).setBold(true);
        format(defaults).setFontSize(18);
        format(defaults).setItalic(true);

        final NodeStyleController styles = NodeStyleController.getController(fixture.mode);
        final Font font = preview(style).font;
        assertThat(font).isEqualTo(styles.getFont(definition, StyleOption.FOR_UNSELECTED_NODE));
        assertThat(font.isBold()).isFalse();
        assertThat(font.isItalic()).isTrue();
        assertThat(font.getSize()).isEqualTo(18);

        final NodeModel strikeOnly = PredefinedStyleTestSupport.predefinedStyleNode(MapStyleModel.DEFAULT_STYLE);
        format(strikeOnly).setStrikedThrough(true);
        assertThat(reader.readPreview(strikeOnly).font)
            .isEqualTo(styles.getFont(strikeOnly, StyleOption.FOR_UNSELECTED_NODE));
    }

    @Test
    public void keepsPreviewFormattingWhenSelectionChanges() throws Exception {
        final IStyle style = fixture.addStyle("Bold");
        final NodeStyleModel definition = format(fixture.definition(style));
        definition.setBold(true);
        final NodeModel other = new NodeModel(fixture.map);
        other.setParent(fixture.root);
        format(other).setFontSize(12);
        format(other).setColor(Color.BLUE);
        EdgeModel.createEdgeModel(other).setColor(Color.GREEN);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            final BufferedImage original = rowImage(list, style);
            final Rectangle preview = previewBox(list, original.getHeight());
            preview.add(new Rectangle(rowMetrics.rowInset, 0, rowMetrics.edgeWidth, original.getHeight()));

            format(fixture.selected).setFontSize(42);
            panel.nodeChanged(null);
            assertSamePreview(rowImage(list, style), original, preview);

            when(fixture.selection.getSelected()).thenReturn(other);
            panel.onSelect(other);
            assertSamePreview(rowImage(list, style), original, preview);

            when(fixture.selection.getSelected()).thenReturn(null);
            panel.nodeChanged(null);
            assertSamePreview(rowImage(list, style), original, preview);

            definition.setFontSize(36);
            panel.nodeChanged(null);
            assertThat(cell(list, style).height).isGreaterThan(original.getHeight());
        });
    }

    private static void assertSamePreview(BufferedImage actual, BufferedImage original, Rectangle preview) {
        assertThat(actual.getHeight()).isEqualTo(original.getHeight());
        assertThat(pixels(actual, preview)).containsExactly(pixels(original, preview));
    }

    @Test
    public void blendsStyleBackgroundOverStyleMapClouds() {
        final NodeModel definition = styleMapNode(fixture.addStyle("Cloud and background"));
        final NodeModel defaults = fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
        final Color outer = new Color(32, 96, 0, 87);
        final Color inner = new Color(255, 0, 0, 90);
        final Color inheritedCloud = new Color(0, 128, 128, 125);
        final Color directCloud = new Color(0, 128, 0, 120);
        final Color inheritedBackground = new Color(200, 190, 0, 150);
        final Color directBackground = new Color(0, 0, 255, 115);
        CloudModel.createModel(fixture.root).setColor(Color.BLACK);
        CloudModel.createModel(fixture.selected).setColor(Color.MAGENTA);
        format(fixture.selected).setBackgroundColor(Color.RED);
        CloudModel.createModel(definition.getMap().getRootNode()).setColor(outer);
        CloudModel.createModel(definition.getParentNode()).setColor(inner);
        CloudModel.createModel(defaults).setColor(inheritedCloud);
        CloudModel.getModel(defaults).setShape(CloudShape.RECT);
        format(defaults).setBackgroundColor(inheritedBackground);

        final Color ancestors = blend(inner, blend(outer, Color.WHITE));
        final StyleLook inherited = reader.readPreview(definition);
        assertThat(inherited.cloudShape).isEqualTo(CloudShape.RECT);
        assertThat(inherited.cloudColor).isEqualTo(blend(inheritedCloud, ancestors));
        assertThat(inherited.background).isEqualTo(blend(inheritedBackground, inherited.cloudColor));

        CloudModel.createModel(definition).setColor(directCloud);
        format(definition).setBackgroundColor(directBackground);
        final StyleLook direct = reader.readPreview(definition);
        assertThat(direct.cloudColor).isEqualTo(blend(directCloud, ancestors));
        assertThat(direct.background).isEqualTo(blend(directBackground, direct.cloudColor));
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
            final int borderY = rowMetrics.rowVerticalPadding / 2 + rowMetrics.scaler.scale(2);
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
        final StyleLook matchingColor = preview(style);

        assertThat(matchingColor.border).isEqualTo(Color.YELLOW);
        assertThat(matchingColor.borderDash).isEqualTo(Dash.DASHES);

        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
        NodeBorderModel.setBorderDashMatchesEdgeDash(definition, true);
        final StyleLook matchingDash = preview(style);

        assertThat(matchingDash.border).isEqualTo(Color.BLUE);
        assertThat(matchingDash.borderDash).isEqualTo(Dash.CLOSE_DOTS);
    }

    @Test
    public void resolvesEachDrawnShapeBorderAndEdgeProperty() {
        final IStyle style = fixture.addStyle("Shape and Edge line type");
        NodeStyleModel.setShape(fixture.definition(style), NodeStyleShape.rectangle);
        EdgeModel.createEdgeModel(fixture.definition(style)).setDash(Dash.DASHES);
        NodeStyleModel.setShape(fixture.selected, NodeStyleShape.oval);
        NodeBorderModel.setBorderColor(fixture.selected, Color.RED);
        NodeBorderModel.setBorderColorMatchesEdgeColor(fixture.selected, false);
        EdgeModel.createEdgeModel(fixture.selected).setWidth(9);
        final NodeModel defaults = fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
        NodeBorderModel.setBorderColor(defaults, Color.MAGENTA);
        NodeBorderModel.setBorderColorMatchesEdgeColor(defaults, false);
        NodeBorderModel.setBorderWidthMatchesEdgeWidth(defaults, true);
        EdgeModel.createEdgeModel(defaults).setWidth(4);
        EdgeModel.getModel(defaults).setStyle(EdgeStyle.EDGESTYLE_LINEAR);

        final StyleLook look = preview(style);
        assertThat(look.shape).isEqualTo(NodeStyleShape.rectangle);
        assertThat(look.border).isEqualTo(Color.MAGENTA);
        assertThat(look.borderWidth).isEqualTo(4 * UITools.FONT_SCALE_FACTOR);
        assertThat(look.edge.width).isEqualTo(4);
        assertThat(look.edge.style).isEqualTo(EdgeStyle.EDGESTYLE_LINEAR);
        assertThat(look.edge.dash).isEqualTo(Dash.DASHES);
    }

    @Test
    public void paintsCombinedAndInheritedStyleNodeShapes() throws Exception {
        final IStyle style = fixture.addStyle("Shape");
        final NodeModel definition = fixture.definition(style);
        final NodeModel parent = new NodeModel(fixture.map);
        definition.setParent(parent);
        NodeStyleModel.setShape(parent, NodeStyleShape.rectangle);
        NodeStyleModel.setShape(definition, NodeStyleShape.combined);
        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
        NodeBorderModel.setBorderColor(definition, Color.MAGENTA);
        NodeBorderModel.setBorderWidth(definition, new Quantity<>(3, LengthUnit.px));

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            final BufferedImage fork = rowImage(list, style);
            final Rectangle box = previewBox(list, fork.getHeight());
            final Rectangle underline = colorBounds(fork, Color.MAGENTA, box);
            assertThat(underline.width).isGreaterThan(box.width / 2);
            assertThat(underline.y).isGreaterThan((int) box.getCenterY());

            NodeStyleModel.setShape(definition, NodeStyleShape.as_parent);
            panel.nodeChanged(null);
            final Rectangle border = colorBounds(rowImage(list, style), Color.MAGENTA, box);
            assertThat(border.y).isLessThan((int) box.getCenterY());
            assertThat(border.height).isGreaterThan(box.height / 2);
            assertThat(preview(style).shape).isEqualTo(NodeStyleShape.rectangle);
        });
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
    public void inheritsEdgeColorFromTheStyleMapDespiteAutomaticColumnColors() throws Exception {
        final IStyle style = fixture.addStyle("Inherited edge");
        final NodeModel definition = styleMapNode(style);
        when(fixture.mapStyles.getStyleNodeSafe(style)).thenReturn(definition);
        final EdgeModel parentEdge = EdgeModel.createEdgeModel(definition.getParentNode());
        parentEdge.setColor(Color.GREEN);
        parentEdge.setWidth(3);
        parentEdge.setStyle(EdgeStyle.EDGESTYLE_LINEAR);
        NodeStyleModel.setShape(definition, NodeStyleShape.rectangle);
        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, true);
        NodeBorderModel.setBorderWidthMatchesEdgeWidth(definition, true);
        fixture.root.addExtension(new AutomaticEdgeColor(AutomaticEdgeColor.Rule.FOR_COLUMNS, 0));

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final BufferedImage row = rowImage(list, style);
            final StyleRowLayout layout = new StyleRowLayout(row.getWidth(), row.getHeight(), 0, rowMetrics);
            assertThat(pixels(row, layout.edge)).contains(Color.GREEN.getRGB());
            assertThat(pixels(row, layout.style)).contains(Color.GREEN.getRGB());
        });
    }

    @Test
    public void ignoresConditionsMatchingOnlyTheSelectedNode() {
        final IStyle oldStyle = fixture.addStyle("Old style");
        format(fixture.definition(oldStyle)).setBackgroundColor(Color.YELLOW);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(oldStyle);
        final IStyle matched = fixture.addStyle("Conditional match");
        format(fixture.definition(matched)).setBackgroundColor(Color.CYAN);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true,
            new StyleCondition(oldStyle), matched, false);
        final NodeModel definition = styleMapNode(fixture.addStyle("Previewed style"));
        final IStyle inherited = fixture.addStyle("Style node condition");
        format(fixture.definition(inherited)).setColor(Color.BLUE);
        fixture.logicalStyles.addConditionalStyle(ConditionalStyleModel.createConditionalStyleModel(definition),
            true, null, inherited, false);

        assertThat(NodeStyleController.getController(fixture.mode)
            .getBackgroundColor(fixture.selected, StyleOption.FOR_UNSELECTED_NODE)).isEqualTo(Color.YELLOW);
        final StyleLook look = reader.readPreview(definition);
        assertThat(look.foreground).isEqualTo(Color.BLUE);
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

        when(fixture.selection.getSelected()).thenReturn(null);
        final StyleLook look = preview(style);
        assertThat(look.background).isEqualTo(blend(background, blend(cloud, Color.WHITE)));
    }

    @Test
    public void showsEachCloudOutlineWithoutHidingTheEdge() throws Exception {
        final IStyle style = inspectionStyle("Cloud", "Details");
        final NodeModel definition = fixture.definition(style);
        format(definition).setBackgroundColor(Color.WHITE);
        final CloudModel cloud = CloudModel.createModel(definition);
        cloud.setColor(CLOUD);
        final EdgeModel edge = EdgeModel.createEdgeModel(definition);
        edge.setColor(Color.GREEN);
        edge.setStyle(EdgeStyle.EDGESTYLE_LINEAR);
        edge.setWidth(3);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            list.setSize(171, 400);
            final int height = cell(list, style).height;
            for (NodeModel selected : Arrays.asList(fixture.selected, null)) {
                when(fixture.selection.getSelected()).thenReturn(selected);
                final Set<List<Integer>> rightOutlines = new HashSet<>();
                for (CloudShape shape : CloudShape.values()) {
                    cloud.setShape(shape);
                    panel.nodeChanged(null);
                    final BufferedImage minimized = rowImage(list, style);
                    assertThat(minimized.getHeight()).isEqualTo(height);
                    final Rectangle border = previewBox(list, height);
                    border.x += rowMetrics.scaler.scale(16);
                    border.width -= rowMetrics.scaler.scale(16);
                    assertThat(colorBounds(minimized, CLOUD, new Rectangle(border.x - 2, 0, border.width + 2, border.y)).isEmpty())
                        .as("cloud above %s", shape).isFalse();
                    assertThat(colorBounds(minimized, CLOUD, new Rectangle(border.x - 2, border.y, 2, border.height)).isEmpty())
                        .as("cloud left of %s", shape).isFalse();
                    assertThat(colorBounds(minimized, CLOUD, new Rectangle(border.x, border.y + border.height,
                        border.width, height - border.y - border.height)).isEmpty()).as("cloud below %s", shape).isFalse();
                    final Rectangle right = new Rectangle(border.x + border.width - 20, 0, 20, height);
                    final List<Integer> outline = Arrays.stream(pixels(minimized, right)).boxed().collect(Collectors.toList());
                    assertThat(rightOutlines.add(outline)).as("distinct right outline for %s", shape).isTrue();
                    clickMark(list, style, minimized);
                    final BufferedImage expanded = rowImage(list, style);
                    assertThat(pixels(expanded, right)).containsExactly(pixels(minimized, right));
                    final Rectangle edgeArea = new Rectangle(rowMetrics.rowInset, 0, rowMetrics.edgeWidth, height);
                    assertThat(colorBounds(expanded, Color.GREEN, edgeArea).isEmpty()).isFalse();
                    assertThat(pixels(expanded, edgeArea)).containsExactly(pixels(minimized, edgeArea));
                    clickMark(list, style, expanded, height);
                }
            }

            CloudModel.setModel(definition, null);
            panel.nodeChanged(null);
            final BufferedImage minimized = rowImage(list, style);
            assertThat(minimized.getHeight()).isEqualTo(height);
            assertThat(colorBounds(minimized, CLOUD).isEmpty()).isTrue();
            clickMark(list, style, minimized);
            assertThat(colorBounds(rowImage(list, style), CLOUD).isEmpty()).isTrue();
        });
    }

    @Test
    public void sharesPreviewWidthBetweenStyleIconsAndName() throws Exception {
        final IStyle style = inspectionStyle("WWWWWWWW", null);
        final NodeModel definition = fixture.definition(style);
        format(definition).setBackgroundColor(Color.WHITE);
        NodeBorderModel.setBorderColor(definition, Color.WHITE);
        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
        final int[] widths = {12, 19, 13};
        for (int i = 0; i < widths.length; i++)
            addIcon(definition, ICON_COLORS[i], widths[i]);
        addIcon(fixture.selected, Color.YELLOW, 14);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            final BufferedImage wide = rowImage(list, style);
            assertThat(visibleColors(wide, ICON_COLORS)).containsExactly(Color.RED, Color.BLUE, Color.ORANGE);
            assertThat(colorBounds(wide, Color.YELLOW).isEmpty()).isTrue();
            final int height = wide.getHeight();
            final FontMetrics metrics = list.getFontMetrics(UITools.scale(preview(style).font));
            final Rectangle preview = previewBox(list, height);
            final int insets = list.getWidth() - preview.width + rowMetrics.scaler.scale(8 + 12) + rowMetrics.padding;
            final int firstIconSpace = widths[0] + rowMetrics.padding;
            final String shortened = "WWWW…";
            final int nameSpace = metrics.stringWidth(shortened);
            list.setSize(insets + firstIconSpace + nameSpace, 400);
            final BufferedImage narrow = rowImage(list, style);
            assertThat(narrow.getHeight()).isEqualTo(height);
            // The second icon physically fits, but not in the icons' proportional share.
            assertThat(nameSpace).isGreaterThan(widths[1] + rowMetrics.padding + metrics.charWidth('W'));
            assertThat(visibleColors(narrow, ICON_COLORS)).containsExactly(Color.RED);
            final Rectangle icon = colorBounds(narrow, Color.RED);
            assertThat(icon.width).isEqualTo(widths[0]);
            assertPaintedName(narrow, preview, metrics, icon.x + firstIconSpace, nameSpace, shortened);

            final int firstLetter = metrics.charWidth('W');
            list.setSize(insets + firstIconSpace + firstLetter, 400);
            final BufferedImage tight = rowImage(list, style);
            assertThat(visibleColors(tight, ICON_COLORS)).containsExactly(Color.RED);
            assertPaintedName(tight, preview, metrics, icon.x + firstIconSpace, firstLetter, "W");

            LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
            panel.nodeChanged(null);
            list.setSize(300, 400);
            final BufferedImage assigned = rowImage(list, style);
            assertThat(visibleColors(assigned, ICON_COLORS)).containsExactly(Color.RED, Color.BLUE, Color.ORANGE);
            assertThat(colorBounds(assigned, Color.YELLOW).isEmpty()).isTrue();
            final int size = rowMetrics.scaler.scale(14);
            final int sourceX = preview.x + preview.width - 2 - size;
            final Rectangle star = new Rectangle(sourceX, (height - size) / 2, size, size);
            assertThat(pixels(assigned, star)).containsExactly(pixels(
                StylesPanelTestSupport.assignmentIconOnWhite("styleAssignmentExplicit", size), new Rectangle(size, size)));
        });
    }

    @Test
    public void showsTheExpansionMarkOnlyWhenExpansionRevealsContent() throws Exception {
        final IStyle style = inspectionStyle("M", null);
        addIcon(fixture.definition(style), Color.RED, 14);
        addIcon(fixture.definition(style), Color.BLUE, 14);
        addIcon(fixture.definition(style), Color.ORANGE, 14);
        when(fixture.selection.getSelected()).thenReturn(null);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final int height = cell(list, style).height;
            final FontMetrics metrics = list.getFontMetrics(UITools.scale(preview(style).font));
            final int justFits = list.getWidth() - previewBox(list, height).width + rowMetrics.scaler.scale(8)
                + 3 * (14 + rowMetrics.padding) + metrics.stringWidth("M");
            list.setSize(justFits, 400);
            final BufferedImage fits = rowImage(list, style);
            assertThat(visibleColors(fits, ICON_COLORS)).containsExactly(Color.RED, Color.BLUE, Color.ORANGE);
            final int nameX = colorBounds(fits, Color.ORANGE).x + 14 + rowMetrics.padding;
            assertThat(colorBounds(fits, PREVIEW_TEXT).x).isGreaterThanOrEqualTo(nameX);
            assertThat(colorBounds(fits, Color.RED).x).isEqualTo(previewBox(list, height).x + rowMetrics.scaler.scale(8));
            assertThat(markBounds(fits, height, list.getForeground()).isEmpty()).isTrue();
            click(list, previewBox(list, height).x + 6, cell(list, style).y + height / 2);
            assertThat(cell(list, style).height).isEqualTo(height);

            list.setSize(justFits - 12, 400);
            final BufferedImage narrow = rowImage(list, style);
            assertThat(visibleColors(narrow, ICON_COLORS)).doesNotContain(Color.ORANGE);
            final Color markColor = list.getForeground();
            final Rectangle down = markBounds(narrow, height, markColor);
            assertThat(down.isEmpty()).isFalse();
            assertThat(colorCount(narrow, markColor, down.x, down.x + down.width, down.y))
                .isGreaterThan(colorCount(narrow, markColor, down.x, down.x + down.width, down.y + down.height - 1));
            list.setSize(justFits, 400);
            assertThat(pixels(rowImage(list, style), new Rectangle(0, 0, justFits, height)))
                .containsExactly(pixels(fits, new Rectangle(0, 0, justFits, height)));
        });
    }

    @Test
    public void wrapsOnlyTheRemainingStyleIconsBelowTheBorder() throws Exception {
        final IStyle style = inspectionStyle("M", formatted(DETAILS_TEXT, "DETAILS"));
        for (Color color : ICON_COLORS)
            addIcon(fixture.definition(style), color, 14);
        final IStyle many = inspectionStyle("Many", formatted(DETAILS_TEXT, "DETAILS"));
        for (int i = 0; i < 15; i++)
            addIcon(fixture.definition(many), new Color(30, 40 + i * 10, 70), 14);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            list.setSize(149, 400);
            final BufferedImage minimized = rowImage(list, style);
            final int height = minimized.getHeight();
            assertThat(visibleColors(minimized, ICON_COLORS)).containsExactly(Color.RED, Color.BLUE);
            clickMark(list, style, minimized);
            final BufferedImage expanded = rowImage(list, style);
            final Rectangle border = previewBox(list, height);
            final int borderX = border.x + rowMetrics.scaler.scale(16);
            final Rectangle preview = new Rectangle(borderX, 0, border.width - rowMetrics.scaler.scale(16), height);
            assertThat(pixels(expanded, preview)).containsExactly(pixels(minimized, preview));
            int x = -1;
            for (Color color : Arrays.asList(Color.ORANGE, Color.MAGENTA, Color.CYAN)) {
                final Rectangle icon = colorBounds(expanded, color);
                assertThat(icon.y).isEqualTo(height);
                assertThat(icon.x).isGreaterThan(x);
                assertThat(icon.width).isEqualTo(14);
                assertThat(icon.height).isEqualTo(12);
                x = icon.x;
            }
            assertThat(colorBounds(expanded, DETAILS_TEXT).y).isGreaterThan(height + 12);

            final BufferedImage manyMinimized = rowImage(list, many);
            clickMark(list, many, manyMinimized);
            final BufferedImage manyExpanded = rowImage(list, many);
            assertThat(colorBounds(manyExpanded, new Color(30, 180, 70)).y)
                .isGreaterThan(manyMinimized.getHeight());
            assertThat(colorBounds(manyExpanded, DETAILS_TEXT).y)
                .isGreaterThan(colorBounds(manyExpanded, new Color(30, 180, 70)).y + 12);
        });
    }

    @Test
    public void wrapsTheSelectedStylesIconsWithTheLocalModificationMarker() throws Exception {
        final IStyle style = inspectionStyle("I", formatted(DETAILS_TEXT, "DETAILS"));
        LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
        for (int i = 0; i < 8; i++)
            addIcon(fixture.definition(style), new Color(30, 40 + i * 10, 70), 14);
        SwingUtilities.invokeAndWait(() -> {
            LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                new LocalModificationTracker.Item("Font size", () -> {})));
            try {
                final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
                list.setSize(149, 400);
                final BufferedImage minimized = rowImage(list, style);
                clickMark(list, style, minimized);

                final BufferedImage expanded = rowImage(list, style);
                final Rectangle lastIcon = colorBounds(expanded, new Color(30, 110, 70));
                assertThat(lastIcon.y).isGreaterThan(minimized.getHeight());
                assertThat(lastIcon.height).isEqualTo(12);
                final Rectangle details = colorBounds(expanded, DETAILS_TEXT);
                assertThat(details.y).isGreaterThanOrEqualTo(lastIcon.y + lastIcon.height);
                assertThat(expanded.getHeight() - details.y - details.height).isGreaterThan(rowMetrics.padding);
            }
            finally {
                LocalModificationTracker.publish(null, 0, Collections.emptyList());
            }
        });
    }

    @Test
    public void remembersExpansionWhenAllStyleIconsTemporarilyFit() throws Exception {
        final IStyle style = inspectionStyle("M", null);
        for (Color color : ICON_COLORS)
            addIcon(fixture.definition(style), color, 14);
        final IStyle other = inspectionStyle("Other", "Content");
        when(ResourceController.getResourceController().getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(false);
        when(fixture.selection.getSelected()).thenReturn(null);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            list.setSize(149, 400);
            final BufferedImage minimized = rowImage(list, style);
            final BufferedImage otherMinimized = rowImage(list, other);
            clickMark(list, style, minimized);
            clickMark(list, other, otherMinimized);
            final BufferedImage narrow = rowImage(list, style);
            final Color markColor = list.getForeground();
            final Rectangle up = markBounds(narrow, minimized.getHeight(), markColor);
            assertThat(colorCount(narrow, markColor, up.x, up.x + up.width, up.y))
                .isLessThan(colorCount(narrow, markColor, up.x, up.x + up.width, up.y + up.height - 1));
            assertThat(visibleColors(narrow, ICON_COLORS)).containsExactlyElementsOf(Arrays.asList(ICON_COLORS));

            list.setSize(300, 400);
            final BufferedImage wide = rowImage(list, style);
            assertThat(wide.getHeight()).isEqualTo(minimized.getHeight());
            assertThat(markBounds(wide, wide.getHeight(), markColor).isEmpty()).isTrue();
            click(list, (int) up.getCenterX(), cell(list, style).y + (int) up.getCenterY());
            assertThat(cell(list, style).height).isEqualTo(minimized.getHeight());
            assertThat(cell(list, other).height).isGreaterThan(otherMinimized.getHeight());

            list.setSize(149, 400);
            final BufferedImage restored = rowImage(list, style);
            assertThat(restored.getHeight()).isEqualTo(narrow.getHeight());
            assertThat(pixels(restored, new Rectangle(0, 0, restored.getWidth(), restored.getHeight())))
                .containsExactly(pixels(narrow, new Rectangle(0, 0, narrow.getWidth(), narrow.getHeight())));
            assertThat(cell(list, other).height).isGreaterThan(otherMinimized.getHeight());
        });
    }

    @Test
    public void togglesThePreviewWithoutAssigningTheStyle() throws Exception {
        final IStyle assigned = fixture.addStyle("Assigned");
        final IStyle inspected = inspectionStyle("Inspect", formatted(DETAILS_TEXT, "Details"));
        final NodeModel definition = fixture.definition(inspected);
        EdgeModel.createEdgeModel(definition).setColor(Color.GREEN);
        NodeBorderModel.setBorderColor(definition, Color.BLUE);
        NodeBorderModel.setBorderColorMatchesEdgeColor(definition, false);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final BufferedImage minimized = rowImage(list, inspected);
            final int height = minimized.getHeight();
            final Rectangle down = markBounds(minimized, height, list.getForeground());
            final Rectangle edge = colorBounds(minimized, Color.GREEN);
            final Rectangle border = colorBounds(minimized, Color.BLUE);
            assertThat(edge.width).isPositive();
            assertThat(border.width).isPositive();
            assertThat(down.x).isGreaterThanOrEqualTo(edge.x + edge.width);
            assertThat(down.x + down.width).isLessThanOrEqualTo(border.x);
            clickMark(list, inspected, minimized);

            final BufferedImage expanded = rowImage(list, inspected);
            assertThat(colorBounds(expanded, DETAILS_TEXT).y).isGreaterThanOrEqualTo(minimized.getHeight());
            final Rectangle up = markBounds(expanded, height, list.getForeground());
            assertThat(up.getCenterX()).isEqualTo(down.getCenterX());
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
            assertThat(fixture.selection.getSelected()).isSameAs(fixture.selected);
            assertThat(list.getSelectedIndex()).isEqualTo(rowFor(list, assigned));

            clickMark(list, inspected, expanded, height);
            assertThat(cell(list, inspected).height).isEqualTo(minimized.getHeight());
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
            assertThat(fixture.selection.getSelected()).isSameAs(fixture.selected);
        });
    }

    @Test
    public void scrollsTheExpandedRowFullyIntoView() throws Exception {
        final IStyle assigned = fixture.addStyle("Assigned");
        final IStyle inspected = inspectionStyle("Inspect", "Details that wrap as the viewport gets narrower");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);

        withStylesViewport(180, (list, viewport) -> {
            final Window window = SwingUtilities.getWindowAncestor(list);
            window.setSize(window.getWidth(), window.getHeight() + list.getPreferredSize().height - viewport.getHeight());
            window.validate();
            final Rectangle before = viewport.getViewRect();
            final Rectangle minimized = cell(list, inspected);
            assertThat(before.contains(minimized)).isTrue();
            assertThat(before.getMaxY()).isEqualTo(minimized.getMaxY());

            clickMark(list, inspected, rowImage(list, inspected));
            window.validate();

            final Rectangle expanded = cell(list, inspected);
            final Rectangle after = viewport.getViewRect();
            assertThat(expanded.getMaxY()).isGreaterThan(before.getMaxY());
            assertThat(after.width).isLessThan(before.width);
            assertThat(after.contains(expanded)).as("the whole expanded row fits in the viewport").isTrue();
            assertThat(after.getMaxY()).isEqualTo(expanded.getMaxY());
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
        });
    }

    @Test
    public void alignsATallExpandedRowWithTheTopOfTheViewport() throws Exception {
        final IStyle first = inspectionStyle("First", longFormatted(DETAILS_TEXT, Color.MAGENTA, "First end"));
        final IStyle second = inspectionStyle("Second", longFormatted(DETAILS_TEXT, Color.MAGENTA, "Second end"));
        when(ResourceController.getResourceController().getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(true);

        withStylesViewport(135, (list, viewport) -> {
            final Window window = SwingUtilities.getWindowAncestor(list);
            final int firstMinimizedHeight = cell(list, first).height;
            list.ensureIndexIsVisible(rowFor(list, first));
            clickMark(list, first, rowImage(list, first));
            window.validate();
            final int targetViewportHeight = 2 * cell(list, second).height;
            window.setSize(window.getWidth(), window.getHeight() + targetViewportHeight - viewport.getHeight());
            window.validate();
            assertThat(cell(list, first).height).isGreaterThan(viewport.getHeight());
            final Rectangle secondMinimized = cell(list, second);
            final int beforeY = secondMinimized.y + secondMinimized.height - viewport.getHeight();
            viewport.setViewPosition(new Point(0, beforeY));
            assertThat(viewport.getViewRect().contains(secondMinimized)).isTrue();

            clickMark(list, second, rowImage(list, second));
            window.validate();

            final Rectangle expanded = cell(list, second);
            assertThat(cell(list, first).height).isEqualTo(firstMinimizedHeight);
            assertThat(expanded.y).isLessThan(secondMinimized.y);
            assertThat(expanded.y).isNotEqualTo(beforeY);
            assertThat(expanded.height).isGreaterThan(viewport.getHeight());
            assertThat(viewport.getViewPosition().y).isEqualTo(expanded.y);
        });
    }

    @Test
    public void keepsTheViewportPositionWhenTheExpandedRowIsAlreadyVisible() throws Exception {
        for (int i = 0; i < 4; i++)
            fixture.addStyle("Before " + i);
        final IStyle inspected = inspectionStyle("Inspect", "Details");
        for (int i = 0; i < 4; i++)
            fixture.addStyle("After " + i);

        withStylesViewport(180, (list, viewport) -> {
            final int beforeY = cell(list, inspected).y - 12;
            assertThat(beforeY).isPositive();
            final Point before = new Point(0, beforeY);
            viewport.setViewPosition(before);
            final Rectangle minimized = cell(list, inspected);
            assertThat(viewport.getViewRect().contains(minimized)).isTrue();

            clickMark(list, inspected, rowImage(list, inspected));
            SwingUtilities.getWindowAncestor(list).validate();

            final Rectangle expanded = cell(list, inspected);
            assertThat(expanded.height).isGreaterThan(minimized.height);
            assertThat(viewport.getViewRect().contains(expanded)).isTrue();
            assertThat(viewport.getViewPosition()).isEqualTo(before);
        });
    }

    private void withStylesViewport(int windowHeight, BiConsumer<JList<StyleListItem>, JViewport> test) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final JFrame frame = new JFrame();
            try {
                final StylesPanel panel = new StylesPanel(fixture.mode);
                final JList<StyleListItem> list = styleList(panel);
                frame.setContentPane(panel);
                frame.setSize(300, windowHeight);
                frame.addNotify();
                frame.validate();
                test.accept(list, (JViewport) list.getParent());
            }
            finally {
                frame.dispose();
            }
        });
    }

    @Test
    public void reusesOneRowComponentBetweenPaints() throws Exception {
        final IStyle style = fixture.addStyle("Preview");

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel uut = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(uut);
            final int index = rowFor(list, style);
            assertThat(cell(list, style).height).isPositive();
            final Component styleRowComponent = renderer(list, index);
            for (int i = 0; i < 2; i++) {
                ListCellRenderer<? super StyleListItem> previous = list.getCellRenderer();
                uut.onSelect(fixture.selected);
                assertRemeasuredWithSameComponent(list, index, previous, styleRowComponent);

                previous = list.getCellRenderer();
                uut.nodeChanged(null);
                assertRemeasuredWithSameComponent(list, index, previous, styleRowComponent);

                previous = list.getCellRenderer();
                list.setSize(list.getWidth() - 10, list.getHeight());
                assertRemeasuredWithSameComponent(list, index, previous, styleRowComponent);
            }
        });
    }

    private static void assertRemeasuredWithSameComponent(JList<StyleListItem> list, int index,
            ListCellRenderer<? super StyleListItem> previous, Component styleRowComponent) {
        assertThat(list.getCellRenderer()).isNotSameAs(previous);
        assertThat(list.getCellBounds(index, index).height).isPositive();
        assertThat(renderer(list, index)).isSameAs(styleRowComponent);
    }

    @Test
    public void updatesExpandedDetailsAtTheSameWidth() throws Exception {
        final IStyle style = inspectionStyle("Preview", formatted(DETAILS_TEXT, "Short"));

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel uut = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(uut);
            clickMark(list, style, rowImage(list, style));
            final BufferedImage before = rowImage(list, style);
            assertThat(colorBounds(before, DETAILS_TEXT).isEmpty()).isFalse();

            DetailModel.getDetail(fixture.definition(style)).setText(longFormatted(Color.BLUE, Color.BLUE, "End"));
            uut.nodeChanged(null);

            final BufferedImage after = rowImage(list, style);
            assertThat(after.getWidth()).isEqualTo(before.getWidth());
            assertThat(after.getHeight()).isGreaterThan(before.getHeight());
            assertThat(colorBounds(after, Color.BLUE).isEmpty()).isFalse();
            assertThat(colorBounds(after, DETAILS_TEXT).isEmpty()).isTrue();
        });
    }

    @Test
    public void keepsExpandedDetailsSeparateAcrossRows() throws Exception {
        when(ResourceController.getResourceController().getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(false);
        final IStyle first = inspectionStyle("First", formatted(DETAILS_TEXT, "Short"));
        final IStyle second = inspectionStyle("Second", longFormatted(NOTE_TEXT, NOTE_TEXT, "End"));

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel uut = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(uut);
            clickMark(list, first, rowImage(list, first));
            clickMark(list, second, rowImage(list, second));
            final int firstHeight = cell(list, first).height;
            final int secondHeight = cell(list, second).height;
            assertThat(secondHeight).isGreaterThan(firstHeight);
            clearInvocations(textController);

            final BufferedImage secondImage = rowImage(list, second);
            final BufferedImage firstImage = rowImage(list, first);

            final Color[] detailColors = {DETAILS_TEXT, NOTE_TEXT};
            assertThat(secondImage.getHeight()).isEqualTo(secondHeight);
            assertThat(visibleColors(secondImage, detailColors)).containsExactly(NOTE_TEXT);
            assertThat(firstImage.getHeight()).isEqualTo(firstHeight);
            assertThat(visibleColors(firstImage, detailColors)).containsExactly(DETAILS_TEXT);
            verify(textController, never()).getTransformedObjectNoFormattingNoThrow(any(), any(), any());
        });
    }

    @Test
    public void clearsTheLastPreviewWhenTheMapCloses() throws Exception {
        final IStyle style = inspectionStyle("Preview", formatted(DETAILS_TEXT, "Details"));

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel uut = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(uut);
            clickMark(list, style, rowImage(list, style));
            final Rectangle bounds = cell(list, style);
            final Component styleRowComponent = renderer(list, rowFor(list, style));
            assertThat(styleRowComponent.getAccessibleContext().getAccessibleName()).isNotEmpty();
            assertThat(styleRowComponent.getPreferredSize().height).isPositive();

            when(Controller.getCurrentController().getMap()).thenReturn(null);
            when(fixture.selection.getSelected()).thenReturn(null);
            uut.afterMapChange(fixture.map, null);

            assertThat(list.getModel().getSize()).isZero();
            assertThat(styleRowComponent.getAccessibleContext().getAccessibleName()).isNull();
            assertThat(styleRowComponent.getPreferredSize()).isEqualTo(new Dimension());
            final BufferedImage cleared = StylesPanelTestSupport.paintRow(styleRowComponent, bounds);
            assertThat(pixels(cleared, new Rectangle(bounds.getSize()))).containsOnly(0);
        });
    }

    @Test
    public void doesNotCarryStyleDataIntoAHeading() throws Exception {
        final IStyle style = fixture.addStyle("Current");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(style);
        format(fixture.definition(style)).setFontSize(40);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel uut = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(uut);
            final Rectangle bounds = list.getCellBounds(0, 0);
            final Component heading = renderer(list, 0);
            final String name = heading.getAccessibleContext().getAccessibleName();
            final Dimension size = heading.getPreferredSize();
            final BufferedImage before = StylesPanelTestSupport.paintRow(heading, bounds);

            final Component current = renderer(list, rowFor(list, style));
            assertThat(current).isSameAs(heading);
            assertThat(current.getAccessibleContext().getAccessibleName()).isNotEqualTo(name);
            assertThat(current.getPreferredSize().height).isGreaterThan(size.height);

            assertThat(renderer(list, 0)).isSameAs(heading);
            assertThat(heading.getAccessibleContext().getAccessibleName()).isEqualTo(name);
            assertThat(heading.getPreferredSize()).isEqualTo(size);
            final BufferedImage after = StylesPanelTestSupport.paintRow(heading, bounds);
            assertThat(pixels(after, bounds)).containsExactly(pixels(before, bounds));
        });
    }

    @Test
    public void minimizesOtherStylesWhenExpandingUnlessDisabled() throws Exception {
        final Properties defaults = new Properties();
        try (InputStream properties = getClass().getResourceAsStream("/freeplane.properties")) {
            defaults.load(properties);
        }
        assertThat(defaults.getProperty("minimizeOtherStylesWhenExpanding")).isEqualTo("true");
        final IStyle first = inspectionStyle("First", "Details of the first style");
        final IStyle second = inspectionStyle("Second", "Details of the second style");
        final IStyle assigned = fixture.addStyle("Assigned");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final BufferedImage firstMinimized = rowImage(list, first);
            final BufferedImage secondMinimized = rowImage(list, second);
            clickMark(list, first, firstMinimized);
            assertThat(cell(list, first).height).isGreaterThan(firstMinimized.getHeight());

            clickMark(list, second, secondMinimized);
            assertThat(cell(list, first).height).isEqualTo(firstMinimized.getHeight());
            assertThat(cell(list, second).height).isGreaterThan(secondMinimized.getHeight());

            when(ResourceController.getResourceController().getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(false);
            clickMark(list, first, firstMinimized);
            assertThat(cell(list, first).height).isGreaterThan(firstMinimized.getHeight());
            assertThat(cell(list, second).height).isGreaterThan(secondMinimized.getHeight());
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
        });
    }

    @Test
    public void keepsTheExpandedStyleWhenSelectingAnotherNode() throws Exception {
        final IStyle first = fixture.addStyle("First assigned style");
        final IStyle second = fixture.addStyle("Second assigned style");
        final IStyle inspected = inspectionStyle("Inspect", formatted(DETAILS_TEXT, "Style node content"));
        LogicalStyleModel.createExtension(fixture.selected).setStyle(first);
        final NodeModel newSelection = new NodeModel(fixture.map);
        newSelection.setParent(fixture.root);
        LogicalStyleModel.createExtension(newSelection).setStyle(second);
        DetailModel.createDetailText(newSelection).setText(formatted(Color.BLUE, "Map node content"));

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            final JList<StyleListItem> list = styleList(panel);
            final BufferedImage minimized = rowImage(list, inspected);
            clickMark(list, inspected, minimized);
            assertThat(list.getSelectedIndex()).isEqualTo(rowFor(list, first));

            when(fixture.selection.getSelected()).thenReturn(newSelection);
            panel.onSelect(newSelection);

            final BufferedImage expanded = rowImage(list, inspected);
            assertThat(list.getSelectedIndex()).isEqualTo(rowFor(list, second));
            assertThat(colorBounds(expanded, DETAILS_TEXT).y).isGreaterThanOrEqualTo(minimized.getHeight());
            assertThat(colorBounds(expanded, Color.BLUE).isEmpty()).isTrue();
            assertThat(LogicalStyleModel.getStyle(newSelection)).isEqualTo(second);
        });
    }

    @Test
    public void limitsEachSectionUsingTheStylesMinimizedHeight() throws Exception {
        final IStyle shortStyle = inspectionStyle("Short", formatted(DETAILS_TEXT, "Short details"));
        final IStyle small = longSections("Small", 12);
        final IStyle tall = longSections("Tall", 25);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final BufferedImage smallMinimized = rowImage(list, small);
            final BufferedImage tallMinimized = rowImage(list, tall);
            assertThat(smallMinimized.getHeight()).isLessThan(tallMinimized.getHeight());
            for (IStyle style : Arrays.asList(small, tall)) {
                final BufferedImage minimized = rowImage(list, style);
                final int height = minimized.getHeight();
                clickMark(list, style, minimized);
                final BufferedImage expanded = rowImage(list, style);
                final List<Rectangle> sections = clippedSectionBounds(list, style, expanded);
                assertThat(sections).hasSize(3);
                assertThat(sections.get(0).height).isEqualTo(6 * height);
                assertThat(sections.get(1).height).isBetween(6 * height - 23, 6 * height);
                assertThat(sections.get(2).height).isEqualTo(6 * height);
                final String attributes = tooltipAt(list, style, sections.get(1).x, sections.get(1).y);
                assertThat(attributes).containsSubsequence("key00", "value00", "key01", "value01", "key39", "value39");
                final int attributeBottom = sections.get(1).y + sections.get(1).height - 1;
                // The last visible row ends at its painted bottom rule, not within the cell text.
                final Rectangle lastAttributeLine = new Rectangle(25, attributeBottom - 2, 100, 3);
                final long longestRule = IntStream.range(lastAttributeLine.y, lastAttributeLine.y + lastAttributeLine.height)
                    .mapToLong(y -> IntStream.range(lastAttributeLine.x, lastAttributeLine.x + lastAttributeLine.width)
                        .filter(x -> expanded.getRGB(x, y) != list.getBackground().getRGB()).count()).max().getAsLong();
                assertThat(longestRule).as("last complete attribute row").isGreaterThan(50);
                for (Rectangle section : sections) {
                    final Rectangle presenceIcon = new Rectangle(rowMetrics.rowInset, section.y, CONTENT_TEST_WIDTH, 14);
                    assertThat(Arrays.stream(pixels(expanded, presenceIcon))
                        .anyMatch(pixel -> pixel != list.getBackground().getRGB())).isTrue();
                }
            }

            final BufferedImage shortMinimized = rowImage(list, shortStyle);
            clickMark(list, shortStyle, shortMinimized);
            final BufferedImage shortExpanded = rowImage(list, shortStyle);
            assertThat(shortExpanded.getHeight() - shortMinimized.getHeight()).isBetween(14, 30);
            assertThat(clippedSectionBounds(list, shortStyle, shortExpanded)).isEmpty();
        });
    }

    @Test
    public void expandsBelowTheBorderWithoutMovingTheRowControls() throws Exception {
        final IStyle style = inspectionStyle("Inspect", formatted(DETAILS_TEXT, "Details"));
        final NodeModel definition = fixture.definition(style);
        attributes(definition, 1);
        NoteModel.createNote(definition).setText(formatted(NOTE_TEXT, "Note"));
        EdgeModel.createEdgeModel(definition).setColor(Color.GREEN);
        final IStyle assigned = fixture.addStyle("Assigned");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);

        SwingUtilities.invokeAndWait(() -> {
            final RecordingStylesPanel uut = new RecordingStylesPanel(fixture.mode);
            final JList<StyleListItem> list = uut.styles;
            final BufferedImage minimized = rowImage(list, style);
            final int height = minimized.getHeight();
            clickMark(list, style, minimized);
            final BufferedImage expanded = rowImage(list, style);
            assertThat(expanded.getHeight()).isGreaterThan(height);
            final int markX = rowMetrics.rowInset + rowMetrics.edgeWidth;
            final Rectangle left = new Rectangle(0, 0, markX, height);
            final int borderX = markX + rowMetrics.scaler.scale(16);
            final Rectangle right = new Rectangle(borderX, 0, minimized.getWidth() - borderX, height);
            assertThat(pixels(expanded, left)).containsExactly(pixels(minimized, left));
            assertThat(pixels(expanded, right)).containsExactly(pixels(minimized, right));

            final int rowY = cell(list, style).y;
            click(list, 55, rowY + colorBounds(expanded, DETAILS_TEXT).y);
            click(list, 55, rowY + colorBounds(expanded, NOTE_TEXT).y);
            assertThat(uut.focusRequests).isZero();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
            assertThat(list.getSelectedIndex()).isEqualTo(rowFor(list, assigned));
        });
    }

    @Test
    public void showsFormattedDetailsAndNoteInTheExpandedRow() throws Exception {
        final IStyle style = inspectionStyle("Inspect", "Stored details");
        final NodeModel definition = fixture.definition(style);
        final DetailModel details = DetailModel.getDetail(definition);
        details.setHidden(true);
        final NoteModel note = NoteModel.createNote(definition);
        note.setText("Stored note");
        when(textController.getTransformedObjectNoFormattingNoThrow(definition, details, "Stored details"))
            .thenReturn(formatted(DETAILS_TEXT, "FORMATTED DETAILS"));
        when(textController.getTransformedObjectNoFormattingNoThrow(definition, note, "Stored note"))
            .thenReturn(formatted(NOTE_TEXT, "FORMATTED NOTE"));

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            final BufferedImage minimized = rowImage(list, style);
            clickMark(list, style, minimized);
            final BufferedImage expanded = rowImage(list, style);
            final Rectangle paintedDetails = colorBounds(expanded, DETAILS_TEXT);
            final Rectangle paintedNote = colorBounds(expanded, NOTE_TEXT);
            assertThat(paintedDetails.width).isPositive();
            assertThat(paintedNote.width).isPositive();
            assertThat(paintedNote.y).isGreaterThan(paintedDetails.y);
            assertThat(tooltipAt(list, style, paintedDetails.x, paintedDetails.y)).isNull();
            assertThat(tooltipAt(list, style, paintedNote.x, paintedNote.y)).isNull();
            verify(textController, atLeastOnce())
                .getTransformedObjectNoFormattingNoThrow(definition, details, "Stored details");
            verify(textController, atLeastOnce())
                .getTransformedObjectNoFormattingNoThrow(definition, note, "Stored note");
        });
    }

    @Test
    public void showsTheFullFormattedSectionWhenTheRowClipsIt() throws Exception {
        final IStyle style = longSections("Inspect", 12);
        final ResourceController resources = ResourceController.getResourceController();
        when(resources.getBooleanProperty("show_node_tooltips")).thenReturn(false);
        TooltipTestSupport.limits(600, 300);

        SwingUtilities.invokeAndWait(() -> {
            final JFrame frame = new JFrame();
            try {
                final StylesPanel panel = new StylesPanel(fixture.mode);
                frame.setContentPane(panel);
                final JList<StyleListItem> list = styleList(panel);
                final BufferedImage minimized = rowImage(list, style);
                clickMark(list, style, minimized);
                final BufferedImage expanded = rowImage(list, style);
                assertThat(colorBounds(expanded, Color.MAGENTA).isEmpty()).isTrue();
                assertThat(colorBounds(expanded, Color.ORANGE).isEmpty()).isTrue();
                final Rectangle details = colorBounds(expanded, DETAILS_TEXT);
                final String detailsHtml = tooltipAt(list, style, details.x, details.y);
                assertThat(detailsHtml.replaceAll("\\s+", " "))
                    .contains("color: #ff00ff; font-weight: bold;", "END OF DETAILS");
                assertPaintedTooltipEnding(list, detailsHtml, Color.MAGENTA);
                final Rectangle note = colorBounds(expanded, NOTE_TEXT);
                final String noteHtml = tooltipAt(list, style, note.x, note.y);
                assertThat(noteHtml.replaceAll("\\s+", " "))
                    .contains("color: #ffc800; font-weight: bold;", "END OF NOTE");
                assertPaintedTooltipEnding(list, noteHtml, Color.ORANGE);
            }
            finally {
                frame.dispose();
            }
        });
    }

    @Test
    public void scrollsWideContentInAClippedPreviewSection() throws Exception {
        String words = HtmlLayoutTestSupport.TEXT;
        String html = "<html><body><p>" + span(DETAILS_TEXT, words) + "</p>"
                + "<table><tr><td>" + String.join("", Collections.nCopies(60, "W"))
                + "</td><td bgcolor='#00ff00'>End</td></tr></table>"
                + String.join("", Collections.nCopies(40, "<br>more")) + "</body></html>";
        IStyle style = inspectionStyle("Wide details", html);
        TooltipTestSupport.limits(260, 360);
        SwingUtilities.invokeAndWait(() -> {
            JList<StyleListItem> list = styleList(new StylesPanel(fixture.mode));
            clickMark(list, style, rowImage(list, style));
            Rectangle details = colorBounds(rowImage(list, style), DETAILS_TEXT);
            assertThat(details.isEmpty()).isFalse();
            int y = cell(list, style).y + details.y;
            MouseEvent hover = new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0, details.x, y, 0, false);
            String section = list.getToolTipText(hover);
            assertThat(list.getToolTipLocation(hover)).isEqualTo(new Point(details.x, y + 1));
            assertThat(list.createToolTip()).isInstanceOf(FreeplaneTooltip.class);
            TooltipTestSupport tip = TooltipTestSupport.render(list, section, true, fixture.map.getURL());
            assertThat(tip.lineStarts(words).size()).isGreaterThan(1);
            JViewport viewport = tip.scroll.getViewport();
            assertThat(colorBounds(HtmlLayoutTestSupport.paint(viewport), Color.GREEN).isEmpty()).isTrue();
            tip.scrollRight();
            assertThat(colorBounds(HtmlLayoutTestSupport.paint(viewport), Color.GREEN).width).isPositive();
        });
    }

    private static void assertPaintedTooltipEnding(JList<StyleListItem> list, String html, Color endColor) {
        final JToolTip tooltip = list.createToolTip();
        assertThat(tooltip).isInstanceOf(FreeplaneTooltip.class);
        tooltip.setTipText(html);
        final JScrollPane scroll = (JScrollPane) tooltip.getComponent(0);
        final JEditorPane contents = (JEditorPane) scroll.getViewport().getView();
        final Dimension size = contents.getPreferredSize();
        assertThat(size.height).isGreaterThan(scroll.getPreferredSize().height);
        final BufferedImage rendered = StylesPanelTestSupport.paint(contents, size.width, size.height);
        assertThat(colorBounds(rendered, endColor).width).isPositive();
    }

    private IStyle inspectionStyle(String name, String details) {
        final IStyle style = fixture.addStyle(name);
        final NodeModel node = fixture.definition(style);
        format(node).setColor(PREVIEW_TEXT);
        format(node).setShape(NodeStyleShape.rectangle);
        if (details != null)
            DetailModel.createDetailText(node).setText(details);
        return style;
    }

    private IStyle longSections(String name, int fontSize) {
        final IStyle style = inspectionStyle(name, longFormatted(DETAILS_TEXT, Color.MAGENTA, "END OF DETAILS"));
        final NodeModel node = fixture.definition(style);
        format(node).setFontSize(fontSize);
        attributes(node, 40);
        NoteModel.createNote(node).setText(longFormatted(NOTE_TEXT, Color.ORANGE, "END OF NOTE"));
        return style;
    }

    private static NodeAttributeTableModel attributes(NodeModel definition, int count) {
        final NodeAttributeTableModel attributes = new NodeAttributeTableModel();
        definition.addExtension(attributes);
        for (int i = 0; i < count; i++)
            attributes.silentlyAddRowNoUndo(definition, new Attribute(String.format("key%02d", i), String.format("value%02d", i)));
        return attributes;
    }

    private static String formatted(Color color, String text) {
        return "<html><body>" + span(color, text) + "</body></html>";
    }

    private static String longFormatted(Color color, Color endColor, String ending) {
        return "<html><body>" + IntStream.range(0, 55).mapToObj(i -> span(color, "Line " + i) + "<br>")
            .collect(Collectors.joining()) + span(endColor, ending) + "</body></html>";
    }

    private static String span(Color color, String text) {
        return String.format("<span style='color:#%06x;font-weight:bold'>%s</span>", color.getRGB() & 0xFFFFFF, text);
    }

    private static void addIcon(NodeModel node, Color color, int width) {
        final NamedIcon icon = mock(NamedIcon.class);
        final BufferedImage image = new BufferedImage(width, 12, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, image.getHeight());
        g.dispose();
        when(icon.getIcon()).thenReturn(new ImageIcon(image));
        node.addIcon(icon);
    }

    private static Rectangle cell(JList<StyleListItem> list, IStyle style) {
        final int row = rowFor(list, style);
        return list.getCellBounds(row, row);
    }

    private static Rectangle previewBox(JList<StyleListItem> list, int minimizedHeight) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        return new StyleRowLayout(list.getWidth(), minimizedHeight, 0, rowMetrics).style;
    }

    private static BufferedImage rowImage(JList<StyleListItem> list, IStyle style) {
        final Rectangle bounds = cell(list, style);
        return StylesPanelTestSupport.paintRow(renderer(list, rowFor(list, style)), bounds);
    }

    private static void clickMark(JList<StyleListItem> list, IStyle style, BufferedImage row) {
        clickMark(list, style, row, row.getHeight());
    }

    private static void clickMark(JList<StyleListItem> list, IStyle style, BufferedImage row, int minimizedHeight) {
        final Color color = list.isSelectedIndex(rowFor(list, style)) ? list.getSelectionForeground() : list.getForeground();
        final Rectangle mark = markBounds(row, minimizedHeight, color);
        assertThat(mark.isEmpty()).as("painted mark for %s in cell %s", style, cell(list, style)).isFalse();
        final int x = (int) mark.getCenterX();
        final int y = (int) mark.getCenterY();
        assertThat(row.getRGB(x, y)).isEqualTo(color.getRGB());
        click(list, x, cell(list, style).y + y);
    }

    private static Rectangle markBounds(BufferedImage image, int minimizedHeight, Color color) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final int x = rowMetrics.rowInset + rowMetrics.edgeWidth;
        final int size = rowMetrics.scaler.scale(12);
        return colorBounds(image, color, new Rectangle(x, (minimizedHeight - size) / 2, size, size));
    }

    private static List<Color> visibleColors(BufferedImage image, Color[] colors) {
        return Arrays.stream(colors).filter(color -> !colorBounds(image, color).isEmpty()).collect(Collectors.toList());
    }

    private static Rectangle colorBounds(BufferedImage image, Color color) {
        return colorBounds(image, color, new Rectangle(0, 0, image.getWidth(), image.getHeight()));
    }

    private static Rectangle colorBounds(BufferedImage image, Color color, Rectangle area) {
        Rectangle bounds = null;
        final Rectangle search = area.intersection(new Rectangle(0, 0, image.getWidth(), image.getHeight()));
        for (int y = search.y; y < search.y + search.height; y++) {
            for (int x = search.x; x < search.x + search.width; x++) {
                if (image.getRGB(x, y) == color.getRGB()) {
                    final Rectangle pixel = new Rectangle(x, y, 1, 1);
                    bounds = bounds == null ? pixel : bounds.union(pixel);
                }
            }
        }
        return bounds == null ? new Rectangle() : bounds;
    }

    private static void assertPaintedName(BufferedImage row, Rectangle preview, FontMetrics metrics, int x, int width, String name) {
        final BufferedImage expected = new BufferedImage(width, preview.height, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = expected.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, preview.height);
            g.setColor(PREVIEW_TEXT);
            g.setFont(metrics.getFont());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.drawString(name, 0, (preview.height - metrics.getHeight()) / 2 + metrics.getAscent());
        }
        finally {
            g.dispose();
        }
        final int height = preview.height - 4;
        assertThat(Arrays.equals(pixels(row, new Rectangle(x, preview.y + 2, width, height)),
            pixels(expected, new Rectangle(0, 2, width, height)))).as("painted name is %s", name).isTrue();
    }

    private static int[] pixels(BufferedImage image, Rectangle area) {
        return image.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width);
    }

    private static long colorCount(BufferedImage image, Color color, int from, int to, int y) {
        return IntStream.range(from, to).filter(x -> image.getRGB(x, y) == color.getRGB()).count();
    }

    private static String tooltipAt(JList<StyleListItem> list, IStyle style, int x, int y) {
        return list.getToolTipText(new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0, x, cell(list, style).y + y,
            0, false));
    }

    private static final int CONTENT_TEST_WIDTH = 14;

    private static List<Rectangle> clippedSectionBounds(JList<StyleListItem> list, IStyle style, BufferedImage image) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final List<Rectangle> sections = new ArrayList<>();
        final int x = rowMetrics.rowInset + 1;
        String previous = null;
        for (int y = 0; y < image.getHeight(); y++) {
            final String tooltip = tooltipAt(list, style, x, y);
            if (tooltip != null) {
                if (tooltip.equals(previous))
                    sections.get(sections.size() - 1).height++;
                else
                    sections.add(new Rectangle(x, y, CONTENT_TEST_WIDTH, 1));
            }
            previous = tooltip;
        }
        return sections;
    }

    private static Color blend(Color color, Color background) {
        return ColorUtils.blendColors(color, background);
    }

    private static NodeStyleModel format(NodeModel node) {
        return NodeStyleModel.createNodeStyleModel(node);
    }

    private NodeModel styleMapNode(IStyle style) {
        final NodeModel definition = PredefinedStyleTestSupport.predefinedStyleNode(style);
        definition.getMap().putExtension(MapStyleModel.class, fixture.mapStyles);
        when(MapStyle.getController(fixture.mode).getBackground(definition.getMap())).thenReturn(Color.WHITE);
        return definition;
    }

    private StyleLook preview(IStyle style) {
        return reader.readPreview(fixture.definition(style));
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
