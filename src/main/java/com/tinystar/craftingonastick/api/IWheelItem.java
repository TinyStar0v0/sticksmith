/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.api;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Items that show up in the selection wheel (bound to the V key by default).
 * When the player picks the item on the wheel, {@link #onWheelAction} runs server-side.
 */
public interface IWheelItem {
	/**
	 * Called server-side when the player selects this item from the wheel.
	 *
	 * @param player   the player who selected this item
	 * @param stackRef live reference to the ItemStack in one of the player's inventories
	 */
	void onWheelAction(Player player, Ref<ItemStack> stackRef);

	/**
	 * Representative stack used for grouping/display in the wheel.
	 * Items whose representatives compare equal (item + components) are shown once.
	 */
	default ItemStack getWheelRepresentative(Player player, ItemStack stack) {
		return stack.getCount() == 1 ? stack : stack.copyWithCount(1);
	}
}
