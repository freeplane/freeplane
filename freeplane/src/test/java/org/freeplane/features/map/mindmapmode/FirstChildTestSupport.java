package org.freeplane.features.map.mindmapmode;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.Collectors;

import org.freeplane.api.ChildNodesLayout;
import org.freeplane.core.undo.IActor;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.junit.After;
import org.junit.Before;

public class FirstChildTestSupport {
	protected MapFake mapFake;
	protected Controller controller;
	protected MModeController modeController;
	protected MMapController mapController;
	protected NodeModel inbox;
	private Controller previousController;

	@Before
	public void setUpMap() {
		previousController = Controller.getCurrentController();
		controller = mock(Controller.class);
		modeController = mock(MModeController.class);
		LayoutController layoutController = mock(LayoutController.class);
		mapController = mock(MMapController.class, call ->
				call.getMethod().getName().startsWith("fire") ? null : call.callRealMethod());
		when(controller.getModeController()).thenReturn(modeController);
		when(modeController.getController()).thenReturn(controller);
		when(modeController.getMapController()).thenReturn(mapController);
		when(modeController.getExtension(LayoutController.class)).thenReturn(layoutController);
		when(layoutController.getEffectiveChildNodesLayout(any())).thenReturn(ChildNodesLayout.AUTO);
		when(layoutController.sidesOf(any(), any())).thenReturn(LayoutController.RIGHT_SIDE);
		when(layoutController.suggestNewChildSide(any(), any())).thenReturn(Side.BOTTOM_OR_RIGHT);
		doReturn(modeController).when(mapController).getModeController();
		doNothing().when(mapController).mapSaved(any(), anyBoolean());
		doAnswer(call -> {
			call.<IActor>getArgument(0).act();
			return null;
		}).when(modeController).execute(any(), any());
		Controller.setCurrentController(controller);
		mapFake = new MapFake();
		inbox = mapFake.addNode("Inbox");
		inbox.insert(mapFake.createNode("A"));
		inbox.insert(mapFake.createNode("B"));
		inbox.insert(mapFake.createNode("C"));
		mapFake.attachNodes();
	}

	@After
	public void restoreController() {
		Controller.setCurrentController(previousController);
	}

	protected List<String> childrenOf(NodeModel node) {
		return node.getChildren().stream().map(NodeModel::getText).collect(Collectors.toList());
	}
}
