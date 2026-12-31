package org.freeplane.core.undo;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;

import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;

public class SelectionActor implements IActor {
	private final String[] nodeIDs;
	final private MapModel map;
	static private WeakReference<SelectionActor> lastSelectionActor = null;

	static SelectionActor create(IMapSelection selection){
		final SelectionActor selectionActor = new SelectionActor(selection);
		if(lastSelectionActor == null || !selectionActor.equals(lastSelectionActor.get()))
			lastSelectionActor = new WeakReference<SelectionActor>(selectionActor);
		return lastSelectionActor.get();
	}

	private SelectionActor(IMapSelection selection) {
		super();
		map = selection.getSelected().getMap();
		final List<NodeModel> nodes = selection.getOrderedSelection();
		this.nodeIDs = new String[nodes.size()];
		int index = 0;
		for(NodeModel node : nodes)
			nodeIDs[index++] = node.createID();
	}



	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + map.hashCode();
		result = prime * result + Arrays.hashCode(nodeIDs);
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		SelectionActor other = (SelectionActor) obj;
		if (!map.equals(other.map))
			return false;
		if (!Arrays.equals(nodeIDs, other.nodeIDs))
			return false;
		return true;
	}

	@Override
	public void act() {
		restoreSelection();
	}

	private IMapSelection currentSelection() {
		final Controller controller = Controller.getCurrentController();
		if (map != controller.getMap())
			return null;
		IMapSelection selection = controller.getSelection();
		return selection != null && selection.getSelectionRoot() != null ? selection : null;
	}

	void prepareViewForSelection() {
		IMapSelection selection = currentSelection();
		if (selection == null || selection.getSelectionRoot() == map.getRootNode())
			return;
		jumpOutToIncludeSelection(selection, resolveSelection());
	}

	private void jumpOutToIncludeSelection(IMapSelection selection, NodeModel[] nodes) {
		NodeModel root = selection.getSelectionRoot();
		while (root != null && root != map.getRootNode() && hasTargetOutside(root, selection, nodes)) {
			Controller.getCurrentController().getMapViewManager().usePreviousViewRoot();
			NodeModel previousRoot = selection.getSelectionRoot();
			if (previousRoot == root)
				return;
			root = previousRoot;
		}
	}

	private boolean hasTargetOutside(NodeModel root, IMapSelection selection, NodeModel[] nodes) {
		for (NodeModel node : nodes) {
			if (node != null && node != root && !node.isDescendantOf(root) && node.isVisible(selection.getFilter()))
				return true;
		}
		return false;
	}

	private NodeModel[] resolveSelection() {
		NodeModel[] nodes = new NodeModel[nodeIDs.length];
		NodeModel root = map.getRootNode();
		for (int i = 0; i < nodeIDs.length; i++) {
			NodeModel node = map.getNodeForID(nodeIDs[i]);
			if (node != null && (node == root || node.isDescendantOf(root)))
				nodes[i] = node;
		}
		return nodes;
	}

	private void restoreSelection() {
		IMapSelection selection = currentSelection();
		if (selection == null)
			return;
		NodeModel[] nodes = resolveSelection();
		jumpOutToIncludeSelection(selection, nodes);
		if (!Arrays.asList(nodeIDs).equals(selection.getOrderedSelectionIds()))
			selection.replaceSelection(nodes);
	}

	@Override
	public String getDescription() {
		return "Restore selection";
	}

	@Override
	public void undo() {
		restoreSelection();
	}
}
