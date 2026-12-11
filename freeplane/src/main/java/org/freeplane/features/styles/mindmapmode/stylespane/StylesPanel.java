package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.freeplane.features.styles.mindmapmode.stylespane.StyleRowLayout.scaled;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import javax.accessibility.AccessibleContext;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.Position;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.menu.EntryPopupMenuFactory;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.IMapChangeListener;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.INodeChangeListener;
import org.freeplane.features.map.INodeSelectionListener;
import org.freeplane.features.map.MapChangeEvent;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeChangeEvent;
import org.freeplane.features.map.NodeDeletionEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeMoveEvent;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.LogicalStyleKeys;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleAssignmentSource;
import org.freeplane.features.styles.StyleTranslatedObject;
import org.freeplane.features.styles.mindmapmode.AssignStyleAction;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationMenu;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.freeplane.features.styles.mindmapmode.stylespane.StyleRowLayout.Target;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.features.map.IMapSelectionListener;
import org.freeplane.main.mindmapmode.stylemode.EditStylesAction;

public class StylesPanel extends JPanel implements INodeSelectionListener, INodeChangeListener, IMapChangeListener,
        IMapSelectionListener {
	private static final long serialVersionUID = 1L;
	private static final String EDIT_ACTION = "EditStylesAction";
	private static final String MANAGE_STYLES_MENU = "menu_manageStyles";
	private static final int HEADER_PADDING = scaled(5);
	private static final int ASSIGNMENT_SOURCE_SIZE = scaled(14);
	private static final String ASSIGN_AND_REMOVE_ICON = "/images/stylePaneAssignAndRemove.svg"
	    + ResourceController.USE_ACCENT_COLOR_QUERY;

	private final ModeController modeController;
	private final DefaultListModel<StyleListItem> model = new DefaultListModel<>();
	private final StyleList list = new StyleList();
	private final StyleLookReader lookReader = new StyleLookReader();
	private final Map<StyleAssignmentSource, Map<Integer, Icon>> assignmentSourceIcons = new EnumMap<>(StyleAssignmentSource.class);
	private Map<IStyle, StyleAssignmentSource> assignmentSources = Collections.emptyMap();
	private Icon assignAndRemoveIcon;
	private int hoveredIndex = -1;
	private Target hoveredTarget;

	public StylesPanel(ModeController modeController) {
		super(new BorderLayout());
		this.modeController = modeController;
		list.setModel(model);
		LocalModificationTracker.addListener(() -> SwingUtilities.invokeLater(list::repaint));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new StyleRow());
		list.setFixedCellHeight(-1);
		list.setToolTipText("");
		final MouseAdapter mouseHandler = new MouseAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				updateHover(e.getPoint());
			}

			@Override
			public void mouseExited(MouseEvent e) {
				hoveredIndex = -1;
				hoveredTarget = null;
				list.repaint();
			}
		};
		list.addMouseListener(mouseHandler);
		list.addMouseMotionListener(mouseHandler);
		final JScrollPane scrollPane = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
		    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		UITools.setScrollbarIncrement(scrollPane);
		add(scrollPane, BorderLayout.CENTER);
		add(createManageButtonBar(), BorderLayout.NORTH);
		reloadStyles();
	}

	private JComponent createManageButtonBar() {
		final JButton styles = new JButton(TextUtils.removeMnemonic(TextUtils.getText(MANAGE_STYLES_MENU)) + "  \u25BE");
		styles.setFocusable(false);
		styles.addActionListener(e -> showManageMenu(styles));
		final JButton manage = new JButton(TextUtils.removeMnemonic(TextUtils.getText(EDIT_ACTION + ".text")));
		manage.setFocusable(false);
		manage.addActionListener(e -> editStyle(currentStyle()));
		final int buttonGap = scaled(4);
		final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, buttonGap, buttonGap));
		bar.add(styles);
		bar.add(manage);
		return bar;
	}

	private IStyle currentStyle() {
		final NodeModel node = selectedNode();
		return node == null ? null : LogicalStyleController.getController().getFirstStyle(node);
	}

	private void assignStyle(IStyle style, boolean removeOverridingLocalFormatting) {
		if (style == null || selectedNode() == null)
			return;
		final MLogicalStyleController controller = (MLogicalStyleController) modeController
		    .getExtension(LogicalStyleController.class);
		controller.assignStyle(style, removeOverridingLocalFormatting);
	}

	private void showManageMenu(JComponent invoker) {
		final Entry menuStructure = modeController.getUserInputListenerFactory().getGenericMenuStructure();
		final Entry manageStyles = menuStructure == null ? null
		        : EntryPopupMenuFactory.findByName(menuStructure, MANAGE_STYLES_MENU);
		if (manageStyles == null)
			return;
		final JPopupMenu menu = new EntryPopupMenuFactory().createPopupMenu(manageStyles);
		menu.show(invoker, 0, invoker.getHeight());
	}

	private void updateHover(Point point) {
		int index = list.locationToIndex(point);
		Target target = null;
		final Rectangle cell = index < 0 ? null : list.getCellBounds(index, index);
		if (cell != null && cell.contains(point) && model.get(index).isStyle())
			target = layoutFor(cell, model.get(index).style).targetAt(new Point(point.x - cell.x, point.y - cell.y));
		else
			index = -1;
		if (index != hoveredIndex || target != hoveredTarget) {
			hoveredIndex = index;
			hoveredTarget = target;
			list.repaint();
		}
	}

	private void handleMouse(MouseEvent e) {
		final Point point = e.getPoint();
		final int index = list.locationToIndex(point);
		if (index < 0)
			return;
		final Rectangle cell = list.getCellBounds(index, index);
		if (cell == null || !cell.contains(point))
			return;
		if (!model.get(index).isStyle())
			return;
		final IStyle style = model.get(index).style;
		if (e.isPopupTrigger()) {
			showMenu(style, point, false);
			return;
		}
		if (e.getID() != MouseEvent.MOUSE_PRESSED || !SwingUtilities.isLeftMouseButton(e))
			return;
		final StyleRowLayout layout = layoutFor(cell, style);
		final Point inCell = new Point(point.x - cell.x, point.y - cell.y);
		if (modificationsOf(style) > 0 && StyleModificationMarker.boundsIn(layout.style).contains(inCell)) {
			final Rectangle marker = StyleModificationMarker.boundsIn(layout.style);
			LocalModificationMenu.show(list, cell.x + marker.x, cell.y + marker.y + marker.height, selectedNode());
			return;
		}
		final Target target = layout.targetAt(inCell);
		if (target == Target.MENU) {
			final Rectangle arrow = layout.menu;
			showMenu(style, new Point(cell.x + arrow.x + arrow.width, cell.y + arrow.y + arrow.height), true);
		}
		else if (target == Target.STYLE || target == Target.ASSIGN_AND_REMOVE) {
			if (target == Target.ASSIGN_AND_REMOVE && selectedNode() == null)
				return;
			list.requestFocusInWindow();
			if (list.hasFocus())
				list.setFocusedIndex(index);
			assignStyle(style, target == Target.ASSIGN_AND_REMOVE);
		}
	}

	private void showMenu(IStyle style, Point location, boolean alignRightEdge) {
		final JPopupMenu menu = createStyleMenu(style);
		final int x = alignRightEdge ? Math.max(0, location.x - menu.getPreferredSize().width) : location.x;
		menu.show(list, x, location.y);
	}

	JPopupMenu createStyleMenu(IStyle style) {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		final NodeModel node = selection == null ? null : selection.getSelected();
		final JPopupMenu menu = new JPopupMenu();
		final JMenuItem apply = new JMenuItem(TextUtils.format("styles_panel.apply_style_named", style.toString()));
		apply.setEnabled(node != null);
		apply.addActionListener(e -> applyStyle(style));
		menu.add(apply);
		final JMenuItem applyAndReset = new JMenuItem(
		    TextUtils.format("styles_panel.apply_style_and_reset", style.toString()));
		applyAndReset.setEnabled(node != null);
		applyAndReset.addActionListener(e -> applyStyleAndRemoveLocalModifications(style));
		menu.add(applyAndReset);
		final JMenuItem selectFirst = new JMenuItem(TextUtils.format("styles_panel.select_first_style", style.toString()));
		selectFirst.setEnabled(node != null);
		selectFirst.addActionListener(e -> selectNodesMatching(candidate -> style.equals(
		    LogicalStyleController.getController().getFirstStyle(candidate))));
		menu.add(selectFirst);
		final JMenuItem selectIncluding = new JMenuItem(TextUtils.format("styles_panel.select_including_style", style.toString()));
		selectIncluding.setEnabled(node != null);
		selectIncluding.addActionListener(e -> selectNodesMatching(candidate -> LogicalStyleController.getController()
		    .getStyles(candidate, StyleOption.STYLES_ONLY).contains(style)));
		menu.add(selectIncluding);
		final JMenuItem updateTemplate = new JMenuItem(
		    TextUtils.format("styles_panel.update_template", style.toString()),
		    ResourceController.getResourceController().getIcon("/images/stylePaneUpdate.svg"));
		updateTemplate.setToolTipText(TextUtils.format("styles_panel.update_template.tooltip", style.toString()));
		updateTemplate.addActionListener(e -> updateAssociatedTemplateWithStyle(style));
		menu.add(updateTemplate);
		menu.addSeparator();
		final JMenuItem update = new JMenuItem(TextUtils.format("styles_panel.update_style", style.toString()),
		    ResourceController.getResourceController().getIcon("/images/stylePaneUpdate.svg"));
		update.setToolTipText(TextUtils.format("styles_panel.update_style.tooltip", style.toString()));
		update.setEnabled(node != null);
		update.addActionListener(e -> updateStyleFromSelectedNode(style, false));
		menu.add(update);
		final JMenuItem updateWithTemplate = new JMenuItem(
		    TextUtils.format("styles_panel.update_style_and_template", style.toString()),
		    ResourceController.getResourceController().getIcon("/images/stylePaneUpdate.svg"));
		updateWithTemplate.setToolTipText(TextUtils.format("styles_panel.update_style_and_template.tooltip", style.toString()));
		updateWithTemplate.setEnabled(node != null);
		updateWithTemplate.addActionListener(e -> updateStyleFromSelectedNode(style, true));
		menu.add(updateWithTemplate);
		final JMenuItem edit = new JMenuItem(TextUtils.getText("styles_panel.edit_style"),
		    ResourceController.getResourceController().getIcon("/images/stylePaneEdit.svg"));
		edit.addActionListener(e -> editStyle(style));
		menu.add(edit);
		return menu;
	}

	private void selectNodesMatching(Predicate<NodeModel> matches) {
		final MapModel map = Controller.getCurrentController().getMap();
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		if (map == null || selection == null)
			return;
		final List<NodeModel> nodes = StyleNodeCollector.nodesMatching(map.getRootNode(), matches);
		if (!nodes.isEmpty())
			selection.replaceSelection(nodes.toArray(new NodeModel[0]));
	}

	private StyleRowLayout layoutFor(Rectangle cell, IStyle style) {
		return new StyleRowLayout(cell.width, cell.height, acceleratorWidth(style));
	}

	private int acceleratorWidth(IStyle style) {
		final String text = acceleratorText(style);
		if (text.isEmpty())
			return 0;
		final FontMetrics metrics = list.getFontMetrics(acceleratorFont());
		return metrics.stringWidth(text);
	}

	private Font acceleratorFont() {
		return list.getFont().deriveFont(list.getFont().getSize2D() * 0.85f);
	}

	private String acceleratorText(IStyle style) {
		final ActionAcceleratorManager manager = ResourceController.getResourceController().getAcceleratorManager();
		final KeyStroke keyStroke = manager.getAccelerator(AssignStyleAction.actionKey(style));
		return keyStroke == null ? "" : UITools.keyStrokeToString(keyStroke);
	}

	private void applyStyle(IStyle style) {
		final MLogicalStyleController controller = (MLogicalStyleController) modeController
		    .getExtension(LogicalStyleController.class);
		controller.setStyle(style);
		Controller.getCurrentController().getMapViewManager().obtainFocusForSelected();
	}

	private void applyStyleAndRemoveLocalModifications(IStyle style) {
		final List<NodeModel> selectedNodes = modeController.getMapController().getSelectedNodes();
		applyStyle(style);
		final LayoutController layout = modeController.getExtension(LayoutController.class);
		for (NodeModel node : selectedNodes)
			layout.withNodeChangeEventOnLayoutChange(node,
			    () -> modeController.undoableRemoveExtensions(LogicalStyleKeys.NODE_STYLE, node, node));
	}

	private void editStyle(IStyle style) {
		final AFreeplaneAction action = modeController.getAction(EDIT_ACTION);
		if (style == null)
			action.actionPerformed(null);
		else if (action instanceof EditStylesAction)
			((EditStylesAction) action).edit(style);
	}

	private void updateStyleFromSelectedNode(IStyle style, boolean alsoUpdateAssociatedTemplate) {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		final NodeModel node = selection == null ? null : selection.getSelected();
		if (node == null)
			return;
		final String messageKey = alsoUpdateAssociatedTemplate ? "styles_panel.confirm_update_template"
		        : "styles_panel.confirm_update";
		String message = TextUtils.format(messageKey, style.toString(), node.toString());
		if (style.equals(LogicalStyleController.getController().getFirstStyle(node)))
			message += "\n\n" + TextUtils.getText("styles_panel.confirm_clear_local_formatting");
		final int answer = JOptionPane.showConfirmDialog(UITools.getCurrentFrame(), message,
		    TextUtils.getText("styles_panel.update_title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
		if (answer == JOptionPane.YES_OPTION)
			MapStyle.getController().redefineStyle(node, style, alsoUpdateAssociatedTemplate);
	}

	private void updateAssociatedTemplateWithStyle(IStyle style) {
		final MapModel map = Controller.getCurrentController().getMap();
		if (map == null)
			return;
		final String message = TextUtils.format("styles_panel.confirm_update_template_only", style.toString());
		final int answer = JOptionPane.showConfirmDialog(UITools.getCurrentFrame(), message,
		    TextUtils.getText("styles_panel.update_title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
		if (answer == JOptionPane.YES_OPTION)
			MapStyle.getController().copyStyleToAssociatedTemplate(map, style);
	}

	private void reloadStyles() {
		final MapModel map = Controller.getCurrentController().getMap();
		final MapStyleModel mapStyles = map == null ? null : MapStyleModel.getExtension(map);
		final MapModel styleMap = mapStyles == null ? null : mapStyles.getStyleMap();
		final IStyle focusedStyle = styleAt(list.focusedIndex);
		model.clear();
		if (styleMap != null) {
			final int userCount = mapStyles.getStyleNodeGroup(styleMap, MapStyleModel.STYLES_USER_DEFINED).getChildCount();
			final int levelCount = mapStyles.getStyleNodeGroup(styleMap, MapStyleModel.STYLES_AUTOMATIC_LAYOUT).getChildCount();
			for (final StyleListItem item : StyleSections.items(mapStyles.getNodeStyles(), userCount, levelCount,
			    TextUtils.getText(MapStyleModel.STYLES_PREDEFINED), TextUtils.getText(MapStyleModel.STYLES_USER_DEFINED),
			    TextUtils.getText(MapStyleModel.STYLES_AUTOMATIC_LAYOUT)))
				model.addElement(item);
		}
		synchronizeCurrentStyle();
		if (list.hasFocus()) {
			final int focusedIndex = styleIndex(focusedStyle);
			if (focusedIndex >= 0)
				list.setFocusedIndex(focusedIndex);
			else
				list.focusCurrentStyle();
		}
		list.revalidate();
		list.repaint();
		SwingUtilities.invokeLater(this::scrollToCurrentStyle);
	}

	private NodeModel selectedNode() {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		return selection == null ? null : selection.getSelected();
	}

	private int modificationsOf(IStyle style) {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		final NodeModel node = selection == null ? null : selection.getSelected();
		if (node == null || !style.equals(LogicalStyleController.getController().getFirstStyle(node)))
			return 0;
		return LocalModificationTracker.countFor(node);
	}

	private void synchronizeCurrentStyle() {
		final NodeModel node = selectedNode();
		final int index;
		if (node == null) {
			assignmentSources = Collections.emptyMap();
			index = -1;
		}
		else {
			final LogicalStyleController styles = LogicalStyleController.getController();
			assignmentSources = styles.getAssignmentSources(node);
			index = styleIndex(styles.getFirstStyle(node));
		}
		if (index < 0)
			list.clearSelection();
		else if (index != list.getSelectedIndex())
			list.setSelectedIndex(index);
	}

	private int styleIndex(IStyle style) {
		if (style != null) {
			for (int index = 0; index < model.size(); index++) {
				if (style.equals(model.get(index).style))
					return index;
			}
		}
		return -1;
	}

	private IStyle styleAt(int index) {
		return index >= 0 && index < model.size() ? model.get(index).style : null;
	}

	private void refreshLooks() {
		synchronizeCurrentStyle();
		list.setCellRenderer(new StyleRow());
		list.revalidate();
		list.repaint();
		SwingUtilities.invokeLater(this::scrollToCurrentStyle);
	}

	private void scrollToCurrentStyle() {
		if (!list.hasFocus())
			list.ensureIndexIsVisible(list.getSelectedIndex());
	}

	@Override
	public void onSelect(NodeModel node) {
		refreshLooks();
	}

	@Override
	public void onDeselect(NodeModel node) {
		SwingUtilities.invokeLater(this::refreshLooks);
	}

	@Override
	public void nodeChanged(NodeChangeEvent event) {
		refreshLooks();
	}

	@Override
	public void mapChanged(MapChangeEvent event) {
		if (MapStyle.MAP_STYLES.equals(event.getProperty()))
			SwingUtilities.invokeLater(this::reloadStyles);
		else
			refreshAfterMapChange(event.getMap());
	}

	@Override
	public void onNodeMoved(NodeMoveEvent event) {
		refreshAfterMapChange(event.child.getMap());
	}

	@Override
	public void onNodeInserted(NodeModel parent, NodeModel child, int newIndex) {
		refreshAfterMapChange(parent.getMap());
	}

	@Override
	public void onNodeDeleted(NodeDeletionEvent event) {
		refreshAfterMapChange(event.parent.getMap());
	}

	private void refreshAfterMapChange(MapModel map) {
		if (map == Controller.getCurrentController().getMap())
			SwingUtilities.invokeLater(this::refreshLooks);
	}

	@Override
	public void afterMapChange(MapModel oldMap, MapModel newMap) {
		reloadStyles();
	}

	private class StyleList extends JList<StyleListItem> {
		private static final long serialVersionUID = 1L;
		private int focusedIndex = -1;

		StyleList() {
			addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent event) {
					focusCurrentStyle();
				}

				@Override
				public void focusLost(FocusEvent event) {
					setFocusedIndex(-1);
				}
			});
			registerKeyboardAction(event -> moveFocus(-1), KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), WHEN_FOCUSED);
			registerKeyboardAction(event -> moveFocus(1), KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), WHEN_FOCUSED);
			registerKeyboardAction(event -> assignStyle(styleAt(focusedIndex), false),
			    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), WHEN_FOCUSED);
			registerKeyboardAction(event -> assignStyle(styleAt(focusedIndex), true),
			    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), WHEN_FOCUSED);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			// Default list navigation changes selection, which belongs to the primary node's current style.
			getInputMap(WHEN_FOCUSED).setParent(null);
		}

		@Override
		public int getNextMatch(String prefix, int startIndex, Position.Bias bias) {
			return -1; // Do not let the list UI's type-ahead change selection either.
		}

		private void focusCurrentStyle() {
			final int currentIndex = getSelectedIndex();
			setFocusedIndex(currentIndex >= 0 ? currentIndex : nextStyleIndex(0, 1));
		}

		private void moveFocus(int direction) {
			if (focusedIndex < 0)
				return;
			final int index = nextStyleIndex(focusedIndex + direction, direction);
			if (index >= 0)
				setFocusedIndex(index);
		}

		private int nextStyleIndex(int startIndex, int direction) {
			for (int index = startIndex; index >= 0 && index < model.size(); index += direction) {
				if (styleAt(index) != null)
					return index;
			}
			return -1;
		}

		private void setFocusedIndex(int index) {
			focusedIndex = index;
			if (index >= 0)
				ensureIndexIsVisible(index);
			repaint();
		}

		@Override
		protected void processMouseMotionEvent(MouseEvent event) {
			if (event.getID() != MouseEvent.MOUSE_DRAGGED)
				super.processMouseMotionEvent(event);
		}

		@Override
		protected void processMouseEvent(MouseEvent event) {
			final int id = event.getID();
			if ((id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED)
			        && (event.isPopupTrigger() || SwingUtilities.isLeftMouseButton(event))) {
				handleMouse(event);
				return;
			}
			super.processMouseEvent(event);
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			final int index = locationToIndex(event.getPoint());
			final Rectangle cell = index < 0 ? null : getCellBounds(index, index);
			if (cell == null || !cell.contains(event.getPoint()) || !model.get(index).isStyle())
				return null;
			final Point inCell = new Point(event.getX() - cell.x, event.getY() - cell.y);
			final StyleRowLayout rowLayout = layoutFor(cell, model.get(index).style);
			final Target target = rowLayout.targetAt(inCell);
			if (target == Target.MENU)
				return TextUtils.getText("styles_panel.menu");
			if (target == Target.ASSIGN_AND_REMOVE)
				return TextUtils.getText("styles_panel.assign_and_remove_overriding_local_formatting");
			final int modifications = modificationsOf(model.get(index).style);
			if (modifications > 0 && StyleModificationMarker.boundsIn(rowLayout.style).contains(inCell))
				return LocalModificationMenu.hintedTooltipFor(modifications);
			return null;
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(scaled(200), scaled(400));
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}
	}

	private static String assignmentSourceText(StyleAssignmentSource source) {
		switch (source) {
			case EXPLICIT: return "styles_panel.current_style_explicit";
			case NODE_CONDITIONAL: return "actual_node_styles";
			case MAP_CONDITIONAL: return "actual_map_styles";
			case AUTOMATIC_LEVEL: return "automatic_layout";
			default: throw new AssertionError(source);
		}
	}

	private Icon assignmentSourceIcon(StyleAssignmentSource source, int size) {
		return assignmentSourceIcons.computeIfAbsent(source, key -> new HashMap<>()).computeIfAbsent(size, height -> {
			final String resource;
			switch (source) {
				case EXPLICIT: resource = "styleAssignmentExplicit.svg"; break;
				case NODE_CONDITIONAL: resource = "styleAssignmentNodeConditional.svg"; break;
				case MAP_CONDITIONAL: resource = "styleAssignmentMapConditional.svg"; break;
				case AUTOMATIC_LEVEL: resource = "styleAssignmentLevel.svg"; break;
				default: throw new AssertionError(source);
			}
			return FreeplaneIconFactory.createSVGIcon(ResourceController.getResourceController()
			    .getResource("/images/" + resource), height);
		});
	}

	private class StyleRow extends JComponent implements ListCellRenderer<StyleListItem> {
		private static final long serialVersionUID = 1L;
		private Color currentFrameColor;
		private String header;
		private boolean blank;
		private IStyle style;
		private StyleLook look;
		private boolean current;
		private boolean focused;
		private boolean canAssign;
		private StyleAssignmentSource assignmentSource;
		private int modifications;
		private Target hovered;

		@Override
		public Component getListCellRendererComponent(JList<? extends StyleListItem> list, StyleListItem value, int index,
		                                              boolean isSelected, boolean cellHasFocus) {
			header = value.isHeader() ? value.header : null;
			blank = value.isBlank();
			style = value.style;
			look = null;
			final NodeModel node = selectedNode();
			canAssign = node != null;
			current = style != null && canAssign && isSelected;
			focused = style != null && index == StylesPanel.this.list.focusedIndex;
			assignmentSource = null;
			modifications = 0;
			hovered = null;
			if (style != null) {
				look = lookReader.readPreview(Controller.getCurrentController().getMap(), style, node);
				if (canAssign)
					assignmentSource = assignmentSources.get(style);
				if (current)
					modifications = LocalModificationTracker.countFor(node);
				hovered = index == hoveredIndex ? hoveredTarget : null;
			}
			getAccessibleContext().setAccessibleName(style == null ? header
			    : style + (assignmentSource == null ? "" : " — " + TextUtils.getText(assignmentSourceText(assignmentSource))));
			return this;
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null)
				accessibleContext = new AccessibleJComponent() {};
			return accessibleContext;
		}

		@Override
		public Dimension getPreferredSize() {
			final FontMetrics metrics = getFontMetrics(styleFont());
			if (blank)
				return new Dimension(scaled(100), metrics.getHeight());
			if (header != null)
				return new Dimension(scaled(100), metrics.getHeight() + 2 * HEADER_PADDING + scaled(2));
			// Only the current row previously had a text label, and never for an automatic level.
			final boolean hadSourceText = current && assignmentSource != null
			    && assignmentSource != StyleAssignmentSource.AUTOMATIC_LEVEL;
			final int textHeight = hadSourceText ? Math.max(metrics.getHeight(), getFontMetrics(list.getFont()).getHeight())
			    : metrics.getHeight();
			return new Dimension(scaled(100), Math.max(StyleRowLayout.MENU_SIZE, textHeight + scaled(6))
			    + StyleRowLayout.ROW_VERTICAL_PADDING);
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			final Graphics2D g = (Graphics2D) graphics.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g.setColor(current ? list.getSelectionBackground() : list.getBackground());
				g.fillRect(0, 0, getWidth(), getHeight());
				if (blank)
					return;
				if (header != null) {
					paintHeader(g);
					return;
				}
				final StyleRowLayout layout = new StyleRowLayout(getWidth(), getHeight(), acceleratorWidth(style));
				paintCurrentMarker(g);
				paintStyle(g, layout);
				paintModificationMarker(g, layout.style);
				paintAccelerator(g, layout.accelerator);
				paintAssignAndRemove(g, layout.assignAndRemove);
				paintMenuArrow(g, layout.menu, hovered == Target.MENU);
				if (focused)
					paintFocus(g);
			}
			finally {
				g.dispose();
			}
		}

		private void paintHeader(Graphics2D g) {
			g.setFont(list.getFont().deriveFont(Font.BOLD));
			g.setColor(list.getForeground());
			final FontMetrics metrics = g.getFontMetrics();
			final int baseline = HEADER_PADDING + metrics.getAscent();
			g.drawString(header, StyleRowLayout.PADDING, baseline);
			final int ruleStart = StyleRowLayout.PADDING + metrics.stringWidth(header) + scaled(8);
			final int ruleY = HEADER_PADDING + metrics.getAscent() / 2;
			g.setStroke(new BasicStroke(UITools.FONT_SCALE_FACTOR));
			g.drawLine(ruleStart, ruleY, getWidth() - StyleRowLayout.PADDING, ruleY);
		}

		private void paintCurrentMarker(Graphics2D g) {
			if (!current)
				return;
			if (currentFrameColor == null)
				currentFrameColor = FreeplaneIconFactory.resolveSVGAccentColor(new Color(0x0071bc));
			g.setColor(currentFrameColor);
			g.setStroke(new BasicStroke(3f * UITools.FONT_SCALE_FACTOR));
			paintRowRectangle(g, scaled(2));
		}

		private Font styleFont() {
			return look == null ? list.getFont() : UITools.scale(look.font);
		}

		private void paintStyle(Graphics2D g, StyleRowLayout layout) {
			final Rectangle bounds = layout.style;
			if (look != null) {
				StyleEdgePainter.paint(g, look.edge, look.shape, layout.edge.x, layout.edge.width, 0, getHeight(), bounds.y,
				    bounds.height, StyleLookPainter.paintedBorderWidth(look, UITools.FONT_SCALE_FACTOR));
				StyleLookPainter.paintBackground(g, look, bounds.x, bounds.y, bounds.width, bounds.height, UITools.FONT_SCALE_FACTOR);
			}
			g.setFont(styleFont());
			g.setColor(look != null && look.foreground != null ? look.foreground : list.getForeground());
			final FontMetrics metrics = g.getFontMetrics();
			final int textX = bounds.x + (look == null ? StyleRowLayout.ROW_INSET
			    : StyleLookPainter.textInset(look.shape, bounds.height, UITools.FONT_SCALE_FACTOR));
			final int textY = bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent();
			final Shape clip = g.getClip();
			final Rectangle icon = assignmentSource == null || look == null ? null : assignmentSourceBounds(bounds);
			final int textRight = icon != null ? icon.x - StyleRowLayout.PADDING
			    : bounds.x + bounds.width - (modifications == 0 ? 0 : StyleModificationMarker.SIZE);
			g.clipRect(bounds.x, bounds.y, Math.max(0, textRight - bounds.x), bounds.height);
			g.drawString(style.toString(), textX, textY);
			g.setClip(clip);
			if (icon != null)
				assignmentSourceIcon(assignmentSource, icon.height).paintIcon(this, g, icon.x, icon.y);
		}

		private Rectangle assignmentSourceBounds(Rectangle bounds) {
			final int border = (int) Math.ceil(StyleLookPainter.paintedBorderWidth(look, UITools.FONT_SCALE_FACTOR));
			// Leave room for the antialiased edge of the stroke at the top and left.
			final int width = bounds.width - 2 * border - 2;
			final int height = bounds.height - 2 * border - 2;
			final Shape interior = StyleLookPainter.shapeIn(look.shape, bounds.x + border + 1, bounds.y + border + 1,
			    width, height);
			final int right = modifications == 0 ? bounds.x + bounds.width - border - 1
			    : Math.min(bounds.x + bounds.width - border - 1, StyleModificationMarker.boundsIn(bounds).x);
			for (int size = Math.min(ASSIGNMENT_SOURCE_SIZE, Math.min(width, height)); size > 0; size--) {
				final int y = bounds.y + (bounds.height - size) / 2;
				final int rightmost = right - size;
				final int center = bounds.x + (bounds.width - size) / 2;
				for (int x = rightmost; x >= Math.min(center, rightmost); x--)
					if (interior.contains(x, y, size, size))
						return new Rectangle(x, y, size, size);
			}
			return null;
		}

		private void paintModificationMarker(Graphics2D g, Rectangle styleBounds) {
			if (modifications <= 0)
				return;
			StyleModificationMarker.paint(g, StyleModificationMarker.boundsIn(styleBounds), modifications, list.getFont(), list);
		}

		private void paintAccelerator(Graphics2D g, Rectangle bounds) {
			final String text = acceleratorText(style);
			if (text.isEmpty())
				return;
			g.setFont(acceleratorFont());
			g.setColor(current ? list.getSelectionForeground() : UIManager.getColor("Label.disabledForeground"));
			final FontMetrics metrics = g.getFontMetrics();
			g.drawString(text, bounds.x, bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent());
		}

		private void paintAssignAndRemove(Graphics2D g, Rectangle bounds) {
			if (assignAndRemoveIcon == null) {
				assignAndRemoveIcon = FreeplaneIconFactory.createSVGIcon(ResourceController.getResourceController()
				    .getIconResource(ASSIGN_AND_REMOVE_ICON), StyleRowLayout.ASSIGN_AND_REMOVE_ICON_SIZE);
			}
			if (canAssign && hovered == Target.ASSIGN_AND_REMOVE)
				paintControlHover(g, bounds);
			final Graphics2D iconGraphics = (Graphics2D) g.create();
			try {
				if (!canAssign)
					iconGraphics.setComposite(AlphaComposite.SrcOver.derive(0.4f));
				assignAndRemoveIcon.paintIcon(this, iconGraphics, bounds.x + (bounds.width - assignAndRemoveIcon.getIconWidth()) / 2,
				    bounds.y + (bounds.height - assignAndRemoveIcon.getIconHeight()) / 2);
			}
			finally {
				iconGraphics.dispose();
			}
		}

		private void paintMenuArrow(Graphics2D g, Rectangle bounds, boolean hover) {
			if (hover)
				paintControlHover(g, bounds);
			final int centerX = bounds.x + bounds.width / 2;
			final int centerY = bounds.y + bounds.height / 2;
			g.setColor(current ? list.getSelectionForeground() : list.getForeground());
			final int halfWidth = scaled(4);
			g.fillPolygon(new int[] { centerX - halfWidth, centerX + halfWidth, centerX },
			    new int[] { centerY - scaled(2), centerY - scaled(2), centerY + scaled(3) }, 3);
		}

		private void paintControlHover(Graphics2D g, Rectangle bounds) {
			g.setColor(new Color(128, 128, 128, 60));
			final int arc = scaled(6);
			g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, arc, arc);
		}

		private void paintFocus(Graphics2D g) {
			g.setColor(current ? list.getSelectionForeground() : list.getForeground());
			final float scale = UITools.FONT_SCALE_FACTOR;
			g.setStroke(new BasicStroke(scale, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
			    new float[] {2f * scale, 2f * scale}, 0f));
			paintRowRectangle(g, scaled(5));
		}

		private void paintRowRectangle(Graphics2D g, int inset) {
			g.drawRect(inset, inset, getWidth() - 2 * inset - 1, getHeight() - 2 * inset - 1);
		}
	}
}
