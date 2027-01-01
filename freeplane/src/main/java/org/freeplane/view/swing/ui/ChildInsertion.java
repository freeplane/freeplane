package org.freeplane.view.swing.ui;

import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.io.IOException;

import org.freeplane.features.map.MapController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.clipboard.MindMapNodesSelection;
import org.freeplane.features.map.mindmapmode.InsertionRelation;
import org.freeplane.features.map.mindmapmode.MMapController;
import org.freeplane.features.mode.Controller;

public enum ChildInsertion {
	FIRST(InsertionRelation.AS_FIRST_CHILD), LAST(InsertionRelation.AS_CHILD), NONE(InsertionRelation.AS_CHILD);

	private final InsertionRelation insertionRelation;

	ChildInsertion(InsertionRelation insertionRelation) {
		this.insertionRelation = insertionRelation;
	}

	public InsertionRelation insertionRelation() {
		return insertionRelation;
	}

	public static ChildInsertion of(Transferable transferable, NodeModel target, int dropAction, boolean isShiftPressed) {
		MapController mapController = Controller.getCurrentModeController().getMapController();
		if (!(mapController instanceof MMapController)
				|| !transferable.isDataFlavorSupported(MindMapNodesSelection.mindMapNodeObjectsFlavor)
				|| !NodeDropUtils.canAcceptNodeTransfer(transferable, target, dropAction))
			return NONE;
		try {
			return of(dropAction, NodeDropUtils.areFromSameMap(transferable, target), isShiftPressed,
					((MMapController) mapController).placesNewChildFirst(target));
		}
		catch (UnsupportedFlavorException | IOException e) {
			return NONE;
		}
	}

	static ChildInsertion of(int dropAction, boolean isInsideMap, boolean isShiftPressed, boolean placesNewChildFirst) {
		if (dropAction != DnDConstants.ACTION_MOVE && dropAction != DnDConstants.ACTION_COPY)
			return NONE;
		if (isShiftPressed)
			return FIRST;
		boolean isMoveInsideMap = dropAction == DnDConstants.ACTION_MOVE && isInsideMap;
		return !isMoveInsideMap && placesNewChildFirst ? FIRST : LAST;
	}
}
