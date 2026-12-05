package org.freeplane.features.styles.mindmapmode.stylespane;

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
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import java.util.List;
import java.util.function.Predicate;

import javax.accessibility.AccessibleContext;
import javax.swing.DefaultListModel;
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

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.menu.EntryPopupMenuFactory;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.IMapChangeListener;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.INodeChangeListener;
import org.freeplane.features.map.INodeSelectionListener;
import org.freeplane.features.map.MapChangeEvent;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeChangeEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.LogicalStyleKeys;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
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

	private final ModeController modeController;
	private final DefaultListModel<StyleListItem> model = new DefaultListModel<>();
	private final JList<StyleListItem> list = new StyleList();
	private final StyleLookReader lookReader = new StyleLookReader();
	private final JButton assign = new JButton(TextUtils.getText("styles_panel.assign"));
	private final JButton assignAndRemove = new JButton("<html><div style='width:110px;text-align:center'>"
	    + HtmlUtils.toHTMLEscapedText(TextUtils.getText("styles_panel.assign_and_remove_overriding_local_formatting"))
	    + "</div></html>");
	private NodeModel primaryNode;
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
		list.addListSelectionListener(event -> updateAssignmentButtons());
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
		final JPanel controls = new JPanel(new BorderLayout());
		controls.add(createManageButtonBar(), BorderLayout.NORTH);
		controls.add(createAssignmentButtons(), BorderLayout.CENTER);
		add(controls, BorderLayout.NORTH);
		reloadStyles();
	}

	private JComponent createManageButtonBar() {
		final JButton styles = new JButton(TextUtils.removeMnemonic(TextUtils.getText(MANAGE_STYLES_MENU)) + "  \u25BE");
		styles.setFocusable(false);
		styles.addActionListener(e -> showManageMenu(styles));
		final JButton manage = new JButton(TextUtils.removeMnemonic(TextUtils.getText(EDIT_ACTION + ".text")));
		manage.setFocusable(false);
		manage.addActionListener(e -> editStyle(null));
		final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
		bar.add(styles);
		bar.add(manage);
		return bar;
	}

	private JComponent createAssignmentButtons() {
		final JPanel buttons = new JPanel(new GridLayout(0, 1));
		buttons.add(assign);
		buttons.add(assignAndRemove);
		assign.addActionListener(event -> assignChosenStyle(false));
		assignAndRemove.addActionListener(event -> assignChosenStyle(true));
		updateAssignmentButtons();
		return buttons;
	}

	private IStyle chosenStyle() {
		final StyleListItem item = list.getSelectedValue();
		return item == null ? null : item.style;
	}

	private void updateAssignmentButtons() {
		final boolean enabled = selectedNode() != null && chosenStyle() != null;
		assign.setEnabled(enabled);
		assignAndRemove.setEnabled(enabled);
	}

	private void assignChosenStyle(boolean removeOverridingLocalFormatting) {
		final IStyle chosen = chosenStyle();
		if (chosen == null || selectedNode() == null)
			return;
		final MLogicalStyleController controller = (MLogicalStyleController) modeController
		    .getExtension(LogicalStyleController.class);
		controller.assignStyle(chosen, removeOverridingLocalFormatting);
		Controller.getCurrentController().getMapViewManager().obtainFocusForSelected();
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
		if (layout.targetAt(inCell) == Target.MENU) {
			final Rectangle arrow = layout.menu;
			showMenu(style, new Point(cell.x + arrow.x + arrow.width, cell.y + arrow.y + arrow.height), true);
		}
		else {
			list.requestFocusInWindow();
			list.setSelectedIndex(index);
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
		if (map != null && styleMap == null)
			return;
		final IStyle choice = chosenStyle();
		model.clear();
		if (styleMap != null) {
			final int userCount = mapStyles.getStyleNodeGroup(styleMap, MapStyleModel.STYLES_USER_DEFINED).getChildCount();
			final int levelCount = mapStyles.getStyleNodeGroup(styleMap, MapStyleModel.STYLES_AUTOMATIC_LAYOUT).getChildCount();
			for (final StyleListItem item : StyleSections.items(mapStyles.getNodeStyles(), userCount, levelCount,
			    TextUtils.getText(MapStyleModel.STYLES_PREDEFINED), TextUtils.getText(MapStyleModel.STYLES_USER_DEFINED),
			    TextUtils.getText(MapStyleModel.STYLES_AUTOMATIC_LAYOUT)))
				model.addElement(item);
		}
		if (primaryNode != selectedNode())
			synchronizeChoice();
		else
			chooseStyle(choice);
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

	private void synchronizeChoice() {
		final NodeModel node = selectedNode();
		if (node != primaryNode) {
			primaryNode = node;
			chooseStyle(node == null ? null : LogicalStyleController.getController().getFirstStyle(node));
		}
		updateAssignmentButtons();
	}

	private void chooseStyle(IStyle style) {
		if (style != null) {
			for (int index = 0; index < model.size(); index++) {
				if (style.equals(model.get(index).style)) {
					list.setSelectedIndex(index);
					return;
				}
			}
		}
		list.clearSelection();
	}

	private void refreshLooks() {
		list.setCellRenderer(new StyleRow());
		list.revalidate();
		list.repaint();
		SwingUtilities.invokeLater(this::scrollToCurrentStyle);
	}

	private void scrollToCurrentStyle() {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		final NodeModel node = selection == null ? null : selection.getSelected();
		if (node == null)
			return;
		final IStyle current = LogicalStyleController.getController().getFirstStyle(node);
		for (int index = 0; index < model.size(); index++) {
			final StyleListItem item = model.get(index);
			if (item.isStyle() && item.style.equals(current)) {
				list.ensureIndexIsVisible(index);
				return;
			}
		}
	}

	@Override
	public void onSelect(NodeModel node) {
		refreshSelection();
	}

	@Override
	public void onDeselect(NodeModel node) {
		SwingUtilities.invokeLater(this::refreshSelection);
	}

	private void refreshSelection() {
		synchronizeChoice();
		refreshLooks();
	}

	@Override
	public void nodeChanged(NodeChangeEvent event) {
		refreshLooks();
	}

	@Override
	public void mapChanged(MapChangeEvent event) {
		if (MapStyle.MAP_STYLES.equals(event.getProperty()))
			SwingUtilities.invokeLater(this::reloadStyles);
	}

	@Override
	public void afterMapChange(MapModel oldMap, MapModel newMap) {
		reloadStyles();
	}

	private class StyleList extends JList<StyleListItem> {
		private static final long serialVersionUID = 1L;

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
			if (rowLayout.targetAt(inCell) == Target.MENU)
				return TextUtils.getText("styles_panel.menu");
			final int modifications = modificationsOf(model.get(index).style);
			if (modifications > 0 && StyleModificationMarker.boundsIn(rowLayout.style).contains(inCell))
				return LocalModificationMenu.hintedTooltipFor(modifications);
			return null;
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(200, 400);
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}
	}

	private class StyleRow extends JComponent implements ListCellRenderer<StyleListItem> {
		private static final long serialVersionUID = 1L;
		private static final int HEADER_PADDING = 5;
		private Color currentFrameColor;
		private String header;
		private boolean blank;
		private IStyle style;
		private StyleLook look;
		private boolean current;
		private boolean chosen;
		private String assignmentSource;
		private int modifications;
		private Target hovered;

		@Override
		public Component getListCellRendererComponent(JList<? extends StyleListItem> list, StyleListItem value, int index,
		                                              boolean isSelected, boolean cellHasFocus) {
			header = value.isHeader() ? value.header : null;
			blank = value.isBlank();
			style = value.style;
			look = null;
			current = false;
			chosen = style != null && isSelected;
			assignmentSource = null;
			modifications = 0;
			hovered = null;
			if (style != null) {
				final NodeModel node = selectedNode();
				look = lookReader.readPreview(Controller.getCurrentController().getMap(), style, node);
				current = node != null && style.equals(LogicalStyleController.getController().getFirstStyle(node));
				if (current) {
					modifications = LocalModificationTracker.countFor(node);
					assignmentSource = assignmentSource(node);
				}
				hovered = index == hoveredIndex ? hoveredTarget : null;
			}
			getAccessibleContext().setAccessibleName(style == null ? header
			    : style + (assignmentSource == null ? "" : " — " + assignmentSource));
			return this;
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null)
				accessibleContext = new AccessibleJComponent() {};
			return accessibleContext;
		}

		private String assignmentSource(NodeModel node) {
			if (LogicalStyleModel.getStyle(node) != null)
				return TextUtils.getText("styles_panel.current_style_explicit");
			final LogicalStyleController controller = LogicalStyleController.getController();
			if (controller.getConditionalNodeStyles(node).contains(style)
			        || controller.getConditionalMapStyles(node).contains(style))
				return TextUtils.getText("styles_panel.current_style_conditional");
			return null;
		}

		@Override
		public Dimension getPreferredSize() {
			final FontMetrics metrics = getFontMetrics(styleFont());
			if (blank)
				return new Dimension(100, metrics.getHeight());
			if (header != null)
				return new Dimension(100, metrics.getHeight() + 2 * HEADER_PADDING + 2);
			final int textHeight = assignmentSource == null ? metrics.getHeight()
			    : Math.max(metrics.getHeight(), getFontMetrics(list.getFont()).getHeight());
			return new Dimension(100, Math.max(StyleRowLayout.MENU_SIZE, textHeight + 6) + StyleRowLayout.ROW_VERTICAL_PADDING);
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			final Graphics2D g = (Graphics2D) graphics.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g.setColor(chosen ? list.getSelectionBackground() : list.getBackground());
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
				paintMenuArrow(g, layout.menu, hovered == Target.MENU);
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
			final int ruleStart = StyleRowLayout.PADDING + metrics.stringWidth(header) + 8;
			final int ruleY = HEADER_PADDING + metrics.getAscent() / 2;
			g.drawLine(ruleStart, ruleY, getWidth() - StyleRowLayout.PADDING, ruleY);
		}

		private void paintCurrentMarker(Graphics2D g) {
			if (!current)
				return;
			if (currentFrameColor == null)
				currentFrameColor = FreeplaneIconFactory.resolveSVGAccentColor(new Color(0x0071bc));
			g.setColor(currentFrameColor);
			g.setStroke(new BasicStroke(3f));
			g.drawRect(2, 2, getWidth() - 5, getHeight() - 5);
		}

		private Font styleFont() {
			return look == null ? list.getFont() : look.font;
		}

		private void paintStyle(Graphics2D g, StyleRowLayout layout) {
			final Rectangle bounds = layout.style;
			if (look != null)
				StyleEdgePainter.paint(g, look.edge, look.shape, layout.edge.x, layout.edge.width, 0, getHeight(), bounds.y,
				    bounds.height, StyleLookPainter.paintedBorderWidth(look));
			if (look != null)
				StyleLookPainter.paintBackground(g, look, bounds.x, bounds.y, bounds.width, bounds.height);
			g.setFont(styleFont());
			g.setColor(look != null && look.foreground != null ? look.foreground : list.getForeground());
			final FontMetrics metrics = g.getFontMetrics();
			final int textX = bounds.x + (look == null ? 8 : StyleLookPainter.textInset(look.shape, bounds.height));
			final int textY = bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent();
			final Shape clip = g.getClip();
			final int sourceWidth = assignmentSource == null ? 0
			    : getFontMetrics(list.getFont()).stringWidth(assignmentSource) + 2 * StyleRowLayout.PADDING;
			final int markerWidth = modifications == 0 ? 0 : StyleModificationMarker.boundsIn(bounds).width;
			g.clipRect(bounds.x, bounds.y, Math.max(0, bounds.width - sourceWidth - markerWidth), bounds.height);
			g.drawString(style.toString(), textX, textY);
			g.setClip(clip);
			if (assignmentSource != null) {
				g.clipRect(bounds.x, bounds.y, bounds.width, bounds.height);
				g.setFont(list.getFont());
				final FontMetrics labelMetrics = g.getFontMetrics();
				final int labelY = bounds.y + (bounds.height - labelMetrics.getHeight()) / 2 + labelMetrics.getAscent();
				final int labelX = bounds.x + bounds.width - sourceWidth - markerWidth + StyleRowLayout.PADDING;
				g.drawString(assignmentSource, labelX, labelY);
				g.setClip(clip);
			}
		}

		private void paintModificationMarker(Graphics2D g, Rectangle styleBounds) {
			if (modifications <= 0)
				return;
			StyleModificationMarker.paint(g, StyleModificationMarker.boundsIn(styleBounds), modifications, list.getFont());
		}

		private void paintAccelerator(Graphics2D g, Rectangle bounds) {
			final String text = acceleratorText(style);
			if (text.isEmpty())
				return;
			g.setFont(acceleratorFont());
			g.setColor(chosen ? list.getSelectionForeground() : UIManager.getColor("Label.disabledForeground"));
			final FontMetrics metrics = g.getFontMetrics();
			g.drawString(text, bounds.x, bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent());
		}

		private void paintMenuArrow(Graphics2D g, Rectangle bounds, boolean hover) {
			if (hover) {
				g.setColor(new Color(128, 128, 128, 60));
				g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);
			}
			final int centerX = bounds.x + bounds.width / 2;
			final int centerY = bounds.y + bounds.height / 2;
			g.setColor(chosen ? list.getSelectionForeground() : list.getForeground());
			g.fillPolygon(new int[] { centerX - 4, centerX + 4, centerX }, new int[] { centerY - 2, centerY - 2, centerY + 3 }, 3);
		}
	}
}
