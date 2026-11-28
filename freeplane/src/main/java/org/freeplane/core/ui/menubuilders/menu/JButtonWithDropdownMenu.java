package org.freeplane.core.ui.menubuilders.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.JAutoCheckBoxMenuItem;

public class JButtonWithDropdownMenu extends JButton {
	private static final long serialVersionUID = 1L;
	private JPopupMenu menu;
	private final Function<Action, KeyStroke> acceleratorOf;
	private final List<JMenuItem> actionItems = new ArrayList<>();

	public JButtonWithDropdownMenu(String text, Icon icon) {
		this(text, icon, action -> null);
	}

	public JButtonWithDropdownMenu(String text, Icon icon, Function<Action, KeyStroke> acceleratorOf) {
		super(text, icon);
		this.acceleratorOf = acceleratorOf;
		menu = new JPopupMenu();
		setHorizontalAlignment(SwingConstants.CENTER);
		addActionListener(e -> showMenu());
	}

	private void showMenu() {
		for (final JMenuItem item : actionItems)
			item.setAccelerator(acceleratorOf.apply(item.getAction()));
		menu.show(this, 0, getHeight());
	}

	public void addMenuSeparator() {
		menu.addSeparator();
	}

	public JMenuItem addMenuAction(Action a) {
		final JMenuItem item = a instanceof AFreeplaneAction && ((AFreeplaneAction) a).isSelectable()
		        ? menu.add(new JAutoCheckBoxMenuItem((AFreeplaneAction) a))
		        : menu.add(a);
		actionItems.add(item);
		return item;
	}

}
