/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2009 Dimitry
 *
 *  This file author is Dimitry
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
package org.freeplane.features.styles;

import java.awt.Component;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.freeplane.core.extension.IExtension;
import org.freeplane.core.io.IAttributeHandler;
import org.freeplane.core.io.IAttributeWriter;
import org.freeplane.core.io.ITreeWriter;
import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.TranslatedObject;
import org.freeplane.core.undo.IActor;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.filter.condition.ASelectableCondition;
import org.freeplane.features.map.IMapChangeListener;
import org.freeplane.features.map.INodeChangeListener;
import org.freeplane.features.map.ITooltipProvider;
import org.freeplane.features.map.MapChangeEvent;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeBuilder;
import org.freeplane.features.map.NodeChangeEvent;
import org.freeplane.features.map.NodeDeletionEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeMoveEvent;
import org.freeplane.features.map.NodeWriter;
import org.freeplane.features.mode.CombinedPropertyChain;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.IPropertyHandler;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.styles.ConditionalStyleModel.Item;

/**
 * @author Dimitry Polivaev
 * 28.09.2009
 */
public class LogicalStyleController implements IExtension {
// 	final private ModeController modeController;

	public static enum StyleOption{FOR_SELECTED_NODE, FOR_UNSELECTED_NODE, STYLES_ONLY, FOR_PREVIEW}

	private static final class PreviewStyles {
		final NodeModel node;
		final IStyle style;
		final List<IStyle> order;

		PreviewStyles(NodeModel node, IStyle style, Collection<IStyle> order) {
			this.node = node;
			this.style = style;
			this.order = Collections.unmodifiableList(new ArrayList<>(order));
		}
	}

	private static final class ActualStyleOrder extends LinkedHashSet<IStyle> {
		private static final long serialVersionUID = 1L;
		private Map<IStyle, StyleAssignmentSource> sources;

		void recordSource(IStyle style, StyleAssignmentSource source) {
			if (sources == null)
				sources = new HashMap<>();
			sources.put(style, source);
		}

		Map<IStyle, StyleAssignmentSource> assignmentSources() {
			return sources == null ? Collections.emptyMap() : Collections.unmodifiableMap(sources);
		}
	}

	private final ThreadLocal<PreviewStyles> previewStyles = new ThreadLocal<>();

    private static final int STYLE_TOOLTIP = 0;
	private WeakReference<NodeModel> cachedNode;
    private List<IStyle>  cachedStyles;
    private List<IStyle>  cachedStylesForSelectedNode;
	private Map<IStyle, StyleAssignmentSource> cachedAssignmentSources;
	final private CombinedPropertyChain<Collection<IStyle>, NodeModel> styleHandlers;

	public LogicalStyleController(ModeController modeController) {
//	    this.modeController = modeController;
		styleHandlers = new CombinedPropertyChain<Collection<IStyle>, NodeModel>(false);
		createBuilder();
		registerChangeListener();
		addStyleGetter(IPropertyHandler.NODE, new IPropertyHandler<Collection<IStyle>, NodeModel>() {
			public Collection<IStyle> getProperty(NodeModel node, LogicalStyleController.StyleOption option, Collection<IStyle> currentValue) {
				final MapStyleModel styleModel = MapStyleModel.getExtension(node.getMap());
				if (option == StyleOption.FOR_PREVIEW)
					addConditionalStyles(node, styleModel, currentValue, node, StyleAssignmentSource.NODE_CONDITIONAL);
				else
					add(node, styleModel, currentValue, new StyleNode(node), null);
				return currentValue;
			}
		});
		addStyleGetter(IPropertyHandler.STYLE, new IPropertyHandler<Collection<IStyle>, NodeModel>() {
			public Collection<IStyle> getProperty(NodeModel node, LogicalStyleController.StyleOption option, Collection<IStyle> currentValue) {
				MapModel map = node.getMap();
				if(! (map instanceof StyleMapModel)) {
					final MapStyleModel styleModel = MapStyleModel.getExtension(map);
					Collection<IStyle> condStyles = styleModel.getConditionalStyleModel().getStyles(node);
					addAll(node, styleModel, currentValue, condStyles, StyleAssignmentSource.MAP_CONDITIONAL);
				}
				return currentValue;
			}
		});
		addStyleGetter(IPropertyHandler.DEFAULT, new IPropertyHandler<Collection<IStyle>, NodeModel>() {
			public Collection<IStyle> getProperty(NodeModel node, LogicalStyleController.StyleOption option, Collection<IStyle> currentValue) {
			    if(! MapStyleModel.isDefaultStyleNode(node))
			        add(node, currentValue, MapStyleModel.DEFAULT_STYLE, null);
				return currentValue;
			}
		});
		modeController.addToolTipProvider(STYLE_TOOLTIP, new ITooltipProvider() {
			public String getTooltip(ModeController modeController, NodeModel node, Component view, TooltipTrigger tooltipTrigger) {
				if(!ResourceController.getResourceController().getBooleanProperty("show_styles_in_tooltip"))
					return null;
				final Iterator<IStyle> styles = getStyles(node, StyleOption.FOR_UNSELECTED_NODE).iterator();
				if(styles.hasNext())
					styles.next();
				final String label = TextUtils.getText("node_styles");
				return HtmlUtils.plainToHTML(label + ": " + getStyleNames(() -> styles, ", "));
			}
		});
	}

