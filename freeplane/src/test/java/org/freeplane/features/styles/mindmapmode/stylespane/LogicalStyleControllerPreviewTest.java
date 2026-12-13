package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.LogicalStyleModel;
import org.junit.Test;

public class LogicalStyleControllerPreviewTest {
    @Test
    public void usesThePreviewOrderOnlyForPreviewReadsOfTheSelectedNode() {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            final IStyle assigned = fixture.addStyle("Assigned");
            final IStyle previewed = fixture.addStyle("Previewed");
            final IStyle ancestorStyle = fixture.addStyle("Ancestor style");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);
            LogicalStyleModel.createExtension(fixture.root).setStyle(ancestorStyle);

            fixture.logicalStyles.withStylesForPreview(fixture.selected, previewed, () -> {
                assertThat(fixture.logicalStyles.getStyles(fixture.selected, StyleOption.FOR_PREVIEW))
                    .startsWith(previewed).doesNotContain(assigned);
                assertThat(fixture.logicalStyles.getStyles(fixture.selected, StyleOption.STYLES_ONLY))
                    .startsWith(assigned).doesNotContain(previewed);
                assertThat(fixture.logicalStyles.getStyles(fixture.root, StyleOption.FOR_PREVIEW))
                    .contains(ancestorStyle).doesNotContain(previewed);
                return null;
            });
        }
    }

    @Test
    public void clearsThePreviewOrderWhenTheReadFails() {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            final IStyle assigned = fixture.addStyle("Assigned");
            final IStyle first = fixture.addStyle("First preview");
            final IStyle second = fixture.addStyle("Second preview");
            LogicalStyleModel.createExtension(fixture.selected).setStyle(assigned);

            assertThatThrownBy(() -> fixture.logicalStyles.withStylesForPreview(fixture.selected, first, () -> {
                throw new IllegalStateException("preview read failed");
            })).isInstanceOf(IllegalStateException.class).hasMessage("preview read failed");

            assertThat(fixture.logicalStyles.getStyles(fixture.selected, StyleOption.FOR_PREVIEW))
                .contains(assigned).doesNotContain(first);
            assertThat(fixture.logicalStyles.withStylesForPreview(fixture.selected, second,
                () -> fixture.logicalStyles.getStyles(fixture.selected, StyleOption.FOR_PREVIEW)))
                .startsWith(second).doesNotContain(first, assigned);
        }
    }
}
