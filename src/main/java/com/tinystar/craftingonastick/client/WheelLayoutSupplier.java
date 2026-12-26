/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.client;

import java.util.function.IntFunction;

public interface WheelLayoutSupplier extends IntFunction<WheelPolygon[]> {
	String getSerializedName();
}
