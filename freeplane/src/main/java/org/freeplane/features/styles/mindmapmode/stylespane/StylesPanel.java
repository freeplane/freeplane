package org.freeplane.features.styles.mindmapmode.stylespane;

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
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.JViewport;
import javax.swing.text.Position;
import javax.swing.text.View;
import javax.swing.text.html.HTMLDocument;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.ResponsiveFlowLayout;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.SynchronousScaledEditorKit;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.menu.EntryPopupMenuFactory;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.core.ui.textchanger.TranslatedElementFactory;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.Hyperlink;
import org.freeplane.core.util.LogUtils;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.attribute.mindmapmode.MAttributeController;
import org.freeplane.features.icon.NamedIcon;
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
import org.freeplane.features.note.NoteModel;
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
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.features.text.TransformationException;
import org.freeplane.main.mindmapmode.stylemode.EditStylesAction;
import org.freeplane.view.swing.map.FreeplaneTooltip;
import org.freeplane.view.swing.map.NodeTooltipManager;

public class StylesPanel extends JPanel implements INodeSelectionListener, INodeChangeListener, IMapChangeListener,
        IMapSelectionListener {
	private static final long serialVersionUID = 1L;
	private static final String EDIT_ACTION = "EditStylesAction";
	private static final String FOLLOW_SELECTION = "styles.followSelection";
	private static final String MANAGE_STYLES_MENU = "menu_manageStyles";
	private static final String MINIMIZE_OTHER_STYLES = "minimizeOtherStylesWhenExpanding";
	private static final String ASSIGN_AND_REMOVE_ICON = "/images/stylePaneAssignAndRemove.svg"
	    + ResourceController.USE_ACCENT_COLOR_QUERY;

	private final ModeController modeController;
	private final DefaultListModel<StyleListItem> model = new DefaultListModel<>();
	private final StyleRowMetrics rowMetrics;
	private final UIScaler scaler;
	private final StyleLookReader lookReader;
	private final StyleLookPainter lookPainter;
	private final StyleEdgePainter edgePainter;
	private final StyleModificationMarker badge;
	private final int headerPadding;
	private final int currentFrameInset;
	private final float currentFrameWidth;
	private final int assignmentSourceSize;
	private final int contentIconSize;
	private final StyleList list;
	private final JScrollPane scrollPane;
	private final JToggleButton followSelection = new JToggleButton();
	private NodeModel primaryNode;
	private IStyle primaryStyle;
	private boolean followPending;
	private boolean isTabShowing;
	private int scrollOffsetBeforeHiding;
	private boolean needsReload = true;
	private boolean needsRefresh;
	private boolean needsMeasurement;
	private long previewGeneration;
	private final Set<NodeModel> expandedStyles = new HashSet<>();
	private final Map<String, Icon> contentIcons = new HashMap<>();
	private final Map<StyleAssignmentSource, Map<Integer, Icon>> assignmentSourceIcons = new EnumMap<>(StyleAssignmentSource.class);
	private Map<IStyle, StyleAssignmentSource> assignmentSources = Collections.emptyMap();
	private Icon assignAndRemoveIcon;
	private int hoveredIndex = -1;
	private Target hoveredTarget;

	public StylesPanel(ModeController modeController) {
		this(modeController, new StyleRowMetrics());
	}

	StylesPanel(ModeController modeController, UIScaler scaler) {
		this(modeController, new StyleRowMetrics(scaler));
	}

	private StylesPanel(ModeController modeController, StyleRowMetrics rowMetrics) {
		super(new BorderLayout());
		this.modeController = modeController;
		this.rowMetrics = rowMetrics;
		scaler = rowMetrics.scaler;
		lookReader = new StyleLookReader(rowMetrics);
		lookPainter = new StyleLookPainter(scaler);
		edgePainter = new StyleEdgePainter(scaler);
		badge = new StyleModificationMarker(scaler);
		headerPadding = scaler.scale(5);
		currentFrameInset = scaler.scale(2);
		currentFrameWidth = scaler.scale(3f);
		assignmentSourceSize = scaler.scale(14);
		contentIconSize = scaler.scale(14);
		list = new StyleList();
		list.setModel(model);
		LocalModificationTracker.addListener(() -> invokeLaterIfShowing(list::repaint));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new StyleRowRenderer(list.styleRowComponent));
		list.setFixedCellHeight(-1);
		useOnlyNodeTooltipManager();
		final MouseAdapter mouseHandler = new MouseAdapter() {
			@Override
			public void mouseEntered(MouseEvent e) {
				updateHover(e.getPoint());
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				updateHover(e.getPoint());
			}

			@Override
			public void mouseExited(MouseEvent e) {
				clearHover();
			}
		};
		list.addMouseListener(mouseHandler);
		list.addMouseMotionListener(mouseHandler);
		scrollPane = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
		    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		UITools.setScrollbarIncrement(scrollPane);
		scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent event) {
				// The Styles tab may not have had a viewport yet when the selection changed.
				scrollToCurrentStyle();
			}
		});
		final JComponent bar = createManageButtonBar();
		final MouseAdapter panelClick = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent event) {
				focusStyleOnPanelClick(event);
			}
		};
		bar.addMouseListener(panelClick);
		scrollPane.getViewport().addMouseListener(panelClick);
		add(scrollPane, BorderLayout.CENTER);
		add(bar, BorderLayout.NORTH);
		addHierarchyListener(event -> {
			if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
				showingChanged(isShowing());
		});
	}

	void showingChanged(boolean isShowing) {
		if (isTabShowing == isShowing)
			return;
		isTabShowing = isShowing;
		if (!isShowing) {
			previewGeneration++;
			scrollOffsetBeforeHiding = scrollPane.getViewport().getViewPosition().y;
			list.styleRowComponent.clearPreview();
			return;
		}
		if (followPending && !needsReload && !needsRefresh)
			invokeLaterIfShowing(this::scrollToCurrentStyle);
		applyPendingUpdates();
		if (!followPending)
			restoreScrollPosition();
	}

	private void restoreScrollPosition() {
		final JViewport viewport = scrollPane.getViewport();
		final Point position = viewport.getViewPosition();
		if (position.y == scrollOffsetBeforeHiding || model.isEmpty())
			return;
		final int maxOffset = Math.max(0, viewport.getViewSize().height - viewport.getHeight());
		position.y = Math.min(scrollOffsetBeforeHiding, maxOffset);
		viewport.setViewPosition(position);
	}

	private void invokeLaterIfShowing(Runnable action) {
		if (!isTabShowing)
			return;
		final long generation = previewGeneration;
		SwingUtilities.invokeLater(() -> {
			if (generation == previewGeneration)
				action.run();
		});
	}

	private void applyPendingUpdates() {
		if (!isTabShowing)
			return;
		if (needsReload) {
			needsReload = false;
			needsRefresh = false;
			reloadStyles();
		}
		else if (needsRefresh) {
			needsRefresh = false;
			refreshLooks();
		}
		else if (needsMeasurement)
			list.remeasureRows();
	}

	private void useOnlyNodeTooltipManager() {
		ToolTipManager.sharedInstance().unregisterComponent(list);
		final NodeTooltipManager tooltipManager = NodeTooltipManager.getSharedInstance();
		tooltipManager.registerComponent(list);
		tooltipManager.ignoreGlobalShowTooltipOption(list);
	}

	private JComponent createManageButtonBar() {
		final JButton styles = new JButton(TextUtils.removeMnemonic(TextUtils.getText(MANAGE_STYLES_MENU)) + "  \u25BE");
		styles.setFocusable(false);
		styles.addActionListener(e -> showManageMenu(styles));
		final JButton manage = new JButton(TextUtils.removeMnemonic(TextUtils.getText(EDIT_ACTION + ".text")));
		manage.setFocusable(false);
		manage.addActionListener(e -> modeController.getAction(EDIT_ACTION).actionPerformed(e));
		final int buttonGap = scaler.scale(4);
		final ResourceController resources = ResourceController.getResourceController();
		followSelection.setIcon(resources.getIcon("/images/sync.svg" + ResourceController.USE_ACCENT_COLOR_QUERY));
		followSelection.setFocusable(false);
		followSelection.setSelected(resources.getBooleanProperty(FOLLOW_SELECTION, false));
		TranslatedElementFactory.createTooltip(followSelection, "outline.followSelection");
		followSelection.addActionListener(event -> {
			resources.setProperty(FOLLOW_SELECTION, followSelection.isSelected());
			followPending = followSelection.isSelected();
			scrollToCurrentStyle();
		});
		// Explicit gaps keep ResponsiveFlowLayout's width calculation and FlowLayout's wrapping in sync.
		final JPanel bar = new JPanel(new ResponsiveFlowLayout(FlowLayout.LEFT, 0, buttonGap));
		for (JComponent button : new JComponent[] {styles, manage, followSelection}) {
			bar.add(Box.createHorizontalStrut(buttonGap));
			bar.add(button);
		}
		return bar;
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

	private void clearHover() {
		hoveredIndex = -1;
		hoveredTarget = null;
		list.repaint();
	}

	private void updateHover(Point point) {
		if (!isTabShowing)
			return;
		int index = list.locationToIndex(point);
		Target target = null;
		final Rectangle cell = index < 0 ? null : list.getCellBounds(index, index);
		if (cell != null && cell.contains(point) && model.get(index).isStyle()) {
			final StyleRowLayout layout = layoutFor(index, cell.width, false).controls;
			final Point inCell = new Point(point.x - cell.x, point.y - cell.y);
			target = layout.targetAt(inCell);
			if (target == Target.STYLE && (selectedNode() == null || modificationMarkerAt(index, layout, inCell) != null))
				target = null;
		}
		else
			index = -1;
		if (index != hoveredIndex || target != hoveredTarget) {
			hoveredIndex = index;
			hoveredTarget = target;
			// Follow the pointer only within an already focused list, without scrolling a partially visible row.
			if (target == Target.STYLE && list.focusedIndex >= 0)
				list.focusedIndex = index;
			list.repaint();
		}
	}

	private Rectangle modificationMarkerAt(int index, StyleRowLayout layout, Point inCell) {
		final Rectangle marker = badge.boundsIn(layout.style);
		return marker.contains(inCell) && modificationsOf(model.get(index).style) > 0 ? marker : null;
	}

	boolean hasListFocus() {
		return list.hasFocus();
	}

	void requestListFocus() {
		list.requestFocusInWindow();
	}

	private void focusStyleOnPanelClick(MouseEvent event) {
		if (event.getID() != MouseEvent.MOUSE_PRESSED || !SwingUtilities.isLeftMouseButton(event) || event.isPopupTrigger())
			return;
		clearHover();
		if (hasListFocus())
			list.focusCurrentStyle();
		else
			requestListFocus();
	}

	private void handleMouse(MouseEvent e) {
		if (!isTabShowing)
			return;
		final Point point = e.getPoint();
		final int index = list.locationToIndex(point);
		final Rectangle cell = index < 0 ? null : list.getCellBounds(index, index);
		if (cell == null || !cell.contains(point) || !model.get(index).isStyle()) {
			focusStyleOnPanelClick(e);
			return;
		}
		final IStyle style = model.get(index).style;
		if (e.isPopupTrigger()) {
			showMenu(style, point, false);
			return;
		}
		if (e.getID() != MouseEvent.MOUSE_PRESSED || !SwingUtilities.isLeftMouseButton(e))
			return;
		hideListTooltip();
		final StyleRowLayout layout = layoutFor(index, cell.width, false).controls;
		final Point inCell = new Point(point.x - cell.x, point.y - cell.y);
		final Rectangle marker = modificationMarkerAt(index, layout, inCell);
		if (marker != null) {
			showLocalModificationMenu(cell.x + marker.x, cell.y + marker.y + marker.height, selectedNode());
			return;
		}
		final Target target = layout.targetAt(inCell);
		if (target == Target.EXPANSION_MARK) {
			toggleExpansion(style);
		}
		else if (target == Target.MENU) {
			final Rectangle arrow = layout.menu;
			showMenu(style, new Point(cell.x + arrow.x + arrow.width, cell.y + arrow.y + arrow.height), true);
		}
		else if (target == Target.STYLE || target == Target.ASSIGN_AND_REMOVE) {
			if (target == Target.ASSIGN_AND_REMOVE && selectedNode() == null)
				return;
			requestListFocus();
			if (hasListFocus())
				list.setFocusedIndex(index);
			assignStyle(style, target == Target.ASSIGN_AND_REMOVE);
		}
		else if (inCell.y < layout.edge.height && !layout.accelerator.contains(inCell))
			focusStyleOnPanelClick(e);
	}

	void hideListTooltip() {
		NodeTooltipManager.getSharedInstance().hideTipWindow();
	}

	void showLocalModificationMenu(int x, int y, NodeModel node) {
		LocalModificationMenu.show(list, x, y, node);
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
		final boolean canCopy = !modeController.getMapController().getSelectedNodes().isEmpty()
		    && styleNodeForCopy(style) != null;
		menu.add(createCopyMenuItem("styles_panel.copy_attributes_from_style_node", canCopy,
		    () -> copyStyleContents(style, false)));
		menu.add(createCopyMenuItem("CopyStyleExtensionsAction.text", canCopy, () -> copyStyleContents(style, true)));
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

	private JMenuItem createCopyMenuItem(String textKey, boolean enabled, Runnable copy) {
		final JMenuItem item = new JMenuItem(TextUtils.getText(textKey));
		item.setEnabled(enabled);
		item.addActionListener(e -> copy.run());
		return item;
	}

	private NodeModel styleNodeForCopy(IStyle style) {
		final MapModel map = Controller.getCurrentController().getMap();
		final MapStyleModel styles = map == null ? null : MapStyleModel.getExtension(map);
		return styles == null ? null : styles.getStyleNode(style);
	}

	private void copyStyleContents(IStyle style, boolean includeExtensions) {
		final List<NodeModel> selectedNodes = new ArrayList<>(modeController.getMapController().getSelectedNodes());
		if (selectedNodes.isEmpty())
			return;
		final NodeModel source = styleNodeForCopy(style);
		if (source == null)
			return;
		if (includeExtensions) {
			final MLogicalStyleController controller = MLogicalStyleController.getController();
			selectedNodes.forEach(node -> controller.copyStyleExtensions(style, node));
		}
		else {
			final MAttributeController controller = MAttributeController.getController();
			selectedNodes.forEach(node -> controller.copyAttributesToNode(source, node));
		}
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

	private PreviewLayout layoutFor(int index, int width, boolean includeContents) {
		final StyleRowComponent styleRowComponent = (StyleRowComponent) list.getCellRenderer()
		    .getListCellRendererComponent(list, model.get(index), index, list.isSelectedIndex(index), false);
		return styleRowComponent.layout(width, includeContents);
	}

	private NodeModel styleDefinition(IStyle style) {
		final MapModel map = Controller.getCurrentController().getMap();
		final MapStyleModel styles = map == null ? null : MapStyleModel.getExtension(map);
		return styles == null ? null : styles.getStyleNodeSafe(style);
	}

	private void toggleExpansion(IStyle style) {
		final NodeModel definition = styleDefinition(style);
		if (definition == null)
			return;
		final boolean expanding = !expandedStyles.remove(definition);
		if (expanding) {
			if (ResourceController.getResourceController().getBooleanProperty(MINIMIZE_OTHER_STYLES))
				expandedStyles.clear();
			expandedStyles.add(definition);
		}
		list.remeasureRows();
		if (expanding)
			scrollToExpandedStyle(style);
	}

	private void scrollToExpandedStyle(IStyle style) {
		final JViewport viewport = scrollPane.getViewport();
		if (viewport.getHeight() <= 0)
			return;
		final int width = list.getWidth();
		scrollPane.validate();
		// A scrollbar can change the width after the viewport measures the list height.
		if (list.getWidth() != width)
			viewport.doLayout();
		final int index = styleIndex(style);
		final Rectangle row = list.getCellBounds(index, index);
		if (row != null) {
			row.height = Math.min(row.height, viewport.getHeight());
			list.scrollRectToVisible(row);
		}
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
		if (action instanceof EditStylesAction)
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
		expandedStyles.retainAll(currentStyleDefinitions());
		refreshLooks();
		if (hasListFocus()) {
			final int focusedIndex = styleIndex(focusedStyle);
			if (focusedIndex >= 0)
				list.focusedIndex = focusedIndex;
			else
				list.focusCurrentStyle();
		}
	}

	private Set<NodeModel> currentStyleDefinitions() {
		if (expandedStyles.isEmpty())
			return Collections.emptySet();
		final Set<NodeModel> definitions = new HashSet<>();
		for (int index = 0; index < model.size(); index++) {
			final IStyle style = styleAt(index);
			if (style != null)
				definitions.add(styleDefinition(style));
		}
		return definitions;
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
		final MapModel map = Controller.getCurrentController().getMap();
		final NodeModel selected = map == null ? null : selectedNode();
		final NodeModel node = selected != null && selected.getMap() == map ? selected : null;
		final LogicalStyleController styles = LogicalStyleController.getController();
		assignmentSources = node == null ? Collections.emptyMap() : styles.getAssignmentSources(node);
		final IStyle style = node == null ? null : styles.getFirstStyle(node);
		final int index = styleIndex(style);
		if (index < 0)
			list.clearSelection();
		else if (index != list.getSelectedIndex())
			list.setSelectedIndex(index);
		list.remeasureRows();

		if (node != primaryNode || !Objects.equals(style, primaryStyle)) {
			primaryNode = node;
			primaryStyle = style;
			followPending = followSelection.isSelected();
		}
		if (index < 0)
			followPending = false;
		if (followPending)
			invokeLaterIfShowing(this::scrollToCurrentStyle);
	}

	private void scrollToCurrentStyle() {
		if (!isTabShowing || !followPending)
			return;
		if (!followSelection.isSelected() || list.getSelectedIndex() < 0 || primaryNode != selectedNode()) {
			followPending = false;
			return;
		}
		final JViewport viewport = scrollPane.getViewport();
		if (viewport.getWidth() <= 0 || viewport.getHeight() <= 0)
			return;
		followPending = false;
		list.revealPreview(list.getSelectedIndex());
	}

	@Override
	public void onSelect(NodeModel node) {
		refreshSelection();
	}

	@Override
	public void onDeselect(NodeModel node) {
		refreshSelectionLater();
	}

	@Override
	public void nodeChanged(NodeChangeEvent event) {
		refreshSelection();
	}

	private void refreshSelection() {
		if (isTabShowing)
			refreshLooks();
		else
			needsRefresh = true;
	}

	private void refreshSelectionLater() {
		needsRefresh = true;
		invokeLaterIfShowing(this::applyPendingUpdates);
	}

	@Override
	public void mapChanged(MapChangeEvent event) {
		if (MapStyle.MAP_STYLES.equals(event.getProperty())) {
			needsReload = true;
			invokeLaterIfShowing(this::applyPendingUpdates);
		}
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
			refreshSelectionLater();
	}

	@Override
	public void afterMapChange(MapModel oldMap, MapModel newMap) {
		if (oldMap != newMap)
			clearMapState();
		needsReload = true;
		applyPendingUpdates();
	}

	private void clearMapState() {
		previewGeneration++;
		followPending = false;
		primaryNode = null;
		primaryStyle = null;
		assignmentSources = Collections.emptyMap();
		expandedStyles.clear();
		hoveredIndex = -1;
		hoveredTarget = null;
		list.focusedIndex = -1;
		list.clearSelection();
		model.clear();
		list.styleRowComponent.clearPreview();
	}

	private class StyleList extends JList<StyleListItem> {
		private static final long serialVersionUID = 1L;
		private final StyleRowComponent styleRowComponent = new StyleRowComponent();
		private int focusedIndex = -1;
		private boolean sectionTooltip;
		private Rectangle tooltipBounds;
		private final Point tooltipLocation = new Point();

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
			registerKeyboardAction(event -> assignFocusedStyle(false),
			    KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), WHEN_FOCUSED);
			registerKeyboardAction(event -> assignFocusedStyle(true),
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
			if (hoveredTarget == Target.STYLE)
				hoveredTarget = null;
			final int index = nextStyleIndex(focusedIndex + direction, direction);
			if (index >= 0)
				setFocusedIndex(index);
			else
				repaint();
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
			if (index >= 0) {
				if (hoveredTarget == Target.STYLE && hoveredIndex != index)
					hoveredTarget = null;
				revealPreview(index);
			}
			repaint();
		}

		private void assignFocusedStyle(boolean removeOverridingLocalFormatting) {
			final IStyle style = styleAt(focusedIndex);
			if (style == null)
				return;
			final Rectangle preview = previewBounds(focusedIndex);
			if (!scrollPane.getViewport().getViewRect().contains(preview)) {
				scrollRectToVisible(preview);
				return;
			}
			assignStyle(style, removeOverridingLocalFormatting);
		}

		private void revealPreview(int index) {
			if (styleAt(index) != null)
				scrollRectToVisible(previewBounds(index));
		}

		private Rectangle previewBounds(int index) {
			final Rectangle cell = getCellBounds(index, index);
			final int height = layoutFor(index, cell.width, false).height;
			cell.height = Math.min(height, scrollPane.getViewport().getHeight());
			return cell;
		}

		@Override
		protected void processMouseMotionEvent(MouseEvent event) {
			if (event.getID() == MouseEvent.MOUSE_DRAGGED)
				return;
			if (tooltipBounds != null && !tooltipBounds.contains(event.getPoint())) {
				tooltipBounds = null;
				hideListTooltip();
			}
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
		public void setBounds(int x, int y, int width, int height) {
			final boolean widthChanged = width != getWidth();
			super.setBounds(x, y, width, height);
			if (widthChanged && getCellRenderer() != null)
				remeasureRows();
		}

		private void remeasureRows() {
			if (!isTabShowing) {
				needsMeasurement = true;
				return;
			}
			needsMeasurement = false;
			styleRowComponent.clearPreview();
			// The list UI caches the preferred height of every cell.
			setCellRenderer(new StyleRowRenderer(styleRowComponent));
			revalidate();
			repaint();
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			sectionTooltip = false;
			tooltipBounds = null;
			if (!isTabShowing)
				return null;
			// The tooltip manager keeps the point it obtained when the mouse entered the list.
			positionTooltipAt(event);
			final int index = locationToIndex(event.getPoint());
			final Rectangle cell = index < 0 ? null : getCellBounds(index, index);
			if (cell == null || !cell.contains(event.getPoint()) || !model.get(index).isStyle())
				return null;
			final Point inCell = new Point(event.getX() - cell.x, event.getY() - cell.y);
			final PreviewLayout layout = layoutFor(index, cell.width, true);
			final StyleRowLayout rowLayout = layout.controls;
			final Target target = rowLayout.targetAt(inCell);
			if (target == Target.MENU)
				return tooltip(cell, rowLayout.menu, TextUtils.getText("styles_panel.menu"));
			if (target == Target.ASSIGN_AND_REMOVE)
				return tooltip(cell, rowLayout.assignAndRemove,
				    TextUtils.getText("styles_panel.assign_and_remove_overriding_local_formatting"));
			final int modifications = modificationsOf(model.get(index).style);
			final Rectangle marker = badge.boundsIn(rowLayout.style);
			if (modifications > 0 && marker.contains(inCell)) {
				final String text = tooltip(cell, marker, LocalModificationMenu.hintedTooltipFor(modifications));
				positionBadgeTooltip(text);
				return text;
			}
			for (PreviewSection section : layout.sections) {
				final Rectangle bounds = layout.sectionBounds(section);
				if (section.clipped && bounds.contains(inCell)) {
					sectionTooltip = true;
					return tooltip(cell, bounds, section.html);
				}
			}
			return null;
		}

		private String tooltip(Rectangle cell, Rectangle bounds, String text) {
			tooltipBounds = new Rectangle(bounds);
			tooltipBounds.translate(cell.x, cell.y);
			return text;
		}

		@Override
		public Point getToolTipLocation(MouseEvent event) {
			positionTooltipAt(event);
			return tooltipLocation;
		}

		private void positionBadgeTooltip(String text) {
			if (!isShowing())
				return;
			final JToolTip tip = createToolTip();
			tip.setTipText(text);
			final int height = tip.getPreferredSize().height;
			final int screenTop = UITools.getAvailableScreenBounds(this).y - getLocationOnScreen().y;
			tooltipLocation.y = StyleModificationMarker.tooltipY(tooltipBounds, height, screenTop);
		}

		private void positionTooltipAt(MouseEvent event) {
			tooltipLocation.setLocation(event.getX(), event.getY() + 1);
			if (isShowing()) {
				final Rectangle screen = UITools.getAvailableScreenBounds(this);
				final int spaceForTooltip = Math.min(screen.height / 2, scaler.scale(160));
				final int latestStart = screen.y + screen.height - spaceForTooltip - getLocationOnScreen().y;
				tooltipLocation.y = Math.min(tooltipLocation.y, latestStart);
			}
		}

		@Override
		public JToolTip createToolTip() {
			if (!sectionTooltip)
				return super.createToolTip();
			final FreeplaneTooltip tip = new FreeplaneTooltip(getGraphicsConfiguration(), FreeplaneTooltip.TEXT_HTML, true);
			tip.setComponent(this);
			tip.setBase(mapUrl());
			return tip;
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return new Dimension(scaler.scale(200), scaler.scale(400));
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}
	}

	private URL mapUrl() {
		final MapModel map = Controller.getCurrentController().getMap();
		return map == null ? null : map.getURL();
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

	private static final class PreviewLayout {
		final StyleRowLayout controls;
		final Rectangle cloud;
		final Rectangle sourceIcon;
		final List<Icon> icons;
		final int visibleIcons;
		final int iconsX;
		final int textX;
		final int textRight;
		final String text;
		final boolean expanded;
		final List<Rectangle> remainingIconBounds = new ArrayList<>();
		List<PreviewSection> sections = Collections.emptyList();
		int sectionY;
		int height;

		PreviewLayout(StyleRowLayout controls, Rectangle cloud, Rectangle sourceIcon, List<Icon> icons,
		              int visibleIcons, int iconsX, int textX, int textRight, String text, boolean expanded, int height) {
			this.controls = controls;
			this.cloud = cloud;
			this.sourceIcon = sourceIcon;
			this.icons = icons;
			this.visibleIcons = visibleIcons;
			this.iconsX = iconsX;
			this.textX = textX;
			this.textRight = textRight;
			this.text = text;
			this.expanded = expanded;
			this.height = height;
		}

		Rectangle sectionBounds(PreviewSection section) {
			final Rectangle bounds = new Rectangle(section.bounds);
			bounds.translate(0, sectionY);
			return bounds;
		}
	}

	private static final class ScaledStyleIcon implements Icon {
		private final Icon icon;
		private final int width;
		private final int height;

		ScaledStyleIcon(Icon icon, double scale) {
			this.icon = icon;
			width = Math.max(1, (int) (scale * icon.getIconWidth()));
			height = Math.max(1, (int) (scale * icon.getIconHeight()));
		}

		@Override
		public int getIconWidth() {
			return width;
		}

		@Override
		public int getIconHeight() {
			return height;
		}

		@Override
		public void paintIcon(Component component, Graphics g, int x, int y) {
			final Graphics2D graphics = (Graphics2D) g.create();
			try {
				graphics.translate(x, y);
				graphics.scale((double) width / icon.getIconWidth(), (double) height / icon.getIconHeight());
				graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				icon.paintIcon(component, graphics, 0, 0);
			}
			finally {
				graphics.dispose();
			}
		}
	}

	private static final class PreviewSection {
		final String html;
		final Icon icon;
		final JEditorPane pane;
		final int height;
		final boolean clipped;
		final Rectangle bounds;

		PreviewSection(String html, Icon icon, JEditorPane pane, int height, boolean clipped, Rectangle bounds) {
			this.html = html;
			this.icon = icon;
			this.pane = pane;
			this.height = height;
			this.clipped = clipped;
			this.bounds = bounds;
		}
	}

	private static class StyleRow {
		private final String header;
		private final boolean isBlank;
		private final IStyle style;
		private final NodeModel definition;
		private final StyleLook look;
		private final boolean isSelected;
		private final boolean isCurrent;
		private final boolean isFocused;
		private final boolean canAssign;
		private final StyleAssignmentSource assignmentSource;
		private final int modifications;
		private final Target hovered;

		StyleRow(StylesPanel panel, StyleListItem item, int index, boolean isSelected) {
			header = item.header;
			isBlank = item.isBlank();
			style = item.style;
			definition = item.isStyle() ? panel.styleDefinition(style) : null;
			look = item.isStyle() ? panel.lookReader.readPreview(definition) : null;
			final NodeModel node = panel.selectedNode();
			canAssign = node != null;
			this.isSelected = isSelected;
			// Swing measures cells with isSelected=false. Keep selected-row controls in that layout too.
			isCurrent = item.isStyle() && canAssign && panel.list.isSelectedIndex(index);
			isFocused = item.isStyle() && index == panel.list.focusedIndex;
			assignmentSource = item.isStyle() && canAssign ? panel.assignmentSources.get(style) : null;
			modifications = isCurrent ? LocalModificationTracker.countFor(node) : 0;
			hovered = item.isStyle() && index == panel.hoveredIndex ? panel.hoveredTarget : null;
		}
	}

	private class StyleRowRenderer implements ListCellRenderer<StyleListItem> {
		private final StyleRowComponent styleRowComponent;

		StyleRowRenderer(StyleRowComponent styleRowComponent) {
			this.styleRowComponent = styleRowComponent;
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends StyleListItem> list, StyleListItem value, int index,
		                                              boolean isSelected, boolean cellHasFocus) {
			if (isTabShowing)
				styleRowComponent.configure(new StyleRow(StylesPanel.this, value, index, isSelected));
			else
				needsMeasurement = true;
			return styleRowComponent;
		}
	}

	private class StyleRowComponent extends JComponent implements Accessible {
		private static final long serialVersionUID = 1L;
		private final Map<NodeModel, List<PreviewSection>> expandedSections = new HashMap<>();
		private int sectionWidth;
		private Color currentFrameColor;
		private StyleRow styleRow;

		private void clearPreview() {
			styleRow = null;
			expandedSections.clear();
			sectionWidth = 0;
			currentFrameColor = null;
			if (accessibleContext != null)
				accessibleContext.setAccessibleName(null);
		}

		private void configure(StyleRow styleRow) {
			this.styleRow = styleRow;
			final StyleAssignmentSource source = styleRow.assignmentSource;
			getAccessibleContext().setAccessibleName(styleRow.style == null ? styleRow.header
			    : styleRow.style + (source == null ? "" : " — " + TextUtils.getText(assignmentSourceText(source))));
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null)
				accessibleContext = new AccessibleJComponent() {};
			return accessibleContext;
		}

		@Override
		public Dimension getPreferredSize() {
			if (styleRow == null)
				return new Dimension();
			final FontMetrics metrics = getFontMetrics(styleFont());
			if (styleRow.isBlank)
				return new Dimension(scaler.scale(100), metrics.getHeight());
			if (styleRow.header != null)
				return new Dimension(scaler.scale(100), metrics.getHeight() + 2 * headerPadding + scaler.scale(2));
			final int width = list.getWidth() > 0 ? list.getWidth() : list.getPreferredScrollableViewportSize().width;
			final PreviewLayout preview = layout(width, true);
			final StyleAssignmentSource assignmentSource = styleRow.assignmentSource;
			// Keep the former source text allowance for selected renderer sizing, not list measurement.
			final boolean hadSourceText = styleRow.isSelected && assignmentSource != null
			    && assignmentSource != StyleAssignmentSource.AUTOMATIC_LEVEL;
			final int allowance = hadSourceText
			    ? minimizedHeight(Math.max(metrics.getHeight(), getFontMetrics(list.getFont()).getHeight()))
			        - preview.controls.edge.height
			    : 0;
			return new Dimension(scaler.scale(100), preview.height + allowance);
		}

		private int minimizedHeight(int textHeight) {
			return Math.max(rowMetrics.menuSize, textHeight + scaler.scale(6)) + rowMetrics.rowVerticalPadding;
		}

		private PreviewLayout layout(int width, boolean includeContents) {
			final StyleLook look = styleRow.look;
			final NodeModel definition = styleRow.definition;
			final FontMetrics metrics = getFontMetrics(styleFont());
			final int minimizedHeight = minimizedHeight(metrics.getHeight());
			final StyleRowLayout controls = new StyleRowLayout(width, minimizedHeight, acceleratorWidth(styleRow.style), rowMetrics);
			final Rectangle bounds = controls.style;
			final Rectangle cloud = new Rectangle();
			if (look != null && look.cloudShape != null && bounds.width > 0) {
				cloud.setBounds(bounds);
				cloud.grow(scaler.scale(2), scaler.scale(3));
				cloud.width -= scaler.scale(2);
				bounds.width -= Math.min(bounds.width / 2, scaler.scale(20));
			}
			final int textInset = look == null ? rowMetrics.rowInset
			    : lookPainter.textInset(look.shape, bounds.height);
			int start = bounds.x + textInset;
			Rectangle source = styleRow.assignmentSource == null || look == null ? null : assignmentSourceBounds(bounds);
			int right = previewTextRight(bounds, source);
			final List<Icon> icons = styleIcons(bounds.height, width);
			final String name = styleRow.style.toString();
			final String details = definition == null ? null : DetailModel.getDetailText(definition);
			final String note = definition == null ? null : NoteModel.getNoteText(definition);
			final NodeAttributeTableModel attributes = definition == null ? null : NodeAttributeTableModel.getModel(definition);
			final boolean hasDetails = details != null && !details.isEmpty();
			final boolean hasNote = note != null && !note.isEmpty();
			final boolean hasAttributes = attributes != null && attributes.getRowCount() > 0;
			int shown = visibleIconCount(icons, name, metrics, right - start);
			if (bounds.width > 0 && (shown < icons.size() || hasDetails || hasNote || hasAttributes)) {
				reserveExpansionMark(controls, cloud);
				start = bounds.x + textInset;
				source = styleRow.assignmentSource == null || look == null ? null : assignmentSourceBounds(bounds);
				right = previewTextRight(bounds, source);
				shown = visibleIconCount(icons, name, metrics, right - start);
			}
			int textX = start;
			for (int i = 0; i < shown; i++)
				textX += iconAdvance(icons.get(i));
			final PreviewLayout layout = new PreviewLayout(controls, cloud, source, icons, shown, start, textX, right,
			    ellipsize(name, metrics, right - textX), expandedStyles.contains(definition), minimizedHeight);
			if (includeContents && layout.expanded && !controls.expansionMark.isEmpty()) {
				final int left = rowMetrics.rowInset;
				final int contentWidth = Math.max(1, width - 2 * left);
				layoutRemainingIcons(layout, left, contentWidth);
				// HTML parsing and measurement are shared by cell sizing, painting and tooltip lookup.
				if (sectionWidth != contentWidth) {
					expandedSections.clear();
					sectionWidth = contentWidth;
				}
				layout.sectionY = layout.height;
				layout.sections = expandedSections.computeIfAbsent(definition, key -> {
					final List<PreviewSection> sections = new ArrayList<>(3);
					if (hasDetails)
						layoutSection(sections, formattedContent(DetailModel.getDetail(definition), details),
						    "edit_details.svg", left, contentWidth, minimizedHeight, false);
					if (hasAttributes)
						layoutSection(sections, formattedAttributes(attributes),
						    "showAttributes.svg", left, contentWidth, minimizedHeight, true);
					if (hasNote)
						layoutSection(sections, formattedContent(NoteModel.getNote(definition), note),
						    "knotes.svg", left, contentWidth, minimizedHeight, false);
					return sections;
				});
				layout.height += nextSectionY(layout.sections);
			}
			return layout;
		}

		private void reserveExpansionMark(StyleRowLayout controls, Rectangle cloud) {
			final Rectangle bounds = controls.style;
			final int size = scaler.scale(12);
			final int available = styleRow.modifications == 0 ? bounds.width
			    : badge.boundsIn(bounds).x - bounds.x;
			final int markWidth = Math.min(size, available);
			if (markWidth < 2)
				return;
			controls.expansionMark.setBounds(bounds.x, (controls.edge.height - size) / 2, markWidth, size);
			final int reserved = Math.min(available, markWidth + rowMetrics.padding);
			bounds.x += reserved;
			bounds.width -= reserved;
			if (!cloud.isEmpty()) {
				final int cloudShift = Math.max(reserved, controls.expansionMark.x + markWidth - cloud.x);
				cloud.x += cloudShift;
				cloud.width = bounds.width == 0 ? 0 : cloud.width - cloudShift;
			}
		}

		private int previewTextRight(Rectangle bounds, Rectangle source) {
			return source != null ? source.x - rowMetrics.padding
			    : bounds.x + bounds.width - (styleRow.modifications == 0 ? 0 : badge.size());
		}

		private List<Icon> styleIcons(int previewHeight, int width) {
			final NodeModel definition = styleRow.definition;
			if (definition == null || definition.getIcons().isEmpty())
				return Collections.emptyList();
			final int heightLimit = Math.max(1, previewHeight - 2 * rowMetrics.padding);
			final int widthLimit = Math.max(1, width - 2 * rowMetrics.rowInset);
			final List<Icon> icons = new ArrayList<>(definition.getIcons().size());
			for (NamedIcon namedIcon : definition.getIcons()) {
				final Icon icon = namedIcon.getIcon();
				final double scale = Math.min((double) heightLimit / icon.getIconHeight(),
				    (double) widthLimit / icon.getIconWidth());
				icons.add(scale < 1 ? new ScaledStyleIcon(icon, scale) : icon);
			}
			return icons;
		}

		private int visibleIconCount(List<Icon> icons, String name, FontMetrics metrics, int width) {
			if (width <= 0 || icons.isEmpty())
				return 0;
			final int iconWidth = icons.stream().mapToInt(this::iconAdvance).sum();
			final int nameWidth = metrics.stringWidth(name);
			if (iconWidth + nameWidth <= width)
				return icons.size();
			final int startWidth = name.isEmpty() ? 0 : metrics.stringWidth(name.substring(0, name.offsetByCodePoints(0, 1)));
			final int budget = Math.min(width - startWidth,
			    Math.max(iconAdvance(icons.get(0)), (int) ((long) width * iconWidth / (iconWidth + nameWidth))));
			int count = 0;
			int used = 0;
			while (count < icons.size() && (used += iconAdvance(icons.get(count))) <= budget)
				count++;
			return count;
		}

		private int iconAdvance(Icon icon) {
			return icon.getIconWidth() + rowMetrics.padding;
		}

		private String ellipsize(String text, FontMetrics metrics, int width) {
			if (metrics.stringWidth(text) <= width)
				return text;
			final String ellipsis = "\u2026";
			int end = text.length();
			while (end > 0) {
				end = text.offsetByCodePoints(end, -1);
				final String shortened = text.substring(0, end) + ellipsis;
				if (end > 0 && metrics.stringWidth(shortened) <= width)
					return shortened;
			}
			if (!text.isEmpty()) {
				final String first = text.substring(0, text.offsetByCodePoints(0, 1));
				if (metrics.stringWidth(first) <= width)
					return first;
			}
			return metrics.stringWidth(ellipsis) <= width ? ellipsis : "";
		}

		private void layoutRemainingIcons(PreviewLayout layout, int left, int width) {
			int x = left;
			int y = layout.height;
			int lineHeight = 0;
			for (int i = layout.visibleIcons; i < layout.icons.size(); i++) {
				final Icon icon = layout.icons.get(i);
				if (x > left && x + icon.getIconWidth() > left + width) {
					y += lineHeight + rowMetrics.padding;
					x = left;
					lineHeight = 0;
				}
				layout.remainingIconBounds.add(new Rectangle(x, y, icon.getIconWidth(), icon.getIconHeight()));
				x += iconAdvance(icon);
				lineHeight = Math.max(lineHeight, icon.getIconHeight());
			}
			if (lineHeight > 0)
				layout.height = y + lineHeight + rowMetrics.padding;
		}

		private String formattedContent(Object extension, String text) {
			final TextController textController = TextController.getController(modeController);
			return HtmlUtils.objectToHtml(textController.getTransformedObjectNoFormattingNoThrow(styleRow.definition, extension, text));
		}

		private String formattedAttributes(NodeAttributeTableModel attributes) {
			final TextController textController = TextController.getController(modeController);
			final StringBuilder html = new StringBuilder("<html><body><table border='1' cellspacing='0' cellpadding='2'>");
			for (int i = 0; i < attributes.getRowCount(); i++) {
				final Object value = attributes.getValueAt(i, 1);
				String text;
				boolean changed;
				try {
					text = textController.getTransformedText(styleRow.definition, attributes, value);
					changed = TextController.isMarkTransformedTextSet() && text != value;
				}
				catch (TransformationException e) {
					LogUtils.warn(e.getMessage());
					text = TextUtils.format("MainView.errorUpdateText", String.valueOf(value), e.getLocalizedMessage());
					changed = false;
				}
				html.append("<tr><td>").append(HtmlUtils.toXMLEscapedText(String.valueOf(attributes.getValueAt(i, 0))))
				    .append("</td><td>");
				final boolean link = value instanceof Hyperlink || value instanceof URI;
				if (link)
					html.append("<a href=\"").append(HtmlUtils.toXMLEscapedText(value.toString())).append("\">");
				if (changed)
					html.append("<span style='color:green;font-style:italic;'>");
				html.append(HtmlUtils.toXMLEscapedText(text).replace("\n", "<br>"));
				if (changed)
					html.append("</span>");
				if (link)
					html.append("</a>");
				html.append("</td></tr>");
			}
			return html.append("</table></body></html>").toString();
		}

		private void layoutSection(List<PreviewSection> sections, String html, String iconFile, int x, int width,
		                           int minimizedHeight, boolean attributes) {
			final Icon icon = contentIcons.computeIfAbsent(iconFile, file -> FreeplaneIconFactory.createSVGIcon(
			    ResourceController.getResourceController().getResource("/images/" + file), contentIconSize));
			final JEditorPane pane = new JEditorPane();
			pane.setEditorKit(SynchronousScaledEditorKit.create());
			pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
			pane.setFont(list.getFont());
			pane.setForeground(styleRow.isCurrent ? list.getSelectionForeground() : list.getForeground());
			pane.setBorder(null);
			pane.setOpaque(false);
			pane.setEditable(false);
			final HTMLDocument document = (HTMLDocument) pane.getDocument();
			document.setBase(mapUrl());
			document.setPreservesUnknownTags(false);
			document.getStyleSheet().addRule("p {margin-top:0;}");
			pane.setText(html);
			final int paneWidth = Math.max(1, width - iconAdvance(icon));
			pane.setSize(paneWidth, Short.MAX_VALUE);
			final Dimension preferredSize = pane.getPreferredSize();
			final int maximumHeight = 6 * minimizedHeight;
			int textHeight = Math.min(maximumHeight, preferredSize.height);
			if (attributes && preferredSize.height > maximumHeight) {
				final View root = pane.getUI().getRootView(pane);
				root.setSize(paneWidth, preferredSize.height);
				textHeight = completeAttributeRows(root, new Rectangle(0, 0, paneWidth, preferredSize.height), maximumHeight);
			}
			final int height = Math.max(textHeight, icon.getIconHeight());
			final Rectangle bounds = new Rectangle(x, nextSectionY(sections), width, height);
			sections.add(new PreviewSection(html, icon, pane, textHeight,
			    textHeight < preferredSize.height || preferredSize.width > paneWidth, bounds));
		}

		private int nextSectionY(List<PreviewSection> sections) {
			if (sections.isEmpty())
				return 0;
			final Rectangle last = sections.get(sections.size() - 1).bounds;
			return last.y + last.height + rowMetrics.padding;
		}

		private int completeAttributeRows(View view, Shape allocation, int limit) {
			if (allocation == null)
				return 0;
			if ("tr".equals(view.getElement().getName())) {
				final Rectangle row = allocation.getBounds();
				final int bottom = row.y + row.height;
				return bottom <= limit ? bottom : 0;
			}
			int bottom = 0;
			for (int i = 0; i < view.getViewCount(); i++)
				bottom = Math.max(bottom, completeAttributeRows(view.getView(i), view.getChildAllocation(i, allocation), limit));
			return bottom;
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			if (styleRow == null)
				return;
			final Graphics2D g = (Graphics2D) graphics.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g.setColor(styleRow.isCurrent ? list.getSelectionBackground() : list.getBackground());
				g.fillRect(0, 0, getWidth(), getHeight());
				if (styleRow.isBlank)
					return;
				if (styleRow.header != null) {
					paintHeader(g);
					return;
				}
				final PreviewLayout layout = layout(getWidth(), true);
				final int minimizedHeight = layout.controls.edge.height;
				paintCurrentMarker(g, minimizedHeight);
				paintStyle(g, layout);
				paintModificationMarker(g, layout.controls.style);
				paintAccelerator(g, layout.controls.accelerator);
				paintAssignAndRemove(g, layout.controls.assignAndRemove);
				paintMenuArrow(g, layout.controls.menu, styleRow.hovered == Target.MENU);
				final boolean styleHovered = styleRow.canAssign && styleRow.hovered == Target.STYLE;
				if (styleRow.isFocused || styleHovered)
					paintFocusOrHover(g, layout.controls, styleHovered);
				paintExpandedContents(g, layout);
			}
			finally {
				g.dispose();
			}
		}

		private void paintHeader(Graphics2D g) {
			g.setFont(list.getFont().deriveFont(Font.BOLD));
			g.setColor(list.getForeground());
			final FontMetrics metrics = g.getFontMetrics();
			final int baseline = headerPadding + metrics.getAscent();
			g.drawString(styleRow.header, rowMetrics.padding, baseline);
			final int ruleStart = rowMetrics.padding + metrics.stringWidth(styleRow.header) + scaler.scale(8);
			final int ruleY = headerPadding + metrics.getAscent() / 2;
			g.setStroke(new BasicStroke(scaler.scale(1f)));
			g.drawLine(ruleStart, ruleY, getWidth() - rowMetrics.padding, ruleY);
		}

		private void paintCurrentMarker(Graphics2D g, int height) {
			if (!styleRow.isCurrent)
				return;
			if (currentFrameColor == null)
				currentFrameColor = FreeplaneIconFactory.resolveSVGAccentColor(new Color(0x0071bc));
			g.setColor(currentFrameColor);
			g.setStroke(new BasicStroke(currentFrameWidth));
			g.drawRect(currentFrameInset, currentFrameInset,
			    getWidth() - 2 * currentFrameInset - 1, height - 2 * currentFrameInset - 1);
		}

		private Font styleFont() {
			return styleRow.look == null ? list.getFont() : scaler.scale(styleRow.look.font);
		}

		private void paintStyle(Graphics2D g, PreviewLayout preview) {
			final StyleLook look = styleRow.look;
			final StyleRowLayout layout = preview.controls;
			final Rectangle bounds = layout.style;
			if (look != null) {
				lookPainter.paintCloud(g, look, preview.cloud);
				edgePainter.paint(g, look.edge, look.shape, layout.edge.x, layout.edge.width, 0, layout.edge.height, bounds.y,
				    bounds.height, lookPainter.paintedBorderWidth(look));
				if (bounds.width > 0)
					lookPainter.paintBackground(g, look, bounds.x, bounds.y, bounds.width, bounds.height);
			}
			g.setFont(styleFont());
			final Color foreground = look != null && look.foreground != null ? look.foreground : list.getForeground();
			g.setColor(foreground);
			final FontMetrics metrics = g.getFontMetrics();
			final int textY = bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent();
			final Shape clip = g.getClip();
			g.clipRect(bounds.x, bounds.y, Math.max(0, preview.textRight - bounds.x), bounds.height);
			int iconX = preview.iconsX;
			for (int i = 0; i < preview.visibleIcons; i++) {
				final Icon icon = preview.icons.get(i);
				icon.paintIcon(this, g, iconX, bounds.y + (bounds.height - icon.getIconHeight()) / 2);
				iconX += iconAdvance(icon);
			}
			g.drawString(preview.text, preview.textX, textY);
			g.setClip(clip);
			final Rectangle icon = preview.sourceIcon;
			if (icon != null)
				assignmentSourceIcon(styleRow.assignmentSource, icon.height).paintIcon(this, g, icon.x, icon.y);
			final Rectangle mark = layout.expansionMark;
			if (!mark.isEmpty()) {
				g.setColor(styleRow.isCurrent ? list.getSelectionForeground() : list.getForeground());
				final int inset = mark.width / 5;
				final int base = mark.y + (preview.expanded ? 2 * mark.height / 3 : mark.height / 3);
				final int tip = mark.y + (preview.expanded ? mark.height / 3 : 2 * mark.height / 3);
				g.fillPolygon(new int[] {mark.x + inset, mark.x + mark.width - inset, mark.x + mark.width / 2},
				    new int[] {base, base, tip}, 3);
			}
		}

		private void paintExpandedContents(Graphics2D g, PreviewLayout layout) {
			for (int i = 0; i < layout.remainingIconBounds.size(); i++) {
				final Rectangle bounds = layout.remainingIconBounds.get(i);
				layout.icons.get(layout.visibleIcons + i).paintIcon(this, g, bounds.x, bounds.y);
			}
			for (PreviewSection section : layout.sections) {
				final Rectangle bounds = layout.sectionBounds(section);
				section.icon.paintIcon(this, g, bounds.x, bounds.y);
				final int inset = iconAdvance(section.icon);
				final Graphics graphics = g.create(bounds.x + inset, bounds.y, bounds.width - inset, section.height);
				try {
					section.pane.paint(graphics);
				}
				finally {
					graphics.dispose();
				}
			}
		}

		private Rectangle assignmentSourceBounds(Rectangle bounds) {
			final StyleLook look = styleRow.look;
			final int border = (int) Math.ceil(lookPainter.paintedBorderWidth(look));
			// Leave room for the antialiased edge of the stroke at the top and left.
			final int width = bounds.width - 2 * border - 2;
			final int height = bounds.height - 2 * border - 2;
			final Shape interior = StyleLookPainter.shapeIn(look.shape, bounds.x + border + 1, bounds.y + border + 1,
			    width, height);
			final int right = styleRow.modifications == 0 ? bounds.x + bounds.width - border - 1
			    : Math.min(bounds.x + bounds.width - border - 1, badge.boundsIn(bounds).x);
			for (int size = Math.min(assignmentSourceSize, Math.min(width, height)); size > 0; size--) {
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
			if (styleRow.modifications <= 0)
				return;
			badge.paint(g, badge.boundsIn(styleBounds), styleRow.modifications, list.getFont(), list);
		}

		private void paintAccelerator(Graphics2D g, Rectangle bounds) {
			final String text = acceleratorText(styleRow.style);
			if (text.isEmpty())
				return;
			g.setFont(acceleratorFont());
			g.setColor(styleRow.isCurrent ? list.getSelectionForeground() : UIManager.getColor("Label.disabledForeground"));
			final FontMetrics metrics = g.getFontMetrics();
			g.drawString(text, bounds.x, bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent());
		}

		private void paintAssignAndRemove(Graphics2D g, Rectangle bounds) {
			if (assignAndRemoveIcon == null) {
				assignAndRemoveIcon = FreeplaneIconFactory.createSVGIcon(ResourceController.getResourceController()
				    .getIconResource(ASSIGN_AND_REMOVE_ICON), rowMetrics.assignAndRemoveIconSize);
			}
			if (styleRow.canAssign && styleRow.hovered == Target.ASSIGN_AND_REMOVE)
				paintControlHover(g, bounds);
			final Graphics2D iconGraphics = (Graphics2D) g.create();
			try {
				if (!styleRow.canAssign)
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
			g.setColor(styleRow.isCurrent ? list.getSelectionForeground() : list.getForeground());
			final int halfWidth = scaler.scale(4);
			g.fillPolygon(new int[] { centerX - halfWidth, centerX + halfWidth, centerX },
			    new int[] { centerY - scaler.scale(2), centerY - scaler.scale(2), centerY + scaler.scale(3) }, 3);
		}

		private void paintControlHover(Graphics2D g, Rectangle bounds) {
			g.setColor(new Color(128, 128, 128, 60));
			final int arc = scaler.scale(6);
			g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, arc, arc);
		}

		private void paintFocusOrHover(Graphics2D g, StyleRowLayout layout, boolean styleHovered) {
			g.setColor(styleRow.isCurrent ? list.getSelectionForeground() : list.getForeground());
			final float strokeWidth = scaler.scale(2f);
			g.setStroke(styleHovered ? new BasicStroke(strokeWidth)
			        : new BasicStroke(strokeWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
			            new float[] {strokeWidth, strokeWidth}, 0f));
			final float frame = styleRow.isCurrent ? currentFrameInset + (currentFrameWidth + 1) / 2f : 0;
			final float left = (frame + layout.edge.x) / 2;
			final float right = layout.assignAndRemove.x - rowMetrics.gap / 2f;
			final float top = (frame + layout.style.y) / 2;
			final float bottom = (layout.style.y + layout.style.height + layout.edge.height - frame) / 2;
			g.draw(new Rectangle2D.Float(left, top, right - left, bottom - top));
		}
	}
}
