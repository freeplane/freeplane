/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2020 Felix Natter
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
package org.freeplane.features.commandsearch;

import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;

import javax.swing.DefaultComboBoxModel;

import org.freeplane.core.resources.components.PreferencesNavigator;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.UITools;

public class CommandSearchAction extends AFreeplaneAction {
    private static final long serialVersionUID = 1L;
    public static final String KEY = "CommandSearchAction";
    private CommandSearchDialog commandSearchDialog;
    private CommandSearchDialog preferencesSearchDialog;
    private DefaultComboBoxModel<String> sharedSearchHistory;

    @SuppressWarnings("serial")
	public CommandSearchAction()
    {
        super(KEY);
        sharedSearchHistory = new DefaultComboBoxModel<String>() {
        	private boolean removalInProgress = false;
			@Override
			public void removeElementAt(int index) {
				boolean removalInProgress = this.removalInProgress;
				this.removalInProgress = true;
				try {
					super.removeElementAt(index);
				}
				finally {
					this.removalInProgress = removalInProgress;
				}
			}
			@Override
			public void setSelectedItem(Object anObject) {
				if(! removalInProgress)
					super.setSelectedItem(anObject);
			}

        };
    }

    @Override
    public void actionPerformed(final ActionEvent e)
    {
        if(commandSearchDialog == null)
            createDialog();
        else
            commandSearchDialog.toFront();
    }

    public void showForPreferences(Window owner, PreferencesNavigator preferencesNavigator) {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(preferencesNavigator);
        if (preferencesSearchDialog != null) {
            if (preferencesSearchDialog.isDisplayable() && preferencesSearchDialog.getOwner() == owner) {
                preferencesSearchDialog.toFront();
                return;
            }
            preferencesSearchDialog.dispose();
        }
        final CommandSearchDialog dialog = new CommandSearchDialog(owner, sharedSearchHistory, preferencesNavigator);
        preferencesSearchDialog = dialog;
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (preferencesSearchDialog == dialog) {
                    preferencesSearchDialog = null;
                }
            }
        });
    }

    private void createDialog() {
        commandSearchDialog = new CommandSearchDialog(UITools.getCurrentFrame(), sharedSearchHistory);
        commandSearchDialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                commandSearchDialog = null;
            }
        });

    }
}
