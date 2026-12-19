package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.Color;
import java.awt.Font;

import org.freeplane.api.Dash;
import org.freeplane.features.cloud.CloudShape;
import org.freeplane.features.nodestyle.NodeStyleShape;

public class StyleLook {
	public final Color background;
	public final Color cloudColor;
	public final CloudShape cloudShape;
	public final Color foreground;
	public final Color border;
	public final Font font;
	public final NodeStyleShape shape;
	public final StyleEdge edge;
	public final float borderWidth;
	public final Dash borderDash;

	public StyleLook(Color background, Color foreground, Color border, Font font, NodeStyleShape shape,
	                 StyleEdge edge, float borderWidth, Dash borderDash, Color cloudColor, CloudShape cloudShape) {
		this.background = background;
		this.cloudColor = cloudColor;
		this.cloudShape = cloudShape;
		this.foreground = foreground;
		this.border = border;
		this.font = font;
		this.shape = shape;
		this.edge = edge;
		this.borderWidth = borderWidth;
		this.borderDash = borderDash;
	}
}