	protected Collection<IStyle> getResursively(NodeModel node, Collection<IStyle> collection) {
		final MapStyleModel styleModel = MapStyleModel.getExtension(node.getMap());
		Collection<IStyle> set = new LinkedHashSet<IStyle>();
		addAll(node, styleModel, set, collection, null);
		return set;
	}

	protected void addAll(NodeModel node, MapStyleModel styleModel, Collection<IStyle> currentValue,
	                      Collection<IStyle> collection, StyleAssignmentSource source) {
		for (IStyle styleKey : collection)
			add(node, styleModel, currentValue, styleKey, source);
	}

	public void add(NodeModel node, Collection<IStyle> currentValue, IStyle style, StyleAssignmentSource source) {
		final MapStyleModel styleModel = MapStyleModel.getExtension(node.getMap());
		add(node, styleModel, currentValue, style, source);
	}

	protected void add(NodeModel node, MapStyleModel styleModel, Collection<IStyle> currentValue,
	                   IStyle styleKey, StyleAssignmentSource source) {
		if (!currentValue.add(styleKey))
			return;
		if (source != null && currentValue instanceof ActualStyleOrder)
			((ActualStyleOrder) currentValue).recordSource(styleKey, source);
		final NodeModel styleNode = styleModel.getStyleNode(styleKey);
		if (styleNode == null)
			return;
		if (styleKey instanceof StyleNode) {
			final IStyle style = LogicalStyleModel.getStyle(styleNode);
			if (style != null)
				add(node, styleModel, currentValue, style, StyleAssignmentSource.EXPLICIT);
			if (styleNode == node)
				source = StyleAssignmentSource.NODE_CONDITIONAL;
		}
		addConditionalStyles(node, styleModel, currentValue, styleNode, source);
	}

	private void addConditionalStyles(NodeModel node, MapStyleModel styleModel, Collection<IStyle> currentValue,
	                                 NodeModel styleNode, StyleAssignmentSource source) {
		final ConditionalStyleModel conditionalStyleModel = styleNode.getExtension(ConditionalStyleModel.class);
		if (conditionalStyleModel != null) {
			Collection<IStyle> styles = conditionalStyleModel.getStyles(node);
			cachedNode = null;
			addAll(node, styleModel, currentValue, styles, source);
		}
	}

