/*
 * Trinkets (accessory-slot mod) integration for Crafting on a Stick: Fabric.
 * GPL-3.0-or-later, see LICENSE / NOTICE.
 *
 * This class must only be touched when the "trinkets" mod is loaded.
 * Portable tools are used from the accessory slot through the selection wheel
 * (V key), exactly like the Curios integration of the original mod; Trinkets
 * itself provides no use-while-equipped hook.
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.item.CoasItems;
import dev.emi.trinkets.api.Trinket;
import dev.emi.trinkets.api.TrinketInventory;
import dev.emi.trinkets.api.TrinketsApi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

public enum TrinketsIntegration implements IInventoryExtender {
	INSTANCE;

	/** Called reflectively from CoasIntegrations once Trinkets is known to be present. */
	public static void onInitialize() {
		// Mark every portable tool as a trinket. Which slots accept them is
		// data-driven (data/trinkets/tags/item/chest/portable_tools.json).
		for (CoasItems.Entry entry : CoasItems.all()) {
			TrinketsApi.registerTrinket(entry.item(), new Trinket() {});
		}
	}

	@Override
	public void get(Player player, List<Ref<ItemStack>> result) {
		TrinketsApi.getTrinketComponent(player).ifPresent(component -> {
			for (Map<String, TrinketInventory> group : component.getInventory().values()) {
				for (TrinketInventory inventory : group.values()) {
					Ref.forEveryIndex(
							inventory::getItem,
							inventory::setItem,
							inventory.getContainerSize(),
							result
					);
				}
			}
		});
	}
}
