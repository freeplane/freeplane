package org.freeplane.features.nodestyle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.nodestyle.NodeGeometryModel.AS_PARENT;
import static org.freeplane.features.nodestyle.NodeGeometryModel.DEFAULT_ROOT_OVAL;
import static org.freeplane.features.nodestyle.NodeGeometryModel.FORK;

import org.junit.Test;

public class NodeGeometryModelTest {
    @Test
    public void resolvesCombinedShapeFromFolding() {
        final NodeGeometryModel combined = DEFAULT_ROOT_OVAL.withShape(NodeStyleShape.combined).withUniform(true);

        assertThat(combined.resolveShape(true, () -> null)).isEqualTo(combined.withShape(NodeStyleShape.bubble));
        assertThat(combined.resolveShape(false, () -> null)).isSameAs(FORK);
    }

    @Test
    public void inheritsParentGeometryExceptForTheDefaultRootOval() {
        final NodeGeometryModel explicitOval = DEFAULT_ROOT_OVAL.withShape(NodeStyleShape.oval);
        final NodeGeometryModel rectangle = AS_PARENT.withShape(NodeStyleShape.rectangle);

        assertThat(AS_PARENT.resolveShape(false, () -> null)).isSameAs(DEFAULT_ROOT_OVAL);
        assertThat(AS_PARENT.resolveShape(false, () -> DEFAULT_ROOT_OVAL)).isSameAs(FORK);
        assertThat(AS_PARENT.resolveShape(false, () -> explicitOval)).isSameAs(explicitOval);
        assertThat(AS_PARENT.resolveShape(false, () -> rectangle)).isSameAs(rectangle);
    }

    @Test
    public void keepsExplicitShapesWithoutReadingTheParent() {
        final NodeGeometryModel rectangle = DEFAULT_ROOT_OVAL.withShape(NodeStyleShape.rectangle);

        assertThat(rectangle.resolveShape(true, () -> {
            throw new AssertionError("An explicit shape does not inherit parent geometry");
        })).isSameAs(rectangle);
    }
}
