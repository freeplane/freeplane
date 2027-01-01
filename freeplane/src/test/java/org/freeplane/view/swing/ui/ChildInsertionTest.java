package org.freeplane.view.swing.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.datatransfer.StringSelection;
import java.awt.dnd.DnDConstants;

import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.mindmapmode.InsertionRelation;
import org.freeplane.features.map.mindmapmode.MMapController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.junit.Test;
import org.mockito.Mockito;

public class ChildInsertionTest {
	@Test
	public void isLastForMoveInsideMap() {
		assertThat(ChildInsertion.of(DnDConstants.ACTION_MOVE, true, false, false)).isEqualTo(ChildInsertion.LAST);
		assertThat(ChildInsertion.of(DnDConstants.ACTION_MOVE, true, false, true)).isEqualTo(ChildInsertion.LAST);
	}

	@Test
	public void isFirstWithShift() {
		assertThat(ChildInsertion.of(DnDConstants.ACTION_MOVE, true, true, false)).isEqualTo(ChildInsertion.FIRST);
		assertThat(ChildInsertion.of(DnDConstants.ACTION_MOVE, false, true, false)).isEqualTo(ChildInsertion.FIRST);
		assertThat(ChildInsertion.of(DnDConstants.ACTION_COPY, true, true, false)).isEqualTo(ChildInsertion.FIRST);
	}

	@Test
	public void followsNewNodePlacementForCopy() {
		assertThat(ChildInsertion.of(DnDConstants.ACTION_COPY, true, false, false)).isEqualTo(ChildInsertion.LAST);
		assertThat(ChildInsertion.of(DnDConstants.ACTION_COPY, true, false, true)).isEqualTo(ChildInsertion.FIRST);
		assertThat(ChildInsertion.of(DnDConstants.ACTION_MOVE, false, false, true)).isEqualTo(ChildInsertion.FIRST);
	}

	@Test
	public void isNoneForLink() {
		assertThat(ChildInsertion.of(DnDConstants.ACTION_LINK, true, true, true)).isEqualTo(ChildInsertion.NONE);
	}

	@Test
	public void isNoneForOtherContent() {
		Controller previousController = Controller.getCurrentController();
		Controller controller = Mockito.mock(Controller.class);
		ModeController modeController = Mockito.mock(ModeController.class);
		Mockito.when(controller.getModeController()).thenReturn(modeController);
		Mockito.when(modeController.getMapController()).thenReturn(Mockito.mock(MMapController.class));
		Controller.setCurrentController(controller);
		try {
			assertThat(ChildInsertion.of(new StringSelection("text"), new MapFake().getRoot(),
					DnDConstants.ACTION_COPY, true)).isEqualTo(ChildInsertion.NONE);
		}
		finally {
			Controller.setCurrentController(previousController);
		}
	}

	@Test
	public void selectsInsertionRelation() {
		assertThat(ChildInsertion.FIRST.insertionRelation()).isEqualTo(InsertionRelation.AS_FIRST_CHILD);
		assertThat(ChildInsertion.LAST.insertionRelation()).isEqualTo(InsertionRelation.AS_CHILD);
		assertThat(ChildInsertion.NONE.insertionRelation()).isEqualTo(InsertionRelation.AS_CHILD);
	}
}