	private void registerChangeListener() {
		ModeController modeController = Controller.getCurrentModeController();
		final MapController mapController = modeController.getMapController();
		mapController.addMapChangeListener(new IMapChangeListener() {
			public void onPreNodeMoved(NodeMoveEvent nodeMoveEvent) {
				clearCache();
			}

			public void onPreNodeDelete(NodeDeletionEvent nodeDeletionEvent) {
				clearCache();
			}

			public void onNodeMoved(NodeMoveEvent nodeMoveEvent) {
				clearCache();
			}

			public void onNodeInserted(NodeModel parent, NodeModel child, int newIndex) {
				clearCache();
			}

			public void onNodeDeleted(NodeDeletionEvent nodeDeletionEvent) {
				clearCache();
			}

			public void mapChanged(MapChangeEvent event) {
				clearCache();
			}
		});
		mapController.addNodeChangeListener(new INodeChangeListener() {
			public void nodeChanged(NodeChangeEvent event) {
				clearCache();
			}
		});

    }

	private void createBuilder() {
		ModeController modeController = Controller.getCurrentModeController();
		final MapController mapController = modeController.getMapController();
		final ReadManager readManager = mapController.getReadManager();
		readManager.addAttributeHandler(NodeBuilder.XML_NODE, "STYLE_REF", new IAttributeHandler() {
			public void setAttribute(final Object node, final String value) {
				final LogicalStyleModel extension = LogicalStyleModel.createExtension((NodeModel) node);
				extension.setStyle(StyleFactory.create(value));
			}
		});
		readManager.addAttributeHandler(NodeBuilder.XML_NODE, "LOCALIZED_STYLE_REF", new IAttributeHandler() {
			public void setAttribute(final Object node, final String value) {
				final LogicalStyleModel extension = LogicalStyleModel.createExtension((NodeModel) node);
				extension.setStyle(StyleFactory.create(TranslatedObject.format(value)));
			}
		});
		final WriteManager writeManager = mapController.getWriteManager();
		writeManager.addAttributeWriter(NodeBuilder.XML_NODE, new IAttributeWriter() {
			public void writeAttributes(final ITreeWriter writer, final Object node, final String tag) {
				if(! NodeWriter.shouldWriteSharedContent(writer))
					return;
				final LogicalStyleModel extension = LogicalStyleModel.getExtension((NodeModel) node);
				if (extension == null) {
					return;
				}
				final IStyle style = extension.getStyle();
				if (style == null) {
					return;
				}
				final String value = StyleTranslatedObject.toKeyString(style);
				if (style instanceof StyleTranslatedObject) {
					writer.addAttribute("LOCALIZED_STYLE_REF", value);
				}
				else {
					writer.addAttribute("STYLE_REF", value);
				}
			}
		});
    }

	public static void install( final LogicalStyleController logicalStyleController) {
		final ModeController modeController = Controller.getCurrentModeController();
		modeController.addExtension(LogicalStyleController.class, logicalStyleController);
	}

	public static LogicalStyleController getController() {
		final ModeController modeController = Controller.getCurrentModeController();
		return getController(modeController);
	}

	public static LogicalStyleController getController(ModeController modeController) {
		return modeController.getExtension(LogicalStyleController.class);
    }
	public void refreshMapLaterUndoable(final MapModel map) {
		final IActor actor = new IActor() {
			@Override
			public boolean isReadonly() {
				return true;
			}

			public void undo() {
				refreshMapLater(map);
			}

			public String getDescription() {
				return "refreshMapLaterUndoable";
			}

			public void act() {
				refreshMapLater(map);
			}
		};
		Controller.getCurrentModeController().execute(actor, map);
	}

	private static Map<MapModel, Integer> mapsToRefresh = new HashMap<MapModel, Integer>();

	private void refreshMapLater(final MapModel map) {
		final Integer count = mapsToRefresh.get(map);
		if (count == null) {
			mapsToRefresh.put(map, 0);
		}
		else {
			mapsToRefresh.put(map, count + 1);
		}
		Controller.getCurrentController().getViewController().invokeLater(new Runnable() {
			public void run() {
				final Integer count = mapsToRefresh.get(map);
				if (count > 0) {
					mapsToRefresh.put(map, count - 1);
					return;
				}
				mapsToRefresh.remove(map);
			    final MapStyleModel extension = MapStyleModel.getExtension(map);
			    extension.refreshStyles();
				final MapController mapController = Controller.getCurrentModeController().getMapController();
				mapController.fireMapChanged(
				    new MapChangeEvent(this, map, MapStyle.MAP_STYLES, null, null));
			}
		});
	}

