package org.freeplane.features.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.freeplane.core.io.ReadManager;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.MapWriter.Mode;
import org.freeplane.features.mode.Controller;
import org.freeplane.n3.nanoxml.XMLParseException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class EncryptionModelChildReadTest {
    private Controller previous;
    private MapModel map;
    private NodeModel parent;
    private MapReader reader;
    private MapController mapController;
    private EncryptionModel uut;

    @Before
    public void setUp() {
        previous = Controller.getCurrentController();
        Controller controller = mock(Controller.class);
        ResourceController resources = mock(ResourceController.class);
        when(controller.getResourceController()).thenReturn(resources);
        when(resources.getProperty("load_folding")).thenReturn("always_unfold_all_after_load");
        Controller.setCurrentController(controller);
        map = new MapModel((source, target, withChildren) -> null, null, null);
        parent = new NodeModel("parent", map);
        map.setRoot(parent);
        ReadManager readManager = new ReadManager();
        readManager.addAttributeHandler(NodeBuilder.XML_NODE, "TEXT",
                (element, value) -> ((NodeModel) element).setUserObject(value));
        reader = new MapReader(readManager);
        mapController = mock(MapController.class);
        uut = new EncryptionModel(parent, "encrypted content");
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previous);
    }

    @Test
    public void doesNotInsertEarlierChildrenWhenLaterNodeCannotBeRead() throws Exception {
        List<NodeModel> parsed = new ArrayList<>();
        MapReader failingReader = mock(MapReader.class);
        IOException secondFailure = new IOException("Cannot read second child");
        when(failingReader.createNodeTreeFromXml(eq(map), any(Reader.class), eq(Mode.FILE)))
                .thenAnswer(call -> {
                    NodeModel first = reader.createNodeTreeFromXml(map, call.getArgument(1), Mode.FILE);
                    parsed.add(first);
                    return first;
                }).thenThrow(secondFailure);
        when(mapController.getMapReader()).thenReturn(failingReader);

        Optional<Exception> failure = uut.restoreChildren(mapController,
                new String[] {"<node TEXT=\"first\"/>", "<node TEXT=\"second\"/>"});

        assertThat(parsed).extracting(NodeModel::getText).containsExactly("first");
        assertThat(failure.orElse(null)).isSameAs(secondFailure);
        assertThat(uut.getEncryptedContent()).isEqualTo("encrypted content");
        assertThat(parent.getChildren()).isEmpty();
        verify(mapController, never()).insertNodeIntoWithoutUndo(any(NodeModel.class), any(NodeModel.class), anyInt());
    }

    @Test
    public void doesNotInsertEarlierChildrenWhenLaterFragmentIsMalformed() {
        NodeModel existingChild = new NodeModel("existing child", map);
        parent.insert(existingChild);
        when(mapController.getMapReader()).thenReturn(reader);

        Optional<Exception> failure = uut.restoreChildren(mapController,
                new String[] {"<node TEXT=\"first\"/>", "<node><child></node>"});

        assertThat(failure.orElse(null)).isInstanceOf(XMLParseException.class)
                .hasMessageContaining("Closing tag does not match opening tag");
        assertThat(uut.getEncryptedContent()).isEqualTo("encrypted content");
        assertThat(parent.getChildren()).containsExactly(existingChild);
        verify(mapController, never()).insertNodeIntoWithoutUndo(any(NodeModel.class), any(NodeModel.class), anyInt());
    }
}
