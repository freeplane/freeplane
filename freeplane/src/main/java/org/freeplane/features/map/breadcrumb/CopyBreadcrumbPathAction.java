package org.freeplane.features.map.breadcrumb;

import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.EnabledAction;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.clipboard.MapClipboardController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.text.TextController;

@EnabledAction(checkOnNodeChange = true)
public class CopyBreadcrumbPathAction extends AFreeplaneAction {
	public static final String KEY = "CopyBreadcrumbPathAction";
	private static final long serialVersionUID = 1L;

	public CopyBreadcrumbPathAction() {
		super(KEY);
	}

	@Override
	public void actionPerformed(final ActionEvent e) {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		if (selection == null || selection.size() != 1)
			return;
		final String path = BreadcrumbPathText.of(namesOf(selection.getSelected().getPathToRoot()));
		Controller.getCurrentModeController().getExtension(MapClipboardController.class)
			.setClipboardContents(new StringSelection(path));
		Controller.getCurrentController().getViewController().out(path);
	}

	@Override
	public void setEnabled() {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		setEnabled(selection != null && selection.size() == 1);
	}

	private List<String> namesOf(NodeModel[] nodes) {
		final TextController textController = TextController.getController();
		final List<String> names = new ArrayList<>(nodes.length);
		for (NodeModel node : nodes)
			names.add(textController.getPlainTransformedTextWithoutNodeNumber(node));
		return names;
	}
}