	public IStyle getFirstStyle(final NodeModel node){
		IStyle styleExplicitlyAssigned = LogicalStyleModel.getStyle(node);
		if(styleExplicitlyAssigned != null)
			return styleExplicitlyAssigned;
		final Collection<IStyle> styles = getStyles(node, StyleOption.FOR_UNSELECTED_NODE);
		boolean found = false;
		for(IStyle style:styles){
			if(found){
				return style;
			}
			if((style instanceof StyleNode)){
				found = true;
			}
		}
		return MapStyleModel.DEFAULT_STYLE;
	}

    /**
	 * Gets the styles for the given node in the order they are applied, i.e.,
	 * explicitly assigned (if any), node conditional (if any), map conditional (if any), automatic-level (if any), default.
	 * @param node the node to get styles for
	 * @param option the context in which the styles will be used — controls how the return list is reduced:
	 *                  FOR_UNSELECTED_NODE — the first element is a StyleNode representing the node itself;
	 *                  FOR_SELECTED_NODE — a StyleNode is the second element;
	 *                  STYLES_ONLY — no StyleNode
	 * @return an unmodifiable list of styles in the order they are applied
	 */
	public List<IStyle>  getStyles(final NodeModel node, StyleOption option) {
		if (option == StyleOption.FOR_PREVIEW) {
			final PreviewStyles preview = previewStyles.get();
			if (preview != null && preview.node == node)
				return preview.order;
			option = StyleOption.FOR_UNSELECTED_NODE;
		}
		if(cachedNode == null || !node.equals(cachedNode.get())) {
		    cachedStyles = null;
		    cachedNode = null;
		    final ActualStyleOrder order = new ActualStyleOrder();
		    cachedStyles = Collections.unmodifiableList(new ArrayList<>(styleHandlers.getProperty(node, option, order)));
		    cachedAssignmentSources = order.assignmentSources();
		    cachedNode = new WeakReference<NodeModel>(node);
		    List<IStyle> withSelectedNode = new ArrayList<>(cachedStyles.size() + 1);
		    withSelectedNode.add(MapStyleModel.SELECTION_STYLE);
		    withSelectedNode.addAll(cachedStyles);
		    cachedStylesForSelectedNode =  Collections.unmodifiableList(withSelectedNode);
		}
		return option == StyleOption.FOR_SELECTED_NODE ? cachedStylesForSelectedNode :
		    option == StyleOption.FOR_UNSELECTED_NODE ? cachedStyles :
		        cachedStylesForSelectedNode.subList(2, cachedStylesForSelectedNode.size())    ;
	}

	public Map<IStyle, StyleAssignmentSource> getAssignmentSources(NodeModel node) {
		getStyles(node, StyleOption.FOR_UNSELECTED_NODE);
		return cachedAssignmentSources;
	}

	public <T> T withStylesForPreview(NodeModel node, IStyle style, Supplier<T> read) {
		final MapStyleModel styleModel = MapStyleModel.getExtension(node.getMap());
		final Collection<IStyle> order = new LinkedHashSet<>();
		order.add(style);
		order.add(new StyleNode(node));
		final NodeModel styleNode = styleModel.getStyleNode(style);
		if (styleNode != null)
			addConditionalStyles(node, styleModel, order, styleNode, null);
		final Collection<IStyle> previewOrder = styleHandlers.getProperty(node, StyleOption.FOR_PREVIEW, order);
		final PreviewStyles previous = previewStyles.get();
		previewStyles.set(new PreviewStyles(node, style, previewOrder));
		try {
			return read.get();
		}
		finally {
			if (previous == null)
				previewStyles.remove();
			else
				previewStyles.set(previous);
		}
	}

	public boolean isPreviewedStyle(NodeModel node, IStyle style) {
		final PreviewStyles preview = previewStyles.get();
		return preview != null && preview.node == node && preview.style.equals(style);
	}

