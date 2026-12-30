package org.freeplane.features.map.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.FreeNode;
import org.freeplane.features.ui.IMapViewManager;
import org.junit.Before;
import org.junit.Test;

public class ChangeNodeLevelControllerFirstChildTest extends FirstChildTestSupport {
	private NodeModel x;
	private ChangeNodeLevelController uut;

	@Before
	public void selectNodeBelowInbox() {
		x = mapFake.addNode("X");
		IMapSelection selection = mock(IMapSelection.class);
		when(controller.getSelection()).thenReturn(selection);
		when(controller.getMapViewManager()).thenReturn(mock(IMapViewManager.class));
		when(selection.getSelected()).thenReturn(x);
		when(selection.getSelection()).thenReturn(Collections.singleton(x));
		when(selection.getSortedSelection(anyBoolean())).thenReturn(Collections.singletonList(x));
		when(modeController.getExtension(FreeNode.class)).thenReturn(mock(FreeNode.class));
		doNothing().when(mapController).selectMultipleNodes(any(), any());
		uut = mock(ChangeNodeLevelController.class, CALLS_REAL_METHODS);
	}

	@Test
	public void movesNodeBeforeFirstChild() {
		uut.changeNodeLevelRights(mapFake.getRoot(), x, InsertionRelation.AS_FIRST_CHILD);
		assertThat(childrenOf(inbox)).containsExactly("X", "A", "B", "C");
	}

	@Test
	public void keepsAppendingAsChild() {
		uut.changeNodeLevelRights(mapFake.getRoot(), x, InsertionRelation.AS_CHILD);
		assertThat(childrenOf(inbox)).containsExactly("A", "B", "C", "X");
	}
}
