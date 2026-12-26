/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick;

import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.integration.CoasIntegrations;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class CoasUtils {
	private CoasUtils() {}

	/** How long a player keeps being scanned every tick after a portable device was last seen. */
	private static final int ACTIVE_WINDOW_TICKS = 6;
	/** While a player carries nothing portable, re-check only this often. */
	private static final int IDLE_SCAN_INTERVAL = 20;

	private record CachedScan(int tick, List<Ref<ItemStack>> refs) {}

	private static final Map<java.util.UUID, CachedScan> SCANS = new java.util.concurrent.ConcurrentHashMap<>();
	private static final Map<java.util.UUID, Integer> LAST_PORTABLE = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * Keeps scanning every tick for a short while after a portable device was seen, so a stand
	 * that is still carried never silently stops ticking.
	 */
	public static void notePortable(Player player) {
		LAST_PORTABLE.put(player.getUUID(), player.tickCount);
	}

	/** Cached, always performed if not computed yet this tick. Used by validity checks. */
	public static List<Ref<ItemStack>> inventoryShared(Player player) {
		int tick = player.tickCount;
		CachedScan cached = SCANS.get(player.getUUID());
		if (cached != null && cached.tick() == tick) {
			return cached.refs();
		}
		List<Ref<ItemStack>> refs = getFullInventory(player);
		SCANS.put(player.getUUID(), new CachedScan(tick, refs));
		return refs;
	}

	/**
	 * Like {@link #inventoryShared(Player)} but returns {@code null} when the player provably
	 * carries nothing portable, letting every manager skip the tick entirely.
	 */
	public static List<Ref<ItemStack>> inventorySharedIfRelevant(Player player) {
		Integer last = LAST_PORTABLE.get(player.getUUID());
		boolean hot = last != null && player.tickCount - last <= ACTIVE_WINDOW_TICKS;
		if (!hot && player.tickCount % IDLE_SCAN_INTERVAL != 0) {
			return null;
		}
		return inventoryShared(player);
	}

	/** Drop cached state when a player leaves. */
	public static void forget(Player player) {
		SCANS.remove(player.getUUID());
		LAST_PORTABLE.remove(player.getUUID());
	}

	public static Optional<Ref<ItemStack>> searchInventory(Player player, Item item) {
		return searchInventory(player, item, stack -> true);
	}

	public static Optional<Ref<ItemStack>> searchInventory(Player player, Item item, Predicate<ItemStack> filter) {
		List<Ref<ItemStack>> inventory = getFullInventory(player);
		for (Ref<ItemStack> ref : inventory) {
			ItemStack invStack = ref.get();
			if (!invStack.isEmpty() && invStack.getItem() == item && filter.test(invStack)) {
				return Optional.of(ref);
			}
		}
		return Optional.empty();
	}

	public static List<Ref<ItemStack>> getFullInventory(Player player) {
		List<Ref<ItemStack>> result = new ArrayList<>();
		var inventory = player.getInventory();
		Ref.forEveryIndex(
				inventory::getItem,
				inventory::setItem,
				inventory.getContainerSize(),
				result
		);
		for (var extender : CoasIntegrations.INVENTORY_EXTENDERS) {
			extender.get(player, result);
		}
		return result;
	}
}
