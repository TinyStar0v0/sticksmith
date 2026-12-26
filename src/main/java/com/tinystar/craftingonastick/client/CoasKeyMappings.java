/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

import java.util.List;

public final class CoasKeyMappings {
	private CoasKeyMappings() {}

	public static final KeyMapping OPEN_WHEEL_KEY = new KeyMapping(
			"key." + com.tinystar.craftingonastick.Coas.MID + ".open_wheel",
			InputConstants.Type.KEYSYM,
			InputConstants.KEY_V,
			"key.categories.inventory"
	);

	public static final List<KeyMapping> LIST = List.of(OPEN_WHEEL_KEY);
}
