/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.client;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasConfig;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.item.CoasItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;

public class CoasFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		CoasConfig.load();
		for (KeyMapping keyMapping : CoasKeyMappings.LIST) {
			KeyBindingHelper.registerKeyBinding(keyMapping);
		}
		ClientTickEvents.START_CLIENT_TICK.register(CoasClient::tick);
		MenuScreens.register(PortableChestManager.PORTABLE_CHEST_MENU, PortableChestScreen::new);
		registerItemProperties();
	}

	private static void registerItemProperties() {
		ItemProperties.register(CoasItems.BREWING_STAND.get(), Coas.id("working"),
				(stack, level, entity, seed) -> {
					Integer state = stack.get(CoasComponents.VISUAL_STATE);
					return state != null && state >= 2 ? 1.0F : 0.0F;
				});
		ItemProperties.register(CoasItems.BREWING_STAND.get(), Coas.id("bottled"),
				(stack, level, entity, seed) -> {
					Integer state = stack.get(CoasComponents.VISUAL_STATE);
					return state != null && state >= 1 ? 1.0F : 0.0F;
				});
		for (var handle : new CoasItems.Handle[]{CoasItems.FURNACE, CoasItems.BLAST_FURNACE, CoasItems.SMOKER}) {
			ItemProperties.register(handle.get(), Coas.id("working"),
					(stack, level, entity, seed) -> {
						Integer state = stack.get(CoasComponents.VISUAL_STATE);
						return state != null && state > 0 ? 1.0F : 0.0F;
					});
		}
	}
}
