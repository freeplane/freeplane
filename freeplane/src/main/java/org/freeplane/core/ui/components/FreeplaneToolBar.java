/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2008 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  this file is modified by Dimitry Polivaev in 2008.
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.core.ui.components;

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;

import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.menubuilders.menu.JButtonWithDropdownMenu;
import org.freeplane.core.ui.menubuilders.menu.UnitGridBagLayout;
import org.freeplane.core.ui.svgicons.DisabledButtonIcon;
import org.freeplane.core.util.Compat;

/**
 * @author Stefan Zechmeister
 */
public class FreeplaneToolBar extends JToolBar {
	public static final int FLOATING_HORIZONTAL = 2;
	protected static Insets nullInsets = new Insets(0, 0, 0, 0);

	private static final GridBagConstraints separatorConstraints = new GridBagConstraints();

	static {
		separatorConstraints.gridy = 0;
		separatorConstraints.fill = GridBagConstraints.VERTICAL;
		separatorConstraints.gridheight = GridBagConstraints.REMAINDER;
	}

	/**
	 *
	 */
	private static final long serialVersionUID = 1L;
	private boolean disablesFocus;
	private boolean reducesButtonSize;

	public FreeplaneToolBar(int orientation) {
		this(null, orientation);
	}

	public FreeplaneToolBar(final String name, final int orientation) {
		super(name, orientation == FLOATING_HORIZONTAL ? HORIZONTAL : orientation);
		this.disablesFocus = true;
		this.reducesButtonSize = true;
		this.setMargin(FreeplaneToolBar.nullInsets);
		setFloatable(false);
		setRollover(true);
		if(orientation == SwingConstants.HORIZONTAL) {
			GridBagLayout gridBagLayout = new UnitGridBagLayout();
			super.setLayout(gridBagLayout);
			setBorder(BorderFactory.createEmptyBorder());
		} else if(orientation == FLOATING_HORIZONTAL)
			super.setLayout(ToolbarLayout.floatingHorizontal());
		else if(orientation == SwingConstants.VERTICAL)
			super.setLayout(ToolbarLayout.vertical());
		else
			throw new IllegalArgumentException();
		addHierarchyBoundsListener(new HierarchyBoundsListener() {
			@Override
			public void ancestorResized(final HierarchyEvent e) {
				revalidate();
				repaint();
			}

			@Override
			public void ancestorMoved(final HierarchyEvent e) {
			}
		});
	}

	public boolean disablesFocus() {
		return disablesFocus;
	}
	public void setDisablesFocus(boolean disablesFocus) {
		this.disablesFocus = disablesFocus;
	}

	public void setReducesButtonSize(boolean reducesButtonSize) {
		this.reducesButtonSize = reducesButtonSize;
	}

	@Override
    public void setLayout(LayoutManager mgr) {
    }



	@Override
	public Component add(final Component comp) {
		super.add(comp);
		configureComponent(comp);
		return comp;
	}

	@Override
	public Component add(final Component comp, final int index) {
		super.add(comp, index);
		configureComponent(comp);
		return comp;
	}

	@Override
	public void add(final Component comp, final Object constraints) {
		super.add(comp, constraints);
		configureComponent(comp);
	}

	@Override
	public void add(final Component comp, final Object constraints, final int index) {
		super.add(comp, constraints, index);
		configureComponent(comp);
	}

	@Override
	public Component add(final String name, final Component comp) {
		super.add(name, comp);
		configureComponent(comp);
		return comp;
	}



	@Override
	public void addSeparator() {
		if(getOrientation() == SwingConstants.VERTICAL) {
			super.addSeparator();
		}
		else {
			JToolBar.Separator s = new JToolBar.Separator();
			add(s, separatorConstraints);
		}
	}



	protected void configureComponent(final Component comp) {
		if (!(comp instanceof AbstractButton)) {
			return;
		}
		final AbstractButton abstractButton = (AbstractButton) comp;
		configureToolbarButton(abstractButton);
	}



	public static AbstractButton createButton(AFreeplaneAction action) {
		AbstractButton button = action.isSelectable() ? new JAutoToggleButton(action) : new JButton(action);
		DisabledButtonIcon.install(button);
		return button;
	}

	private void configureToolbarButton(AbstractButton abstractButton) {
		if(reducesButtonSize) {
			configureToolbarButtonText(abstractButton);
			configureToolbarButtonSize(abstractButton);
		}

		if(disablesFocus) {
            abstractButton.setRequestFocusEnabled(false);
            abstractButton.setFocusable(false);
        }
	}

	private void configureToolbarButtonText(final AbstractButton abstractButton) {
		if (null != abstractButton.getIcon() && ! (abstractButton instanceof JButtonWithDropdownMenu)) {
			final String text = abstractButton.getText();
			final String toolTipText = abstractButton.getToolTipText();
			if (text != null) {
				if (toolTipText == null) {
					abstractButton.setToolTipText(text);
				}
				abstractButton.setText(null);
			}
		}
	}

	private void configureToolbarButtonSize(final AbstractButton abstractButton) {
		if (Compat.isMacOsX()) {
			abstractButton.putClientProperty("JButton.buttonType", "segmentedGradient");
			abstractButton.putClientProperty("JButton.segmentPosition", "middle");
			abstractButton.setFocusPainted(false);
		}
		abstractButton.setMargin(FreeplaneToolBar.nullInsets);
	}
}