	public void moveConditionalStyleDown(final ConditionalStyleModel conditionalStyleModel, int index) {
	    conditionalStyleModel.moveDown(index);
    }

	public void moveConditionalStyleUp(final ConditionalStyleModel conditionalStyleModel, int index) {
	    conditionalStyleModel.moveUp(index);
    }

	public void moveConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, int toIndex) {
		conditionalStyleModel.move(index, toIndex);
	}

	public void addConditionalStyle(final ConditionalStyleModel conditionalStyleModel, boolean isActive,
                                    ASelectableCondition condition, IStyle style, boolean isLast) {
	    conditionalStyleModel.addCondition(isActive, condition, style, isLast);
    }

	public void insertConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, boolean isActive,
                                       ASelectableCondition condition, IStyle style, boolean isLast) {
	    conditionalStyleModel.insertCondition(index, isActive, condition, style, isLast);
    }

	public Item removeConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index) {
	    return conditionalStyleModel.removeCondition(index);
    }

	public void setActiveForConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, boolean isActive) {
		conditionalStyleModel.setActive(index, isActive);
	}

	public void setConditionForConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, ASelectableCondition condition) {
		conditionalStyleModel.setCondition(index, condition);
	}

	public void setStyleForConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, IStyle style) {
		conditionalStyleModel.setStyle(index, style);
	}

	public void setLastForConditionalStyle(final ConditionalStyleModel conditionalStyleModel, int index, boolean isLast) {
		conditionalStyleModel.setLast(index, isLast);
	}

	private void clearCache() {
	    cachedAssignmentSources = null;
	    cachedStyles = null;
	    cachedNode = null;
    }

	public IPropertyHandler<Collection<IStyle>, NodeModel> addStyleGetter(
		final Integer key,
		final IPropertyHandler<Collection<IStyle>, NodeModel> getter) {
		return styleHandlers.addGetter(key, getter);
	}

	public IPropertyHandler<Collection<IStyle>, NodeModel> removeStyleGetter(
		final Integer key,
		final IPropertyHandler<Collection<IStyle>, NodeModel> getter) {
		return styleHandlers.addGetter(key, getter);
	}

	public String getStyleNames(final Iterable<IStyle> styles, String separator) {
	    StringBuilder sb = new StringBuilder();
	    int i = 0;
	    for(IStyle style :styles){
	    	if(i > 0)
	    		sb.append(separator);
	    	sb.append(style.toString());
	    	i++;
	    }
	    return sb.toString();
    }

	public Collection<IStyle>  getConditionalMapStyles(final NodeModel node) {
		final MapStyleModel styleModel = MapStyleModel.getExtension(node.getMap());
		Collection<IStyle> condStyles = styleModel.getConditionalStyleModel().getStyles(node);
		clearCache();
		return getResursively(node, condStyles);
	}

	public Collection<IStyle>  getConditionalNodeStyles(final NodeModel node) {
		final Collection<IStyle> condStyles = new LinkedHashSet<IStyle>();
		IStyle style = LogicalStyleModel.getStyle(node);
		if(style != null){
			condStyles.add(style);
		}

		final ConditionalStyleModel conditionalStyleModel = node.getExtension(ConditionalStyleModel.class);
		if(conditionalStyleModel != null) {
			Collection<IStyle> styles = conditionalStyleModel.getStyles(node);
			clearCache();
			condStyles.addAll(styles);
		}
		final Collection<IStyle> all = getResursively(node, condStyles);
		if(style != null){
			all.remove(style);
		}
		return all;
	}

	public String getNodeStyleNames(NodeModel node, String separator) {
		return getStyleNames(getConditionalNodeStyles(node), separator);
    }

	public String getMapStyleNames(NodeModel node, String separator) {
		return getStyleNames(getConditionalMapStyles(node), separator);
    }

	public ConditionalStyleChecker conditionalStylesOf(NodeModel node) {
		return new ConditionalStyleChecker(MapStyleModel.getExtension(node.getMap()).getConditionalStyleModel(),
		        node.getExtension(ConditionalStyleModel.class));
	}
}
