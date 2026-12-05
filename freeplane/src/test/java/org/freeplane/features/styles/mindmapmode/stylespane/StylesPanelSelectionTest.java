package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.choose;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.menuItem;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.swing.SwingUtilities;

import org.freeplane.core.resources.TranslatedObject;
import org.freeplane.features.filter.condition.ASelectableCondition;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.AutomaticLayout;
import org.freeplane.features.styles.AutomaticLayoutController;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;

public class StylesPanelSelectionTest {
    private static final String FIRST_STYLE = "styles_panel.select_first_style";
    private static final String INCLUDING_STYLE = "styles_panel.select_including_style";
    private StylePreviewTestFixture fixture;

    @Before
    public void setUp() {
        fixture = new StylePreviewTestFixture();
        fixture.root.insert(fixture.selected);
    }

    @After
    public void closeFixture() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            fixture.close();
        }
    }

    @Test
    public void selectsFirstStyleOrAnyStyleFromTheRowMenu() throws Exception {
        final IStyle target = fixture.addStyle("Target");
        final IStyle other = fixture.addStyle("Other");
        final IStyle automatic = StyleFactory.create(TranslatedObject.format("AutomaticLayout.level,1"));
        final IStyle defaultStyle = MapStyleModel.DEFAULT_STYLE;
        fixture.addStyle(automatic);
        fixture.addStyle(defaultStyle);
        new AutomaticLayoutController();
        fixture.root.addExtension(AutomaticLayout.ALL);
        final NodeModel explicit = fixture.selected;
        final NodeModel conditional = addChild(fixture.root);
        final NodeModel lowerPriority = addChild(fixture.root);
        final NodeModel automaticOnly = addChild(fixture.root);
        final NodeModel defaultOnly = addChild(automaticOnly);
        setExplicitStyle(explicit, target);
        setExplicitStyle(lowerPriority, other);
        final ASelectableCondition appliesToTwoNodes = mock(ASelectableCondition.class);
        when(appliesToTwoNodes.checkNode(conditional)).thenReturn(true);
        when(appliesToTwoNodes.checkNode(lowerPriority)).thenReturn(true);
        final ConditionalStyleModel rules = fixture.mapStyles.getConditionalStyleModel();
        fixture.logicalStyles.addConditionalStyle(rules, true, appliesToTwoNodes, target, false);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            menuItem(panel, target, FIRST_STYLE).doClick(0);
            menuItem(panel, target, INCLUDING_STYLE).doClick(0);
            menuItem(panel, automatic, FIRST_STYLE).doClick(0);
            menuItem(panel, automatic, INCLUDING_STYLE).doClick(0);
            menuItem(panel, defaultStyle, FIRST_STYLE).doClick(0);
            menuItem(panel, defaultStyle, INCLUDING_STYLE).doClick(0);

            final InOrder selections = inOrder(fixture.selection);
            selections.verify(fixture.selection).replaceSelection(new NodeModel[] {explicit, conditional});
            selections.verify(fixture.selection).replaceSelection(new NodeModel[] {explicit, conditional, lowerPriority});
            selections.verify(fixture.selection).replaceSelection(new NodeModel[] {automaticOnly});
            selections.verify(fixture.selection).replaceSelection(new NodeModel[] {explicit, conditional, lowerPriority, automaticOnly});
            selections.verify(fixture.selection).replaceSelection(new NodeModel[] {fixture.root, defaultOnly});
            selections.verify(fixture.selection).replaceSelection(
                new NodeModel[] {fixture.root, explicit, conditional, lowerPriority, automaticOnly, defaultOnly});
        });
    }

    @Test
    public void keepsSelectionWhenNoNodeUsesTheStyle() throws Exception {
        final IStyle unused = fixture.addStyle("Unused");
        final ASelectableCondition inapplicable = mock(ASelectableCondition.class);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, inapplicable, unused, false);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            menuItem(panel, unused, FIRST_STYLE).doClick(0);
            menuItem(panel, unused, INCLUDING_STYLE).doClick(0);

            verify(fixture.selection, never()).replaceSelection(any(NodeModel[].class));
            assertThat(fixture.selection.getSelected()).isSameAs(fixture.selected);
        });
    }

    @Test
    public void matchesTheMenuRowsStyleInsteadOfTheChosenStyle() throws Exception {
        final IStyle choice = fixture.addStyle("Button choice");
        final IStyle menuStyle = fixture.addStyle("Menu row");
        final NodeModel menuMatch = addChild(fixture.root);
        setExplicitStyle(fixture.selected, choice);
        setExplicitStyle(menuMatch, menuStyle);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = new StylesPanel(fixture.mode);
            choose(panel, choice);
            menuItem(panel, menuStyle, FIRST_STYLE).doClick(0);
            menuItem(panel, menuStyle, INCLUDING_STYLE).doClick(0);

            verify(fixture.selection, times(2)).replaceSelection(new NodeModel[] {menuMatch});
            assertThat(styleList(panel).getSelectedValue().style).isEqualTo(choice);
        });
    }

    private NodeModel addChild(NodeModel parent) {
        final NodeModel child = new NodeModel(fixture.map);
        parent.insert(child);
        return child;
    }

    private static void setExplicitStyle(NodeModel node, IStyle style) {
        LogicalStyleModel.createExtension(node).setStyle(style);
    }
}
