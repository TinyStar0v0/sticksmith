/*
 * Native Accessories integration for Crafting on a Stick: Fabric.
 * GPL-3.0-or-later, see LICENSE / NOTICE.
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.item.CoasItems;
import io.wispforest.accessories.api.AccessoriesAPI;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.Accessory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Exposes the data-driven Accessories slot to the portable-tool wheel. */
public enum AccessoriesIntegration implements IInventoryExtender {
	INSTANCE;

	private static final String SLOT_NAME = "portable_tools";

	/** Called reflectively from CoasIntegrations once Accessories is known to be present. */
	public static void onInitialize() {
		for (CoasItems.Entry entry : CoasItems.all()) {
			AccessoriesAPI.registerAccessory(entry.item(), new Accessory() {
				@Override
				public boolean canEquipFromUse(ItemStack stack) {
					// Right-click must open the tool, never swap it with an equipped accessory.
					return false;
				}
			});
		}
	}

	@Override
	public void get(Player player, List<Ref<ItemStack>> result) {
		AccessoriesCapability capability = AccessoriesCapability.get(player);
		if (capability == null) {
			return;
		}

		var container = capability.getContainers().get(SLOT_NAME);
		if (container == null) {
			return;
		}

		var accessories = container.getAccessories();
		Ref.forEveryIndex(
				accessories::getItem,
				accessories::setItem,
				accessories.getContainerSize(),
				result
		);
	}
}
