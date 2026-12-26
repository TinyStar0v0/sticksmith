/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.api.Ref;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Adds extra ItemStack slots (e.g. accessory slots) to the "full inventory" view. */
public interface IInventoryExtender {
	void get(Player player, List<Ref<ItemStack>> result);
}
