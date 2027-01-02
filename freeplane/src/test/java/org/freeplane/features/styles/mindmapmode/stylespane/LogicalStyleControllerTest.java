package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.ConditionalStyleModel.createConditionalStyleModel;

import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleModel;
import org.junit.Test;

public class LogicalStyleControllerTest {
    @Test
    public void conditionalStyleListsKeepTheirOwnOrderWithoutDuplicates() {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            final LogicalStyleController styles = fixture.logicalStyles;
            final IStyle explicit = fixture.addStyle("Explicit");
            final IStyle nodeStyle = fixture.addStyle("Node rule");
            final IStyle mapStyle = fixture.addStyle("Map rule");
            final IStyle shared = fixture.addStyle("Shared");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(explicit);
            styles.addConditionalStyle(createConditionalStyleModel(fixture.selected), true, null, nodeStyle, false);
            final ConditionalStyleModel mapRules = fixture.mapStyles.getConditionalStyleModel();
            styles.addConditionalStyle(mapRules, true, null, mapStyle, false);
            styles.addConditionalStyle(mapRules, true, null, shared, false);
            for (IStyle style : new IStyle[] {explicit, nodeStyle, mapStyle}) {
                final ConditionalStyleModel rules = createConditionalStyleModel(fixture.definition(style));
                styles.addConditionalStyle(rules, true, null, shared, false);
            }

            assertThat(styles.getConditionalNodeStyles(fixture.selected)).containsExactly(shared, nodeStyle);
            assertThat(styles.getConditionalMapStyles(fixture.selected)).containsExactly(mapStyle, shared);
            assertThat(styles.getConditionalNodeStyles(fixture.selected)).containsExactly(shared, nodeStyle);
            assertThat(styles.getConditionalMapStyles(fixture.selected)).containsExactly(mapStyle, shared);
        }
    }
}
