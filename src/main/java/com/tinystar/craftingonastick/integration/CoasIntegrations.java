/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.Coas;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** Holds optional-mod integrations; loaded reflectively so the mod runs without them. */
public final class CoasIntegrations {
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/integrations");

	public static final List<IInventoryExtender> INVENTORY_EXTENDERS = new ArrayList<>();

	private CoasIntegrations() {}

	public static void init() {
		if (FabricLoader.getInstance().isModLoaded("trinkets")) {
			try {
				Class<?> clazz = Class.forName("com.tinystar.craftingonastick.integration.TrinketsIntegration");
				IInventoryExtender extender = (IInventoryExtender) clazz.getField("INSTANCE").get(null);
				INVENTORY_EXTENDERS.add(extender);
				clazz.getMethod("onInitialize").invoke(null);
				LOGGER.info("Trinkets integration enabled");
			} catch (Throwable t) {
				LOGGER.warn("Failed to enable Trinkets integration", t);
			}
		} else {
			LOGGER.info("Trinkets not present, portable tools stay inventory-only outside Accessories");
		}

		if (FabricLoader.getInstance().isModLoaded("accessories")) {
			try {
				Class<?> clazz = Class.forName("com.tinystar.craftingonastick.integration.AccessoriesIntegration");
				IInventoryExtender extender = (IInventoryExtender) clazz.getField("INSTANCE").get(null);
				INVENTORY_EXTENDERS.add(extender);
				clazz.getMethod("onInitialize").invoke(null);
				LOGGER.info("Accessories integration enabled");
			} catch (Throwable t) {
				LOGGER.warn("Failed to enable Accessories integration", t);
			}
		} else {
			LOGGER.info("Accessories not present, portable tools stay inventory-only outside Trinkets");
		}
	}
}
