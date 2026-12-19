package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.util.function.Predicate;

import javax.swing.JComboBox;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.resources.TranslatedObject;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.filter.condition.ASelectableCondition;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.styles.AutomaticLayout;
import org.freeplane.features.styles.AutomaticLayoutController;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleFactory;
import org.freeplane.features.styles.mindmapmode.AssignStyleAction;
import org.freeplane.features.styles.mindmapmode.MUIFactory;
import org.junit.Test;

public class AssignStyleActionTest {
    @Test
    public void assigningThroughTheStyleMenuClearsOnlyDefinedEdgeValues() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle colorStyle = fixture.addStyle("Edge color");
            EdgeModel.createEdgeModel(fixture.definition(colorStyle)).setColor(Color.BLUE);
            final IStyle lineTypeStyle = fixture.addStyle("Edge line type");
            EdgeModel.createEdgeModel(fixture.definition(lineTypeStyle)).setDash(Dash.DASHES);
            final EdgeModel local = EdgeModel.createEdgeModel(fixture.selected);
            local.setColor(Color.RED);
            local.setDash(Dash.CLOSE_DOTS);

            assign(colorStyle);
            final EdgeModel remaining = EdgeModel.getModel(fixture.selected);
            assertThat(remaining).isNotNull();
            assertThat(remaining.getColor()).isNull();
            assertThat(remaining.getDash()).isEqualTo(Dash.CLOSE_DOTS);

