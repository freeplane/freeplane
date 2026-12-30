package org.freeplane.features.map.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;

import java.util.Arrays;
import java.util.Collections;

import org.freeplane.features.map.NodeModel;
import org.junit.Test;

public class MMapControllerFirstChildTest extends FirstChildTestSupport {
	@Test
	public void movesNodesBeforeFirstChildInOrder() {
		NodeModel x = mapFake.addNode("X");
		NodeModel y = mapFake.addNode("Y");
		mapController.moveNodes(Arrays.asList(x, y), inbox, InsertionRelation.AS_FIRST_CHILD);
		assertThat(childrenOf(inbox)).containsExactly("X", "Y", "A", "B", "C");
	}

	@Test
	public void movesLastChildToTopOfItsParent() {
		mapController.moveNodes(Collections.singletonList(inbox.getChildAt(2)), inbox, InsertionRelation.AS_FIRST_CHILD);
		assertThat(childrenOf(inbox)).containsExactly("C", "A", "B");
	}

	@Test
	public void keepsAppendingAsChild() {
		NodeModel x = mapFake.addNode("X");
		mapController.moveNodes(Collections.singletonList(x), inbox, InsertionRelation.AS_CHILD);
		assertThat(childrenOf(inbox)).containsExactly("A", "B", "C", "X");
	}

	@Test
	public void insertsNodeBeforeFirstChild() {
		NodeModel x = mapFake.createNode("X");
		doNothing().when(mapController).insertNode(any(), any(), anyInt());
		mapController.insertNode(x, inbox, InsertionRelation.AS_FIRST_CHILD);
		verify(mapController).insertNode(x, inbox, 0);
	}
}
