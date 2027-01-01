package org.freeplane.plugin.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class FormulaCacheTest {
    private final MapModel map = new MapModel((source, targetMap, withChildren) -> null, null, null);
    private MockedStatic<Controller> controller;

    @Before
    public void enableCaching() {
        Controller currentController = mock(Controller.class);
        ResourceController resourceController = mock(ResourceController.class);
        when(currentController.getResourceController()).thenReturn(resourceController);
        when(resourceController.getBooleanProperty("formula_disable_caching")).thenReturn(false);
        controller = mockStatic(Controller.class);
        controller.when(Controller::getCurrentController).thenReturn(currentController);
    }

    @After
    public void closeControllerMock() {
        controller.close();
    }

    @Test
    public void reusesResultForSameNode() {
        NodeModel node = createNode();
        evaluate(node, "first");

        assertThat(evaluate(node, "second")).isEqualTo("first");
    }

    @Test
    public void evaluatesFormulaOfPastedNodeWithIdOfRemovedNode() {
        NodeModel removedNode = createNode();
        evaluate(removedNode, "removed");
        map.unregistryNodes(removedNode);
        NodeModel pastedNode = createNode();

        assertThat(evaluate(pastedNode, "pasted")).isEqualTo("pasted");
    }

    @Test
    public void doesNotReturnAccessedValuesOfRemovedNodeForPastedNode() {
        NodeModel removedNode = createNode();
        evaluate(removedNode, "removed");
        map.unregistryNodes(removedNode);
        NodeModel pastedNode = createNode();

        assertThat(FormulaCache.of(map).getAccessedValues(removedNode, "script")).isNotNull();
        assertThat(FormulaCache.of(map).getAccessedValues(pastedNode, "script")).isNull();
    }

    private NodeModel createNode() {
        NodeModel node = new NodeModel("node", map);
        node.setID("ID_1");
        return node;
    }

    private Object evaluate(NodeModel node, String result) {
        return FormulaCache.getOrThrowCachedResult(new ScriptContext(new NodeScript(node, "script")), () -> result);
    }
}
