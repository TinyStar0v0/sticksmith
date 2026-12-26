/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Vector2f;

/** A selection area of the wheel (a convex, CPU-generated polygon around the screen centre). */
public record WheelPolygon(Vector2f[] points, Vector2f center) {

	/**
	 * 1.21.1 port: instead of upstream's queued render state, fill the polygon immediately
	 * through the GuiGraphics buffer source. The point order upstream produces
	 * (forward arc + mirrored return arc) lets the same ring-strip triangulation work:
	 * quads (i, i+1, n-2-i, n-1-i) tile the whole shape without overlap.
	 */
	public void fill(GuiGraphics graphics, int color) {
		var pose = graphics.pose().last().pose();
		// RenderType.gui(): translucent blend, no depth test, no culling - same state
		// vanilla GuiGraphics.fill renders with.
		var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
		int n = points.length;
		for (int i = 0; 2 * i + 4 <= n; i++) {
			Vector2f a = points[i];
			Vector2f b = points[i + 1];
			Vector2f c = points[n - i - 2];
			Vector2f d = points[n - i - 1];
			buffer.addVertex(pose, a.x, a.y, 0.0F).setColor(color);
			buffer.addVertex(pose, b.x, b.y, 0.0F).setColor(color);
			buffer.addVertex(pose, c.x, c.y, 0.0F).setColor(color);
			buffer.addVertex(pose, d.x, d.y, 0.0F).setColor(color);
		}
		graphics.bufferSource().endBatch(RenderType.gui());
	}

}
