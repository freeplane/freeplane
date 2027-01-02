package org.freeplane.features.map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.freeplane.core.io.ITreeWriter;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.link.LinkBuilder;
import org.freeplane.features.map.MapWriter.Hint;
import org.freeplane.features.map.MapWriter.Mode;
import org.freeplane.features.map.clipboard.MapClipboardController.CopiedNodeSet;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class NodeWriterFoldingTest {
    private final MapController mapController = mock(MapController.class);
    private final ITreeWriter writer = mock(ITreeWriter.class);
    private NodeModel node;

    @Before
    public void createNode() {
        node = new MapFake().addNode("node");
        node.setID("ID_1");
    }

    @Test
    public void copiesNodeUnfoldedOnlyOnCurrentViewAsUnfolded() {
        foldingIs(true, false);

        writeAttributes(Mode.CLIPBOARD);

        verify(writer, never()).addAttribute(eq("FOLDED"), anyString());
    }

    @Test
    public void copiesNodeFoldedOnlyOnCurrentViewAsFolded() {
        foldingIs(false, true);

        writeAttributes(Mode.CLIPBOARD);

        verify(writer).addAttribute("FOLDED", "true");
    }

    @Test
    public void savesFoldingOfMap() {
        foldingIs(true, false);

        writeAttributes(Mode.FILE);

        verify(writer).addAttribute("FOLDED", "true");
    }

    private void foldingIs(boolean foldedInMap, boolean foldedOnCurrentView) {
        when(mapController.isFolded(node)).thenReturn(foldedInMap);
        when(mapController.isFoldedOnCurrentView(node)).thenReturn(foldedOnCurrentView);
    }

    private void writeAttributes(Mode mode) {
        ResourceController resourceController = mock(ResourceController.class);
        when(resourceController.getProperty(anyString())).thenReturn("");
        when(resourceController.getProperty(NodeBuilder.RESOURCES_SAVE_FOLDING))
            .thenReturn(NodeBuilder.RESOURCES_ALWAYS_SAVE_FOLDING);
        when(writer.getHint(Hint.MODE)).thenReturn(mode);
        try (MockedStatic<ResourceController> resources = mockStatic(ResourceController.class)) {
            resources.when(ResourceController::getResourceController).thenReturn(resourceController);
            new NodeWriter(mapController, mock(LinkBuilder.class), "node", true, CopiedNodeSet.ALL_NODES)
                .writeAttributes(writer, node, "node");
        }
    }
}
