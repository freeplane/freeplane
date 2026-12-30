package org.freeplane.features.map.mindmapmode.clipboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.Reader;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.MapReader;
import org.freeplane.features.map.MapReader.NodeTreeCreator;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.map.clipboard.MapClipboardController;
import org.freeplane.features.map.clipboard.MindMapNodesSelection;
import org.freeplane.features.map.mindmapmode.FirstChildTestSupport;
import org.freeplane.features.ui.ViewController;
import org.junit.Before;
import org.junit.Test;

public class MMapClipboardControllerFirstChildTest extends FirstChildTestSupport {
	private final MindMapNodesSelection nodes =
			new MindMapNodesSelection("X" + MapClipboardController.NODESEPARATOR + "Y");
	private MMapClipboardController uut;

	@Before
	public void setUpNodeReader() throws Exception {
		MapReader mapReader = mock(MapReader.class);
		NodeTreeCreator nodeTreeCreator = mock(NodeTreeCreator.class);
		when(mapReader.nodeTreeCreator(any())).thenReturn(nodeTreeCreator);
		when(nodeTreeCreator.create(any(Reader.class))).thenAnswer(call ->
				mapFake.createNode(new BufferedReader(call.getArgument(0)).readLine()));
		doReturn(mapReader).when(mapController).getMapReader();
		doNothing().when(mapController).balanceFirstGroupNodes(any());
		doReturn(true).when(mapController).isWriteable(any());
		doReturn(false).when(mapController).isFolded(any());
		doAnswer(call -> {
			call.<NodeModel>getArgument(1).insert(call.getArgument(0), call.getArgument(2));
			return null;
		}).when(mapController).insertNode(any(), any(), anyInt());
		when(controller.getViewController()).thenReturn(mock(ViewController.class));
		when(controller.getResourceController()).thenReturn(mock(ResourceController.class));
		uut = mock(MMapClipboardController.class, CALLS_REAL_METHODS);
	}

	@Test
	public void pastesNodesAsFirstChildrenInOrder() throws Exception {
		doReturn(false).when(mapController).placesNewChildFirst(any());
		uut.pasteNodesAsFirstChildren(nodes, inbox, Side.BOTTOM_OR_RIGHT);
		assertThat(childrenOf(inbox)).containsExactly("X", "Y", "A", "B", "C");
	}

	@Test
	public void pastesNodesAsFirstChildrenInOrderIfNewNodesArePlacedFirst() throws Exception {
		doReturn(true).when(mapController).placesNewChildFirst(any());
		uut.pasteNodesAsFirstChildren(nodes, inbox, Side.BOTTOM_OR_RIGHT);
		assertThat(childrenOf(inbox)).containsExactly("X", "Y", "A", "B", "C");
	}

	@Test
	public void keepsPlacementOfPastedNodes() {
		doReturn(true).when(mapController).placesNewChildFirst(any());
		doReturn(0).when(mapController).findNewNodePosition(eq(inbox));
		uut.paste(nodes, inbox, Side.BOTTOM_OR_RIGHT);
		assertThat(childrenOf(inbox)).containsExactly("X", "Y", "A", "B", "C");
		doReturn(false).when(mapController).placesNewChildFirst(any());
		doReturn(5).when(mapController).findNewNodePosition(eq(inbox));
		uut.paste(new MindMapNodesSelection("Z"), inbox, Side.BOTTOM_OR_RIGHT);
		assertThat(childrenOf(inbox)).containsExactly("X", "Y", "A", "B", "C", "Z");
	}
}
