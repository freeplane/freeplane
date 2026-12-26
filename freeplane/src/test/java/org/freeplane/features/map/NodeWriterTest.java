package org.freeplane.features.map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Locale;

import org.freeplane.core.io.ITreeWriter;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.link.LinkBuilder;
import org.freeplane.features.map.MapWriter.Hint;
import org.freeplane.features.map.MapWriter.Mode;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.map.clipboard.MapClipboardController.CopiedNodeSet;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class NodeWriterTest {
    private Locale defaultLocale;

    @Before
    public void useTurkishLocale() {
        defaultLocale = Locale.getDefault();
        Locale.setDefault(new Locale("tr"));
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    public void writesPositionInTurkishLocale() {
        ResourceController resourceController = mock(ResourceController.class);
        when(resourceController.getProperty(anyString())).thenReturn("");
        ITreeWriter writer = mock(ITreeWriter.class);
        when(writer.getHint(Hint.MODE)).thenReturn(Mode.FILE);
        MapFake map = new MapFake();
        NodeModel node = map.addNode("node");
        node.setID("ID_1");
        node.setSide(Side.BOTTOM_OR_RIGHT);

        try (MockedStatic<ResourceController> resources = mockStatic(ResourceController.class)) {
            resources.when(ResourceController::getResourceController).thenReturn(resourceController);
            new NodeWriter(mock(MapController.class), mock(LinkBuilder.class), "node", true, CopiedNodeSet.ALL_NODES)
                .writeAttributes(writer, node, "node");
        }

        verify(writer).addAttribute("POSITION", "bottom_or_right");
    }
}
