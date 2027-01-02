package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.assignmentIconOnWhite;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.click;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.clickAssignAndRemove;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.clickPreview;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.focus;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.followSelection;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.menuItem;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;

import javax.accessibility.AccessibleContext;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.TranslatedObject;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.AutomaticLayout;
import org.freeplane.features.styles.AutomaticLayoutController;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleFactory;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.RecordingStylesPanel;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.main.mindmapmode.stylemode.EditStylesAction;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelAssignmentTest {
    private static final String ASSIGN_AND_REMOVE = "styles_panel.assign_and_remove_overriding_local_formatting";
    private static final String EXPLICIT_ICON = "styleAssignmentExplicit";
    private static final String NODE_CONDITIONAL_ICON = "styleAssignmentNodeConditional";
    private static final String MAP_CONDITIONAL_ICON = "styleAssignmentMapConditional";
    private static final String LEVEL_ICON = "styleAssignmentLevel";
    private StyleAssignmentTestFixture fixture;
    private static final int PANEL_HEIGHT = 300;
    private StylesPanel panel;
    private RecordingStylesPanel uut;
    private JList<StyleListItem> list;
    private JViewport viewport;

    private StyleRowMetrics rowMetrics;

    @Before
    public void setUp() {
        fixture = new StyleAssignmentTestFixture();
        rowMetrics = new StyleRowMetrics();
    }

    @After
    public void closeFixture() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            if (fixture != null)
                fixture.close();
        }
    }

    private EditStylesAction editStylesActionWithoutDialog() {
        final EditStylesAction edit = mock(EditStylesAction.class);
        doCallRealMethod().when(edit).actionPerformed(any());
        return edit;
    }

    @Test
    public void editStylesActionUsesTheSelectedNodesFirstStyle() throws Exception {
        final IStyle conditional = fixture.addStyle("Conditional");
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.selected), conditional);
        final EditStylesAction edit = editStylesActionWithoutDialog();

        SwingUtilities.invokeAndWait(() -> edit.actionPerformed(null));

        verify(edit).edit(conditional);
    }

    @Test
    public void editStylesActionWithoutASelectedNodeRequestsNoSpecificStyle() throws Exception {
        fixture.select();
        final EditStylesAction edit = editStylesActionWithoutDialog();

        SwingUtilities.invokeAndWait(() -> edit.actionPerformed(null));

        verify(edit).edit(null);
    }

    @Test
    public void editStylesOpensTheCurrentStyleAndEditOpensTheMenuRowsStyle() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        final EditStylesAction edit = editStylesActionWithoutDialog();
        when(fixture.mode.getAction("EditStylesAction")).thenReturn(edit);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JButton editStyles = findButton(panel, "EditStylesAction.text");
            assertThat(editStyles).isNotNull();
            editStyles.doClick(0);
            verify(edit).edit(current);

            menuItem(panel, other, "styles_panel.edit_style").doClick(0);
            verify(edit).edit(other);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(styleList(panel).getSelectedValue().style).isEqualTo(current);

            fixture.select();
            editStyles.doClick(0);
            verify(edit).edit(null);
        });
    }

    @Test
    public void stylesListExposesTheAccessibleRoleAndNameOfAStyleRow() throws Exception {
        final IStyle style = fixture.addStyle("Example");

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int row = rowFor(list, style);
            final AccessibleContext child = list.getAccessibleContext().getAccessibleChild(row).getAccessibleContext();

            assertThat(child.getAccessibleRole()).isNotNull();
            assertThat(child.getAccessibleName()).isEqualTo(style.toString());
        });
    }

    @Test
    public void followsThePrimaryNodesCurrentStyle() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle second = fixture.addStyle("Second");
        final IStyle third = fixture.addStyle("Third");
        final NodeModel secondary = new NodeModel(fixture.map);
        secondary.setParent(fixture.root);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(first);
        LogicalStyleModel.createExtension(secondary).setStyle(second);

        final StylesPanel[] visible = new StylesPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            visible[0] = panel;
            final JList<StyleListItem> list = styleList(panel);
            assertThat(list.getSelectedValue().style).isEqualTo(first);

            fixture.select(secondary, fixture.selected);
            panel.onSelect(secondary);
            assertThat(list.getSelectedValue().style).isEqualTo(second);

            final MLogicalStyleController styles = (MLogicalStyleController) fixture.mode
                .getExtension(LogicalStyleController.class);
            styles.setStyle(secondary, third);
            assertThat(list.getSelectedValue().style).isEqualTo(third);
            assertThat(findButton(panel, "styles_panel.assign")).isNull();
            assertThat(findButton(panel, ASSIGN_AND_REMOVE)).isNull();

            fixture.select();
            panel.onDeselect(secondary);
        });
        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(visible[0]);
            assertThat(list.getSelectedValue()).isNull();

            clickPreview(list, second);
            clickAssignAndRemove(list, second);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_ENTER, 0);
            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);

            assertThat(list.getSelectedValue()).isNull();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(first);
            assertThat(LogicalStyleModel.getStyle(secondary)).isEqualTo(third);
        });
    }

    @Test
    public void clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting() throws Exception {
        final IStyle previous = fixture.addStyle("Previous");
        final IStyle assigned = fixture.addStyle("Assigned");
        EdgeModel.createEdgeModel(fixture.definition(previous)).setColor(Color.MAGENTA);
        EdgeModel.createEdgeModel(fixture.definition(assigned)).setColor(Color.BLUE);
        final IStyle lineType = fixture.addStyle("Line type");
        EdgeModel.createEdgeModel(fixture.definition(lineType)).setDash(Dash.DASHES);
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.definition(assigned)), lineType);
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        LogicalStyleModel.createExtension(first).setStyle(previous);
        first.setText("First node contents");
        second.setText("Second node contents");
        EdgeModel.createEdgeModel(first).setColor(Color.RED);
        EdgeModel.createEdgeModel(second).setColor(Color.GREEN);
        EdgeModel.getModel(second).setDash(Dash.CLOSE_DOTS);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            clickPreview(list, assigned);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertThat(list.getSelectedValue().style).isEqualTo(assigned);
            assertLocalEdgeFormatting(first, second);

            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(previous);
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            assertThat(list.getSelectedValue().style).isEqualTo(previous);
            assertLocalEdgeFormatting(first, second);

            fixture.undo.redo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertThat(list.getSelectedValue().style).isEqualTo(assigned);
            assertLocalEdgeFormatting(first, second);
            assertThat(first.getText()).isEqualTo("First node contents");
            assertThat(second.getText()).isEqualTo("Second node contents");
        });
    }

    @Test
    public void assignAndRemoveClearsOnlyValuesDefinedByTheRowsStyle() throws Exception {
        final IStyle fallback = fixture.addStyle("Fallback");
        EdgeModel.createEdgeModel(fixture.definition(fallback)).setDash(Dash.DASHES);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, fallback, false);
        final IStyle assigned = styleDefiningEdgeColorAndHorizontalGap();
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        localFormatting(first, Color.BLUE, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(second, Color.GREEN, Dash.SOLID, 35, 45);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int index = rowFor(list, assigned);
            final Rectangle cell = list.getCellBounds(index, index);
            final int buttonX = cell.x + cell.width - rowMetrics.rowInset - 3 * rowMetrics.menuSize / 2;
            final MouseEvent hover = new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0,
                buttonX, cell.y + cell.height / 2, 0, false);
            assertThat(list.getToolTipText(hover)).isEqualTo(ASSIGN_AND_REMOVE);

            clickAssignAndRemove(list, assigned);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertOverridingValuesRemoved(first, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(second, Dash.SOLID, 45);

            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isNull();
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.BLUE);
            assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
            assertThat(LocationModel.getModel(first).getBaseHGap()).isEqualTo(pt(30));
            assertThat(LocationModel.getModel(second).getBaseHGap()).isEqualTo(pt(35));

            fixture.undo.redo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertOverridingValuesRemoved(first, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(second, Dash.SOLID, 45);
        });
    }

    @Test
    public void showsPrimaryNodeBecomingExplicitWithoutMovingCurrentMarker() throws Exception {
        final IStyle conditional = fixture.addStyle("Conditional");
        final IStyle other = fixture.addStyle("Other");
        configureAssignmentIconPreviews(conditional);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, conditional, false);
        final NodeModel second = addSelectedNode();
        LogicalStyleModel.createExtension(second).setStyle(other);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int row = rowFor(list, conditional);
            final int otherRow = rowFor(list, other);
            final Rectangle icon = assertAssignmentIcon(list, conditional, MAP_CONDITIONAL_ICON, "actual_map_styles");
            final int inset = rowMetrics.scaler.scale(2);
            final int y = rowMetrics.rowInset;
            final int markerColor = paintRow(renderer(list, row), list.getCellBounds(row, row)).getRGB(inset, y);
            final Component notCurrent = renderer(list, otherRow);
            assertThat(paintRow(notCurrent, list.getCellBounds(otherRow, otherRow)).getRGB(inset, y)).isNotEqualTo(markerColor);

            click(list, icon.x + icon.width / 2, icon.y + icon.height / 2);

            final Rectangle afterBounds = list.getCellBounds(row, row);
            final Component after = renderer(list, row);
            assertThat(paintRow(after, afterBounds).getRGB(inset, y)).isEqualTo(markerColor);
            assertAssignmentIcon(list, conditional, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            assertThat(list.getSelectedIndex()).isEqualTo(row);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(conditional);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(conditional);
        });
    }

    @Test
    public void showsAllFourAssignmentSourcesWithoutSelectingOtherRows() throws Exception {
        final IStyle explicit = fixture.addStyle("Explicit");
        final IStyle nodeConditional = fixture.addStyle("Node");
        final IStyle mapConditional = fixture.addStyle("Map");
        final IStyle automatic = addLevelStyle(AutomaticLayout.ALL);
        final IStyle unassigned = fixture.addStyle("Unassigned");
        configureAssignmentIconPreviews(explicit, nodeConditional, mapConditional, automatic, unassigned);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(explicit);
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.selected), nodeConditional);
        matchingRule(fixture.mapStyles.getConditionalStyleModel(), mapConditional);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            assertAssignmentIcon(list, explicit, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            assertAssignmentIcon(list, nodeConditional, NODE_CONDITIONAL_ICON, "actual_node_styles");
            assertAssignmentIcon(list, mapConditional, MAP_CONDITIONAL_ICON, "actual_map_styles");
            assertAssignmentIcon(list, automatic, LEVEL_ICON, "automatic_layout");
            final int size = rowMetrics.scaler.scale(14);
            final int[] iconImages = Arrays.asList(EXPLICIT_ICON, NODE_CONDITIONAL_ICON, MAP_CONDITIONAL_ICON, LEVEL_ICON).stream()
                .map(icon -> assignmentIconOnWhite(icon, size).getRGB(0, 0, size, size, null, 0, size))
                .mapToInt(Arrays::hashCode).toArray();
            assertThat(iconImages).as("four distinct rendered icons").doesNotHaveDuplicates();
            assertNoAssignmentIcon(list, unassigned);
            final int explicitRow = rowFor(list, explicit);
            assertThat(list.getSelectedIndices()).containsExactly(explicitRow);
            final int inset = rowMetrics.scaler.scale(2);
            final int y = rowMetrics.rowInset;
            final int marker = paintRow(renderer(list, explicitRow), list.getCellBounds(explicitRow, explicitRow)).getRGB(inset, y);
            for (IStyle other : Arrays.asList(nodeConditional, mapConditional, automatic, unassigned)) {
                final int row = rowFor(list, other);
                assertThat(paintRow(renderer(list, row), list.getCellBounds(row, row)).getRGB(inset, y)).isNotEqualTo(marker);
            }
        });
    }

    @Test
    public void keepsMapConditionalIconForStylesAddedByAMapConditionalStyle() throws Exception {
        final IStyle first = fixture.addStyle("A");
        final IStyle nested = fixture.addStyle("B");
        configureAssignmentIconPreviews(first, nested);
        matchingRule(fixture.mapStyles.getConditionalStyleModel(), first);
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.definition(first)), nested);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            assertAssignmentIcon(list, first, MAP_CONDITIONAL_ICON, "actual_map_styles");
            assertAssignmentIcon(list, nested, MAP_CONDITIONAL_ICON, "actual_map_styles");
        });
    }

    @Test
    public void showsNodeConditionalIconOnlyOnTheCarryingNodesAssignments() throws Exception {
        final IStyle conditional = fixture.addStyle("Conditional");
        configureAssignmentIconPreviews(conditional);
        final NodeModel sibling = addSelectedNode();
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.selected), conditional);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JList<StyleListItem> list = styleList(panel);
            assertAssignmentIcon(list, conditional, NODE_CONDITIONAL_ICON, "actual_node_styles");

            fixture.select(sibling);
            panel.onSelect(sibling);

            assertNoAssignmentIcon(list, conditional);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isNull();
            assertThat(LogicalStyleModel.getStyle(sibling)).isNull();
        });
    }

    @Test
    public void refreshesAssignmentSourcesWhenThePrimaryNodeChanges() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle second = fixture.addStyle("Second");
        configureAssignmentIconPreviews(first, second);
        final NodeModel other = addSelectedNode();
        LogicalStyleModel.createExtension(fixture.selected).setStyle(first);
        LogicalStyleModel.createExtension(other).setStyle(second);
        final StylesPanel[] visible = new StylesPanel[1];

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            visible[0] = panel;
            final JList<StyleListItem> list = styleList(panel);
            assertAssignmentIcon(list, first, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            assertNoAssignmentIcon(list, second);

            fixture.select(other, fixture.selected);
            panel.onSelect(other);

            assertNoAssignmentIcon(list, first);
            assertAssignmentIcon(list, second, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            fixture.select();
            panel.onDeselect(other);
        });
        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(visible[0]);
            assertNoAssignmentIcon(list, first);
            assertNoAssignmentIcon(list, second);
            assertThat(list.getSelectedIndices()).isEmpty();
        });
    }

    @Test
    public void keepsFirstAssignmentSourceWhenLaterRulesAddTheSameStyle() throws Exception {
        final IStyle explicit = fixture.addStyle("Explicit");
        final IStyle nodeConditional = fixture.addStyle("Node");
        final IStyle automatic = addLevelStyle(AutomaticLayout.ALL);
        configureAssignmentIconPreviews(explicit, nodeConditional, automatic);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(explicit);
        final ConditionalStyleModel nodeRules = ConditionalStyleModel.createConditionalStyleModel(fixture.selected);
        matchingRule(nodeRules, explicit);
        matchingRule(nodeRules, nodeConditional);
        matchingRule(fixture.mapStyles.getConditionalStyleModel(), nodeConditional);
        matchingRule(fixture.mapStyles.getConditionalStyleModel(), automatic);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            assertAssignmentIcon(list, explicit, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            assertAssignmentIcon(list, nodeConditional, NODE_CONDITIONAL_ICON, "actual_node_styles");
            assertAssignmentIcon(list, automatic, MAP_CONDITIONAL_ICON, "actual_map_styles");
        });
    }

    @Test
    public void showsNoSourceForDefaultFallbackOrInactiveLevelStyle() throws Exception {
        final IStyle defaultStyle = MapStyleModel.DEFAULT_STYLE;
        fixture.addStyle(defaultStyle);
        final IStyle automatic = addLevelStyle(AutomaticLayout.HEADINGS);
        configureAssignmentIconPreviews(defaultStyle, automatic);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            assertThat(list.getSelectedValue().style).isEqualTo(defaultStyle);
            assertNoAssignmentIcon(list, defaultStyle);
            assertNoAssignmentIcon(list, automatic);

            clickPreview(list, defaultStyle);

            assertAssignmentIcon(list, defaultStyle, EXPLICIT_ICON, "styles_panel.current_style_explicit");
            assertNoAssignmentIcon(list, automatic);
        });
    }

    private void configureAssignmentIconPreviews(IStyle... styles) {
        // Match assignmentIconOnWhite and leave enough height for the full-size icon.
        for (IStyle style : styles) {
            final NodeStyleModel look = NodeStyleModel.createNodeStyleModel(fixture.definition(style));
            look.setShape(NodeStyleShape.rectangle);
            look.setBackgroundColor(Color.WHITE);
            // Antialiased magenta text on white cannot match the icon color #242424.
            look.setColor(Color.MAGENTA);
            look.setFontSize(16);
        }
    }

    private IStyle addLevelStyle(AutomaticLayout layout) {
        final IStyle level = StyleFactory.create(TranslatedObject.format("AutomaticLayout.level,1"));
        fixture.addStyle(level);
        new AutomaticLayoutController();
        fixture.root.addExtension(layout);
        return level;
    }

    private void matchingRule(ConditionalStyleModel rules, IStyle style) {
        fixture.logicalStyles.addConditionalStyle(rules, true, null, style, false);
    }

    private static Rectangle assertAssignmentIcon(JList<StyleListItem> list, IStyle style, String iconName, String sourceName) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final int row = rowFor(list, style);
        final Rectangle cell = list.getCellBounds(row, row);
        final Component renderer = renderer(list, row);
        assertThat(renderer.getAccessibleContext().getAccessibleName()).isEqualTo(style + " — " + sourceName);
        final BufferedImage painted = paintRow(renderer, cell);
        final Rectangle preview = new StyleRowLayout(cell.width, cell.height, 0, rowMetrics).style;
        final int size = rowMetrics.scaler.scale(14);
        final BufferedImage icon = assignmentIconOnWhite(iconName, size);
        final int[] expected = icon.getRGB(0, 0, size, size, null, 0, size);
        assertThat(Arrays.stream(expected).anyMatch(pixel -> pixel == 0xff242424)).isTrue();
        final int y = preview.y + (preview.height - size) / 2;
        for (int x = preview.x; x <= preview.x + preview.width - size; x++) {
            if (Arrays.equals(painted.getRGB(x, y, size, size, null, 0, size), expected))
                return new Rectangle(cell.x + x, cell.y + y, size, size);
        }
        throw new AssertionError(style + " does not show " + iconName);
    }

    private static void assertNoAssignmentIcon(JList<StyleListItem> list, IStyle style) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final int row = rowFor(list, style);
        final Rectangle cell = list.getCellBounds(row, row);
        final Component renderer = renderer(list, row);
        assertThat(renderer.getAccessibleContext().getAccessibleName()).isEqualTo(style.toString());
        final Rectangle preview = new StyleRowLayout(cell.width, cell.height, 0, rowMetrics).style;
        final BufferedImage painted = paintRow(renderer, cell);
        // Sample inside the preview border where the assignment icon would appear.
        final int sourceAreaWidth = rowMetrics.scaler.scale(28);
        final int sourceAreaX = preview.x + preview.width - sourceAreaWidth - rowMetrics.scaler.scale(4);
        final int halfHeight = rowMetrics.scaler.scale(4);
        final int[] pixels = painted.getRGB(sourceAreaX, preview.y + preview.height / 2 - halfHeight,
            sourceAreaWidth, 2 * halfHeight, null, 0, sourceAreaWidth);
        assertThat(Arrays.stream(pixels).anyMatch(pixel -> pixel == 0xff242424))
            .as("%s has no painted assignment source", style).isFalse();
    }

    @Test
    public void applyStyleClearsTheSameLocalValuesAsTheAssignmentButton() throws Exception {
        final IStyle assigned = styleDefiningEdgeColorAndHorizontalGap();
        addConditionalBold(assigned);
        final NodeModel fromButton = fixture.selected;
        final NodeModel fromMenu = new NodeModel(fixture.map);
        fromMenu.setParent(fixture.root);
        localFormatting(fromButton, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(fromMenu, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);
        NodeStyleModel.createNodeStyleModel(fromButton).setBold(false);
        NodeStyleModel.createNodeStyleModel(fromMenu).setBold(false);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            clickAssignAndRemove(styleList(panel), assigned);
            fixture.select(fromMenu);
            panel.onSelect(fromMenu);
            menuItem(panel, assigned, "styles_panel.apply_style_named").doClick(0);

            assertOverridingValuesRemoved(fromButton, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(fromMenu, Dash.CLOSE_DOTS, 40);
            assertThat(NodeStyleModel.isBold(fromButton)).isNull();
            assertThat(NodeStyleModel.isBold(fromMenu)).isNull();
        });
    }

    @Test
    public void clickingPanelFocusesAndRevealsCurrentStyle() throws Exception {
        final IStyle first = fixture.addStyle("First");
        addStylesToFillPanel();
        final IStyle current = fixture.addStyle("Current");
        final NodeModel levels = new NodeModel(fixture.map);
        final int levelCount = fixture.mapStyles.getNodeStyles().size() - 1;
        for (int i = 0; i < levelCount; i++)
            levels.insert(new NodeModel(fixture.map));
        when(fixture.mapStyles.getStyleNodeGroup(fixture.map, MapStyleModel.STYLES_AUTOMATIC_LAYOUT)).thenReturn(levels);
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            assertThat(followSelection(uut).isSelected()).isFalse();
            final Rectangle padding = cell(first);
            final int separator = rowFor(list, first) + 1;
            assertThat(list.getModel().getElementAt(separator).isBlank()).isTrue();
            final Rectangle blank = list.getCellBounds(separator, separator);
            final Rectangle heading = list.getCellBounds(0, 0);
            assertThat(list.getModel().getElementAt(0).isHeader()).isTrue();
            final JComponent toolbar = (JComponent) followSelection(uut).getParent();

            assertPanelClickReveals(current, list, list.getWidth() / 2, heading.y + heading.height / 2);
            assertPanelClickReveals(current, list, list.getWidth() / 2, blank.y + blank.height / 2);
            assertPanelClickReveals(current, list, list.getWidth() / 2, padding.y);
            assertPanelClickReveals(current, toolbar, toolbar.getWidth() - 2, toolbar.getHeight() / 2);
        });
    }

    private void openClickPanel(IStyle current) {
        if (current != null)
            LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        uut = new RecordingStylesPanel(fixture.mode);
        list = uut.styles;
        viewport = (JViewport) list.getParent();
        uut.setSize(600, PANEL_HEIGHT);
        uut.doLayout();
        followSelection(uut).getParent().doLayout();
        viewport.getParent().doLayout();
        viewport.doLayout();
    }

    private void assertPanelClickReveals(IStyle current, JComponent source, int x, int y) {
        viewport.setViewPosition(new Point());
        assertThat(viewport.getViewRect().intersects(cell(current))).isFalse();
        assertThat(source.getVisibleRect().contains(x, y)).isTrue();
        assertThat(SwingUtilities.getDeepestComponentAt(source, x, y)).isSameAs(source);

        clickAndGrantListFocus(source, x, y);
        assertCurrentStyleFocusedAndVisible(current);
        uut.loseListFocus();
    }

    private void clickAndGrantListFocus(JComponent source, int x, int y) {
        int requests = uut.focusRequests;
        click(source, x, y);
        assertThat(uut.focusRequests).isEqualTo(requests + 1);
        uut.gainListFocus();
    }

    private void assertCurrentStyleFocusedAndVisible(IStyle current) {
        assertThat(viewport.getViewRect().contains(cell(current))).isTrue();
        assertThat(topBorder(list, rowFor(list, current)))
            .contains(list.getSelectionForeground().getRGB(), list.getSelectionBackground().getRGB());
        assertThat(list.getSelectedValue().style).isEqualTo(current);
        assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
    }

    @Test
    public void clickingPanelAfterHoverFocusesAndRevealsCurrentStyle() throws Exception {
        final IStyle other = fixture.addStyle("Other");
        addStylesToFillPanel();
        final IStyle current = fixture.addStyle("Current");
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            viewport.setViewPosition(new Point());
            final Rectangle preview = cell(other);
            mouse(list, MouseEvent.MOUSE_ENTERED, preview.getCenterX(), preview.getCenterY());
            assertThat(topBorder(list, rowFor(list, other))).containsOnly(list.getForeground().getRGB());
            assertThat(uut.focusRequests).isZero();

            assertThat(viewport.getViewRect().intersects(cell(current))).isFalse();

            clickAndGrantListFocus(list, list.getWidth() / 2, preview.y);

            assertCurrentStyleFocusedAndVisible(current);
        });
    }

    @Test
    public void clickingPaddingAfterScrollingPastHoveredCurrentStyleRestoresDashedFocus() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        fixture.addStyle("Between 1");
        fixture.addStyle("Between 2");
        final IStyle other = fixture.addStyle("Other");
        addStylesToFillPanel();
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            final Rectangle preview = cell(current);
            final int x = (int) preview.getCenterX();
            final int y = (int) preview.getCenterY();
            mouse(list, MouseEvent.MOUSE_ENTERED, x, y);
            assertThat(topBorder(list, rowFor(list, current))).containsOnly(list.getSelectionForeground().getRGB());
            final int padding = cell(other).y;
            viewport.setViewPosition(new Point(0, padding - y));
            assertThat(viewport.getViewPosition().y + y).isEqualTo(padding);
            assertThat(viewport.getViewRect().intersects(preview)).isFalse();
            assertThat(uut.focusRequests).isZero();

            clickAndGrantListFocus(list, x, padding);

            assertCurrentStyleFocusedAndVisible(current);
        });
    }

    @Test
    public void clickingPanelAfterHoverReturnsFocusToCurrentStyle() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            final Rectangle preview = cell(other);
            final int x = (int) preview.getCenterX();
            final int padding = preview.y;
            uut.gainListFocus();
            assertCurrentStyleFocusedAndVisible(current);

            mouse(list, MouseEvent.MOUSE_MOVED, x, preview.getCenterY());
            assertThat(topBorder(list, rowFor(list, other))).containsOnly(list.getForeground().getRGB());
            mouse(list, MouseEvent.MOUSE_MOVED, x, padding);
            assertThat(topBorder(list, rowFor(list, other)))
                .contains(list.getForeground().getRGB(), list.getBackground().getRGB());

            click(list, x, padding);
            assertThat(uut.focusRequests).isZero();

            assertCurrentStyleFocusedAndVisible(current);
            assertThat(topBorder(list, rowFor(list, other))).containsOnly(list.getBackground().getRGB());
        });
    }

    @Test
    public void clickingPanelAfterKeyboardNavigationReturnsFocusToCurrentStyle() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            uut.gainListFocus();
            press(list, KeyEvent.VK_DOWN, 0);
            assertThat(topBorder(list, rowFor(list, other)))
                .contains(list.getForeground().getRGB(), list.getBackground().getRGB());

            click(list, list.getWidth() / 2, 1);
            assertThat(uut.focusRequests).isZero();

            assertCurrentStyleFocusedAndVisible(current);
        });
    }

    @Test
    public void clickingPanelRevealsCurrentStyleAfterManualScrolling() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        addStylesToFillPanel();
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(current);
            uut.gainListFocus();
            assertCurrentStyleFocusedAndVisible(current);
            scrollBelow(current);

            click(list, list.getWidth() / 2, viewport.getViewPosition().y);
            assertThat(uut.focusRequests).isZero();

            assertCurrentStyleFocusedAndVisible(current);
        });
    }

    @Test
    public void clickingPanelFocusesFirstStyleWhenNoStyleIsSelected() throws Exception {
        final IStyle first = fixture.addStyle("First");
        fixture.select();
        SwingUtilities.invokeAndWait(() -> {
            openClickPanel(null);
            final int below = cell(first).y + cell(first).height + 5;
            assertThat(below).isLessThan(list.getHeight());

            clickAndGrantListFocus(list, list.getWidth() / 2, below);

            assertThat(list.getSelectedIndex()).isEqualTo(-1);
            assertThat(topBorder(list, rowFor(list, first)))
                .contains(list.getForeground().getRGB(), list.getBackground().getRGB());
        });
    }

    @Test
    public void focusRectangleEndsBeforeAssignAndRemoveButton() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int row = rowFor(list, current);
            final Rectangle cell = list.getCellBounds(row, row);
            final BufferedImage before = paintRow(renderer(list, row), cell);

            focus(list, FocusEvent.FOCUS_GAINED);

            final BufferedImage focused = paintRow(renderer(list, row), cell);
            assertThat(topBorder(list, row))
                .contains(list.getSelectionForeground().getRGB(), list.getSelectionBackground().getRGB());
            new StylesPanelTestSupport.FrameChecks(UITools.FONT_SCALE_FACTOR)
                .assertCenteredRectangle(before, focused, Math.round(4 * UITools.FONT_SCALE_FACTOR));
        });
    }

    @Test
    public void hoveringShowsSolidRectangleWithoutTakingKeyboardFocus() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);

        SwingUtilities.invokeAndWait(() -> {
            final RecordingStylesPanel uut = new RecordingStylesPanel(fixture.mode);
            final JList<StyleListItem> list = uut.styles;
            final int row = rowFor(list, other);
            final Rectangle cell = list.getCellBounds(row, row);
            final int[] withoutHover = topBorder(list, row);

            mouse(list, MouseEvent.MOUSE_ENTERED, cell.getCenterX(), cell.getCenterY());

            assertThat(topBorder(list, row)).containsOnly(list.getForeground().getRGB());
            assertThat(uut.focusRequests).isZero();
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(list.getSelectedValue().style).isEqualTo(current);

            mouse(list, MouseEvent.MOUSE_EXITED, -1, -1);
            assertThat(topBorder(list, row)).containsExactly(withoutHover);
        });
    }

    @Test
    public void keyboardFocusFollowsMouseOverStyles() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int first = rowFor(list, current);
            final int second = rowFor(list, other);
            final Rectangle cell = list.getCellBounds(second, second);
            final int[] unfocused = topBorder(list, first);
            focus(list, FocusEvent.FOCUS_GAINED);

            mouse(list, MouseEvent.MOUSE_ENTERED, cell.getCenterX(), cell.getCenterY());

            assertThat(topBorder(list, first)).containsExactly(unfocused);
            assertThat(topBorder(list, second)).containsOnly(list.getForeground().getRGB());
            assertThat(list.getSelectedIndex()).isEqualTo(first);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            mouse(list, MouseEvent.MOUSE_EXITED, -1, -1);
            assertThat(topBorder(list, second)).contains(list.getForeground().getRGB(), list.getBackground().getRGB());
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(other);
        });
    }

    @Test
    public void arrowKeysSuppressHoverUntilMouseMoves() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle second = fixture.addStyle("Second");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(first);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int currentRow = rowFor(list, first);
            final int otherRow = rowFor(list, second);
            final Rectangle cell = list.getCellBounds(otherRow, otherRow);
            final int[] unfocused = topBorder(list, otherRow);
            focus(list, FocusEvent.FOCUS_GAINED);
            final int[] dashed = topBorder(list, currentRow);

            mouse(list, MouseEvent.MOUSE_MOVED, cell.getCenterX(), cell.getCenterY());
            assertThat(topBorder(list, otherRow)).containsOnly(list.getForeground().getRGB());
            press(list, KeyEvent.VK_UP, 0);
            assertThat(topBorder(list, currentRow)).containsExactly(dashed);
            assertThat(topBorder(list, otherRow)).containsExactly(unfocused);

            press(list, KeyEvent.VK_DOWN, 0);
            assertThat(topBorder(list, otherRow)).contains(list.getForeground().getRGB(), list.getBackground().getRGB());
            mouse(list, MouseEvent.MOUSE_MOVED, cell.getCenterX() + 1, cell.getCenterY());
            assertThat(topBorder(list, otherRow)).containsOnly(list.getForeground().getRGB());
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(first);
        });
    }

    @Test
    public void hoveringOutsideStyleAssignmentTargetsHidesSolidRectangle() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        DetailModel.createDetailText(fixture.definition(current)).setText("Details");

        SwingUtilities.invokeAndWait(() -> {
            LocalModificationTracker.publish(fixture.selected, 1, Collections.singletonList(
                new LocalModificationTracker.Item("Font size", () -> {})));
            try {
                final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
                final int row = rowFor(list, current);
                final Rectangle cell = list.getCellBounds(row, row);
                final StyleRowLayout layout = new StyleRowLayout(cell.width, cell.height, 0, rowMetrics);
                final Rectangle marker = new StyleModificationMarker(rowMetrics.scaler).boundsIn(layout.style);
                final int[] withoutHover = topBorder(list, row);

                for (Rectangle excluded : Arrays.asList(layout.assignAndRemove, layout.menu, marker)) {
                    mouse(list, MouseEvent.MOUSE_MOVED, cell.getCenterX(), cell.getCenterY());
                    assertThat(topBorder(list, row)).containsOnly(list.getSelectionForeground().getRGB());
                    mouse(list, MouseEvent.MOUSE_MOVED, cell.x + excluded.getCenterX(), cell.y + excluded.getCenterY());
                    assertThat(topBorder(list, row)).as("over %s", excluded).containsExactly(withoutHover);
                }
                mouse(list, MouseEvent.MOUSE_MOVED, cell.x + layout.edge.getCenterX(), cell.getCenterY());
                assertThat(topBorder(list, row)).containsOnly(list.getSelectionForeground().getRGB());
                mouse(list, MouseEvent.MOUSE_MOVED, cell.x + layout.style.x + rowMetrics.scaler.scale(6), cell.getCenterY());
                assertThat(topBorder(list, row)).as("over expansion mark").containsExactly(withoutHover);
                mouse(list, MouseEvent.MOUSE_MOVED, cell.getCenterX(), cell.getCenterY());
                mouse(list, MouseEvent.MOUSE_MOVED, cell.getCenterX(), cell.y);
                assertThat(topBorder(list, row)).as("over padding").containsExactly(withoutHover);
            }
            finally {
                LocalModificationTracker.publish(null, 0, Collections.emptyList());
            }
        });
    }

    private static void mouse(JList<?> list, int eventId, double x, double y) {
        list.dispatchEvent(new MouseEvent(list, eventId, 0, 0, (int) x, (int) y, 0, false));
    }

    private static int[] topBorder(JList<StyleListItem> list, int row) {
        final StyleRowMetrics rowMetrics = new StyleRowMetrics();
        final BufferedImage image = paintRow(renderer(list, row), list.getCellBounds(row, row));
        final int y = rowMetrics.scaler.scale(list.isSelectedIndex(row) ? 5 : 3);
        final int width = rowMetrics.scaler.scale(12);
        return image.getRGB(rowMetrics.rowInset, y, width, 1, null, 0, width);
    }

    @Test
    public void movesKeyboardFocusWithoutSelectingAndAssignsOnEnter() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle level = fixture.addStyle("Level");
        final NodeModel levels = new NodeModel(fixture.map);
        levels.insert(new NodeModel(fixture.map));
        when(fixture.mapStyles.getStyleNodeGroup(fixture.map, MapStyleModel.STYLES_AUTOMATIC_LAYOUT)).thenReturn(levels);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        EdgeModel.createEdgeModel(fixture.definition(level)).setColor(Color.BLUE);
        EdgeModel.createEdgeModel(fixture.selected).setColor(Color.RED);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int currentRow = rowFor(list, current);
            final int levelRow = rowFor(list, level);
            assertThat(levelRow - currentRow).isGreaterThan(1);
            final int[] withoutFocus = topBorder(list, levelRow);

            for (int row = currentRow + 1; row < levelRow; row++) {
                final Rectangle bounds = list.getCellBounds(row, row);
                click(list, bounds.x + rowMetrics.rowInset + rowMetrics.edgeWidth + rowMetrics.padding,
                    bounds.y + bounds.height / 2);
            }
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);

            assertThat(list.getSelectedIndex()).isEqualTo(currentRow);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(topBorder(list, levelRow)).contains(list.getForeground().getRGB(), list.getBackground().getRGB());

            press(list, KeyEvent.VK_UP, 0);
            assertThat(topBorder(list, levelRow)).containsExactly(withoutFocus);
            press(list, KeyEvent.VK_DOWN, 0);
            focus(list, FocusEvent.FOCUS_LOST);
            assertThat(topBorder(list, levelRow)).containsExactly(withoutFocus);
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            press(list, KeyEvent.VK_ENTER, 0);

            assertThat(list.getSelectedIndex()).isEqualTo(levelRow);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(level);
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.RED);
        });
    }

    @Test
    public void shiftEnterAssignsAndRemovesOverridingLocalFormatting() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = styleDefiningEdgeColorAndHorizontalGap();
        addConditionalBold(next);
        NodeStyleModel.createNodeStyleModel(fixture.selected).setBold(false);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        localFormatting(fixture.selected, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final KeyStroke shiftEnter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);
            assertThat(list.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(shiftEnter)).isNull();
            assertThat(list.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(shiftEnter)).isNull();

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            assertThat(list.getSelectedValue().style).isEqualTo(current);
            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);

            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
            assertThat(list.getSelectedValue().style).isEqualTo(next);
            assertOverridingValuesRemoved(fixture.selected, Dash.CLOSE_DOTS, 40);
            assertThat(NodeStyleModel.isBold(fixture.selected)).isNull();
        });
    }

    @Test
    public void remembersFollowSelectionIndependentlyOfOutline() throws Exception {
        final ResourceController resources = ResourceController.getResourceController();
        when(resources.getBooleanProperty("outline.displayMode", false)).thenReturn(true);
        SwingUtilities.invokeAndWait(() -> {
            final JToggleButton toggle = followSelection(fixture.openStylesPanel());
            assertThat(toggle.isSelected()).isFalse();
            assertThat(toggle.isFocusable()).isFalse();
            toggle.doClick(0);
            verify(resources).setProperty("styles.followSelection", true);

            when(resources.getBooleanProperty("styles.followSelection", false)).thenReturn(true);
            final JToggleButton restored = followSelection(fixture.openStylesPanel());
            assertThat(restored.isSelected()).isTrue();
            restored.doClick(0);
            verify(resources).setProperty("styles.followSelection", false);
            verify(resources, never()).setProperty(eq("outline.displayMode"), anyBoolean());
        });
    }

    @Test
    public void revealsCurrentStyleWhenFollowSelectionIsEnabled() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle focused = fixture.addStyle("Focused");
        addDistantStyle();
        SwingUtilities.invokeAndWait(() -> {
            openViewport(current);
            viewport.setSize(list.getWidth(), cell(current).union(cell(focused)).height);
            viewport.doLayout();
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            scrollBelow(current);
            followSelection(panel).doClick(0);

            assertThat(viewport.getViewPosition().y).isEqualTo(cell(current).y);
            final Point position = viewport.getViewPosition();
            followSelection(panel).doClick(0);
            assertThat(viewport.getViewPosition()).isEqualTo(position);
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(focused);
        });
    }

    @Test
    public void followsChangesToThePrimaryNodeOrItsCurrentStyle() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle last = addDistantStyle();
        final NodeModel other = addSelectedNode();
        LogicalStyleModel.createExtension(other).setStyle(first);
        SwingUtilities.invokeAndWait(() -> {
            openViewport(first);
            followSelection(panel).doClick(0);
            scrollBelow(first);
            fixture.select(other);
            panel.onSelect(other);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewPosition().y).isEqualTo(cell(first).y);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            final MLogicalStyleController styles = (MLogicalStyleController) fixture.mode
                .getExtension(LogicalStyleController.class);
            styles.setStyle(other, last);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewRect().getMaxY()).isEqualTo(cell(last).getMaxY());
            assertThat(list.getSelectedValue().style).isEqualTo(last);
            press(list, KeyEvent.VK_ENTER, 0);
            final int focusedRow = rowFor(list, first) + 1;
            assertThat(viewport.getViewRect().contains(list.getCellBounds(focusedRow, focusedRow))).isTrue();
            assertThat(LogicalStyleModel.getStyle(other)).isEqualTo(last);
        });
    }

    @Test
    public void revealsTheCurrentStyleAfterTheViewportIsLaidOut() throws Exception {
        final IStyle last = addDistantStyle();
        when(ResourceController.getResourceController().getBooleanProperty("styles.followSelection", false)).thenReturn(true);
        SwingUtilities.invokeAndWait(() -> {
            LogicalStyleModel.createExtension(fixture.selected).setStyle(last);
            panel = fixture.openStylesPanel();
        });
        SwingUtilities.invokeAndWait(() -> {
            list = styleList(panel);
            viewport = (JViewport) list.getParent();
            viewport.setSize(list.getWidth(), 90);
            viewport.doLayout();
        });
        SwingUtilities.invokeAndWait(() -> assertThat(viewport.getViewRect().contains(cell(last))).isTrue());
    }

    @Test
    public void preservesManualScrollingOnUnrelatedRefreshes() throws Exception {
        final IStyle first = fixture.addStyle("First");
        addDistantStyle();
        SwingUtilities.invokeAndWait(() -> {
            openViewport(first);
            followSelection(panel).doClick(0);
            scrollBelow(first);
            panel.nodeChanged(null);
            panel.afterMapChange(fixture.map, fixture.map);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewPosition().y).isEqualTo((int) cell(first).getMaxY());
            fixture.select();
            panel.onDeselect(fixture.selected);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(list.getSelectedIndex()).isEqualTo(-1);
            assertThat(viewport.getViewPosition().y).isEqualTo((int) cell(first).getMaxY());
        });
    }

    @Test
    public void preservesScrollPositionWhenFollowSelectionIsDisabled() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle last = addDistantStyle();
        final NodeModel other = addSelectedNode();
        LogicalStyleModel.createExtension(other).setStyle(last);
        SwingUtilities.invokeAndWait(() -> {
            openViewport(first);
            fixture.select(other);
            panel.onSelect(other);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(list.getSelectedValue().style).isEqualTo(last);
            assertThat(viewport.getViewPosition().y).isZero();
            assertThat(viewport.getViewRect().intersects(cell(last))).isFalse();
        });
    }

    @Test
    public void revealsHiddenFocusedStyleBeforeAssigning() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = fixture.addStyle("Next");
        addDistantStyle();
        SwingUtilities.invokeAndWait(() -> {
            openViewport(current);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);

            viewport.setViewPosition(new Point(0, cell(next).y + cell(next).height / 2));
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(viewport.getViewRect().contains(cell(next))).isTrue();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            followSelection(panel).doClick(0);
            scrollBelow(next);
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(viewport.getViewRect().contains(cell(next))).isTrue();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
        });
    }

    @Test
    public void revealsHiddenFocusedStyleBeforeRemovingLocalFormatting() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = styleDefiningEdgeColorAndHorizontalGap();
        addDistantStyle();
        localFormatting(fixture.selected, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);
        SwingUtilities.invokeAndWait(() -> {
            openViewport(current);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            scrollBelow(next);
            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);

            assertThat(viewport.getViewRect().contains(cell(next))).isTrue();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.GREEN);
            assertThat(LocationModel.getModel(fixture.selected).getBaseHGap()).isEqualTo(pt(30));

            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
            assertOverridingValuesRemoved(fixture.selected, Dash.CLOSE_DOTS, 40);
        });
    }

    @Test
    public void assignsWhenOnlyExpandedDetailsAreOutsideTheViewport() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = fixture.addStyle("Next");
        final TextController text = mock(TextController.class);
        when(fixture.mode.getExtension(TextController.class)).thenReturn(text);
        when(text.getTransformedObjectNoFormattingNoThrow(any(), any(), any())).thenAnswer(call -> call.getArgument(2));
        DetailModel.createDetailText(fixture.definition(next)).setText("Details");
        SwingUtilities.invokeAndWait(() -> {
            openViewport(current);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            final Rectangle preview = cell(next);
            final StyleRowLayout layout = new StyleRowLayout(preview.width, preview.height, 0, rowMetrics);
            click(list, layout.style.x + rowMetrics.scaler.scale(6), (int) preview.getCenterY());
            viewport.setSize(list.getWidth(), preview.height);
            viewport.setViewPosition(new Point(0, preview.y));
            assertThat(viewport.getViewRect().contains(preview)).isTrue();
            assertThat(cell(next).height).isGreaterThan(viewport.getHeight());

            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
        });
    }

    @Test
    public void allowsKeyboardAssignmentOfAPreviewTallerThanTheViewport() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = fixture.addStyle("Tall");
        NodeStyleModel.createNodeStyleModel(fixture.definition(next)).setFontSize(100);
        SwingUtilities.invokeAndWait(() -> {
            openViewport(current);
            assertThat(cell(next).height).isGreaterThan(viewport.getHeight());
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            assertThat(viewport.getViewPosition().y).isEqualTo(cell(next).y);
            viewport.setViewPosition(new Point(0, 0));

            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(viewport.getViewPosition().y).isEqualTo(cell(next).y);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
        });
    }

    private void openViewport(IStyle current) {
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        panel = fixture.openStylesPanel();
        list = styleList(panel);
        viewport = (JViewport) list.getParent();
        viewport.setSize(list.getWidth(), 90);
        viewport.doLayout();
    }

    private void addStylesToFillPanel() {
        final int minimumRowHeight = rowMetrics.menuSize + rowMetrics.rowVerticalPadding;
        final int rows = (int) Math.ceil((double) PANEL_HEIGHT / minimumRowHeight);
        for (int i = 0; i < rows; i++)
            fixture.addStyle("Filler " + i);
    }

    private IStyle addDistantStyle() {
        for (int i = 0; i < 6; i++)
            fixture.addStyle("Between " + i);
        return fixture.addStyle("Last");
    }

    private Rectangle cell(IStyle style) {
        final int row = rowFor(list, style);
        return list.getCellBounds(row, row);
    }

    private void scrollBelow(IStyle style) {
        viewport.setViewPosition(new Point(0, (int) cell(style).getMaxY()));
        assertThat(viewport.getViewRect().intersects(cell(style))).isFalse();
    }

    private static void press(JList<?> list, int key, int modifiers) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(list,
            new KeyEvent(list, KeyEvent.KEY_PRESSED, 0, modifiers, key, KeyEvent.CHAR_UNDEFINED));
    }

    private static void assertLocalEdgeFormatting(NodeModel first, NodeModel second) {
        assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.RED);
        assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
        assertThat(EdgeModel.getModel(second).getDash()).isEqualTo(Dash.CLOSE_DOTS);
    }

    private void addConditionalBold(IStyle style) {
        final IStyle emphasis = fixture.addStyle("Emphasis");
        NodeStyleModel.createNodeStyleModel(fixture.definition(emphasis)).setBold(true);
        matchingRule(ConditionalStyleModel.createConditionalStyleModel(fixture.definition(style)), emphasis);
    }

    private IStyle styleDefiningEdgeColorAndHorizontalGap() {
        final IStyle style = fixture.addStyle("Edge color and horizontal gap");
        final NodeModel definition = fixture.definition(style);
        EdgeModel.createEdgeModel(definition).setColor(Color.BLUE);
        LocationModel.createLocationModel(definition).setBaseHGap(pt(20));
        return style;
    }

    private NodeModel addSelectedNode() {
        final NodeModel node = new NodeModel(fixture.map);
        node.setParent(fixture.root);
        fixture.select(fixture.selected, node);
        return node;
    }

    private static void localFormatting(NodeModel node, Color color, Dash dash, int horizontal, int vertical) {
        final EdgeModel edge = EdgeModel.createEdgeModel(node);
        edge.setColor(color);
        edge.setDash(dash);
        final LocationModel gaps = LocationModel.createLocationModel(node);
        gaps.setBaseHGap(pt(horizontal));
        gaps.setVGap(pt(vertical));
    }

    private static void assertOverridingValuesRemoved(NodeModel node, Dash dash, int verticalGap) {
        final EdgeModel edge = EdgeModel.getModel(node);
        assertThat(edge.getColor()).isNull();
        assertThat(edge.getDash()).isEqualTo(dash);
        final LocationModel gaps = LocationModel.getModel(node);
        assertThat(gaps.getBaseHGap()).isSameAs(LocationModel.DEFAULT_HGAP);
        assertThat(gaps.getVGap()).isEqualTo(pt(verticalGap));
    }

    private static Quantity<LengthUnit> pt(int value) {
        return new Quantity<>(value, LengthUnit.pt);
    }

    private static JButton findButton(Container container, String label) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton) {
                final JButton button = (JButton) component;
                if (button.getText().equals(label))
                    return button;
            }
            else if (component instanceof Container) {
                final JButton nested = findButton((Container) component, label);
                if (nested != null)
                    return nested;
            }
        }
        return null;
    }
}
