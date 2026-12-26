/*
 * Crafting on a Stick: Fabric - an unofficial Fabric port of
 * "Crafting on a Stick" by OfekN_ (https://github.com/OfekN-mods/crafting-on-a-stick).
 *
 * Derived work, licensed under the GNU General Public License v3.0 or later.
 * See LICENSE and NOTICE at the repository root.
 */
package com.tinystar.craftingonastick;

import net.minecraft.resources.ResourceLocation;

public final class Coas {
	private Coas() {}

	public static final String MID = "sticksmith";

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MID, path);
	}
}