            remaining.setColor(Color.GREEN);
            assign(lineTypeStyle);
            assertThat(EdgeModel.getModel(fixture.selected).getDash()).isNull();
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.GREEN);
        }
    }

    @Test
    public void assigningThroughTheStyleMenuClearsEachDefinedChildGap() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle horizontal = fixture.addStyle("Horizontal child gap");
            LocationModel.createLocationModel(fixture.definition(horizontal)).setBaseHGap(pt(20));
            final IStyle vertical = fixture.addStyle("Vertical child gap");
            LocationModel.createLocationModel(fixture.definition(vertical)).setVGap(pt(25));
            final LocationModel local = LocationModel.createLocationModel(fixture.selected);
            final Quantity<LengthUnit> horizontalGap = pt(31);
            final Quantity<LengthUnit> verticalGap = pt(42);
            local.setBaseHGap(horizontalGap);
            local.setVGap(verticalGap);

            assign(horizontal);
            assertThat(local.getBaseHGap()).isSameAs(LocationModel.DEFAULT_HGAP);
            assertThat(local.getVGap()).isSameAs(verticalGap);

            local.setBaseHGap(horizontalGap);
            assign(vertical);
            assertThat(local.getVGap()).isSameAs(LocationModel.DEFAULT_VGAP);
            assertThat(local.getBaseHGap()).isSameAs(horizontalGap);
        }
    }

    @Test
    public void clearsOnlyPropertiesInEachNodesAssignedStyleChain() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final NodeModel first = fixture.selected;
            final NodeModel second = selectSecondNode(fixture);
            final IStyle warning = fixture.addStyle("Warning");
            final IStyle emphasis = fixture.addStyle("Emphasis");
            formatting(fixture.definition(warning)).setBackgroundColor(Color.RED);
            formatting(fixture.definition(emphasis)).setBold(true);
            addRule(fixture, warning, matching(node -> node == first), emphasis);
            formatting(fixture.addStyle(MapStyleModel.DEFAULT_STYLE)).setFontSize(10);

            final IStyle nodeStyle = fixture.addStyle("Node rule");
            formatting(fixture.definition(nodeStyle)).setItalic(true);
            final IStyle mapStyle = fixture.addStyle("Map rule");
            formatting(fixture.definition(mapStyle)).setUnderlined(true);
            fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(),
                true, null, mapStyle, false);
            final IStyle level = StyleFactory.create(TranslatedObject.format("AutomaticLayout.level,1"));
            formatting(fixture.addStyle(level)).setColor(Color.BLUE);
            new AutomaticLayoutController();
            fixture.root.addExtension(AutomaticLayout.ALL);
            for (NodeModel node : new NodeModel[] {first, second}) {
                fixture.logicalStyles.addConditionalStyle(ConditionalStyleModel.createConditionalStyleModel(node),
                    true, null, nodeStyle, false);
                final NodeStyleModel local = formatting(node);
                local.setBackgroundColor(Color.GREEN);
                local.setBold(true);
                local.setFontSize(20);
                local.setItalic(false);
                local.setUnderlined(false);
                local.setColor(Color.BLACK);
            }

            assign(warning);
            assertFormatting(first, warning, null, null);
            assertFormatting(second, warning, null, true);

            fixture.undo.undo();
            assertFormatting(first, null, Color.GREEN, true);
            assertFormatting(second, null, Color.GREEN, true);

            fixture.undo.redo();
            assertFormatting(first, warning, null, null);
            assertFormatting(second, warning, null, true);
        }
    }

    private static void assertFormatting(NodeModel node, IStyle style, Color background, Boolean bold) {
        assertThat(LogicalStyleModel.getStyle(node)).isEqualTo(style);
        assertThat(NodeStyleModel.getBackgroundColor(node)).isEqualTo(background);
        assertThat(NodeStyleModel.isBold(node)).isEqualTo(bold);
        assertThat(NodeStyleModel.getFontSize(node)).isEqualTo(20);
        assertThat(NodeStyleModel.isItalic(node)).isFalse();
        assertThat(NodeStyleModel.isUnderlined(node)).isFalse();
        assertThat(NodeStyleModel.getColor(node)).isEqualTo(Color.BLACK);
    }

    @Test
    public void resolvesNestedRulesBeforeClearingAnyLocalValue() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle warning = fixture.addStyle("Warning");
            final IStyle emphasis = fixture.addStyle("Emphasis");
            final IStyle textColor = fixture.addStyle("Text color");
            final IStyle italic = fixture.addStyle("Italic");
            formatting(fixture.definition(warning)).setBackgroundColor(Color.RED);
            formatting(fixture.definition(emphasis)).setBold(true);
            formatting(fixture.definition(textColor)).setColor(Color.BLUE);
            formatting(fixture.definition(italic)).setItalic(true);
            addRule(fixture, warning, null, emphasis);
            addRule(fixture, emphasis, matching(node -> warning.equals(LogicalStyleModel.getStyle(node))
                && Color.GREEN.equals(NodeStyleModel.getBackgroundColor(node))
                && Boolean.FALSE.equals(NodeStyleModel.isBold(node))), textColor);
            addRule(fixture, emphasis, matching(node -> NodeStyleModel.getBackgroundColor(node) == null), italic);
            final NodeStyleModel local = formatting(fixture.selected);
            local.setBackgroundColor(Color.GREEN);
            local.setBold(false);
            local.setColor(Color.BLACK);
            local.setItalic(false);

            assign(warning);

            assertThat(NodeStyleModel.getBackgroundColor(fixture.selected)).isNull();
            assertThat(NodeStyleModel.isBold(fixture.selected)).isNull();
            assertThat(NodeStyleModel.getColor(fixture.selected)).isNull();
            assertThat(NodeStyleModel.isItalic(fixture.selected)).isFalse();
        }
    }

    @Test
    public void reapplyingAStyleClearsOverridesDespiteACycle() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle assigned = fixture.addStyle("Assigned");
            final IStyle nested = fixture.addStyle("Nested");
            final IStyle shared = fixture.addStyle("Shared");
            final IStyle inactive = fixture.addStyle("Inactive");
            final IStyle skipped = fixture.addStyle("Skipped");
            formatting(fixture.definition(shared)).setBold(true);
            formatting(fixture.definition(inactive)).setItalic(true);
            formatting(fixture.definition(skipped)).setUnderlined(true);
            addRule(fixture, assigned, null, nested);
            addRule(fixture, assigned, null, shared);
            addRule(fixture, shared, null, assigned);
            final ConditionalStyleModel rules = ConditionalStyleModel.createConditionalStyleModel(fixture.definition(nested));
            fixture.logicalStyles.addConditionalStyle(rules, false, null, inactive, false);
            fixture.logicalStyles.addConditionalStyle(rules, true, null, shared, true);
            fixture.logicalStyles.addConditionalStyle(rules, true, null, skipped, false);
            LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);
            final NodeStyleModel local = formatting(fixture.selected);
            local.setBold(false);
            local.setItalic(false);
            local.setUnderlined(false);

            assign(assigned);

            assertThat(NodeStyleModel.isBold(fixture.selected)).isNull();
            assertThat(NodeStyleModel.isItalic(fixture.selected)).isFalse();
            assertThat(NodeStyleModel.isUnderlined(fixture.selected)).isFalse();
            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(assigned);
            assertThat(NodeStyleModel.isBold(fixture.selected)).isFalse();
        }
    }

    @Test
    public void explicitlyAssigningDefaultClearsItsLocalOverrides() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            formatting(fixture.addStyle(MapStyleModel.DEFAULT_STYLE)).setFontSize(10);
            formatting(fixture.selected).setFontSize(24);
            formatting(fixture.selected).setColor(Color.GREEN);

            assign(MapStyleModel.DEFAULT_STYLE);

            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(MapStyleModel.DEFAULT_STYLE);
            assertThat(NodeStyleModel.getFontSize(fixture.selected)).isNull();
            assertThat(NodeStyleModel.getColor(fixture.selected)).isEqualTo(Color.GREEN);
        }
    }

    @Test
    public void aMatchingRuleCanIncludeDefaultInTheAssignedStyleChain() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final NodeModel second = selectSecondNode(fixture);
            final IStyle assigned = fixture.addStyle("Assigned");
            formatting(fixture.addStyle(MapStyleModel.DEFAULT_STYLE)).setFontSize(10);
            addRule(fixture, assigned, matching(node -> node == second), MapStyleModel.DEFAULT_STYLE);
            formatting(fixture.selected).setFontSize(24);
            formatting(second).setFontSize(30);

            assign(assigned);

            assertThat(NodeStyleModel.getFontSize(fixture.selected)).isEqualTo(24);
            assertThat(NodeStyleModel.getFontSize(second)).isNull();
        }
    }

    @Test
    public void toolbarSelectionClearsMatchingConditionalOverrides() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
            final IStyle warning = fixture.addStyle("Warning");
            final IStyle emphasis = fixture.addStyle("Emphasis");
            formatting(fixture.definition(emphasis)).setBold(true);
            addRule(fixture, warning, null, emphasis);
            formatting(fixture.selected).setBold(false);
            formatting(fixture.selected).setFontSize(20);

            SwingUtilities.invokeAndWait(() -> {
                final MUIFactory factory = new MUIFactory();
                factory.afterMapChange(null, fixture.map);
                final JComboBox<?> styles = (JComboBox<?>) factory.createStyleBox();
                styles.setSelectedItem(warning);
            });

            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(warning);
            assertThat(NodeStyleModel.isBold(fixture.selected)).isNull();
            assertThat(NodeStyleModel.getFontSize(fixture.selected)).isEqualTo(20);
        }
    }

    private static NodeModel selectSecondNode(StyleAssignmentTestFixture fixture) {
        final NodeModel second = new NodeModel(fixture.map);
        second.setParent(fixture.root);
        fixture.select(fixture.selected, second);
        return second;
    }

    private static NodeStyleModel formatting(NodeModel node) {
        return NodeStyleModel.createNodeStyleModel(node);
    }

    private static void addRule(StyleAssignmentTestFixture fixture, IStyle owner,
                                ASelectableCondition condition, IStyle style) {
        final ConditionalStyleModel rules = ConditionalStyleModel.createConditionalStyleModel(fixture.definition(owner));
        fixture.logicalStyles.addConditionalStyle(rules, true, condition, style, false);
    }

    private static ASelectableCondition matching(Predicate<NodeModel> predicate) {
        final ASelectableCondition condition = mock(ASelectableCondition.class);
        when(condition.checkNode(any(NodeModel.class))).thenAnswer(call -> predicate.test(call.getArgument(0)));
        return condition;
    }

    private static void assign(IStyle style) {
        final AssignStyleAction action = new AssignStyleAction(style);
        action.actionPerformed(new ActionEvent(action, ActionEvent.ACTION_PERFORMED, ""));
    }

    private static Quantity<LengthUnit> pt(int value) {
        return new Quantity<>(value, LengthUnit.pt);
    }

}
