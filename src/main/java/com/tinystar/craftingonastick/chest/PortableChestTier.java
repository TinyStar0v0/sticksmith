/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

import net.minecraft.resources.ResourceLocation;

/** Chest tiers that get a portable counterpart. */
public enum PortableChestTier {
	COPPER("copper", 45, "ironchest", false),
	IRON("iron", 54, "ironchest", false),
	SILVER("silver", 72, "ironchest", false),
	GOLD("gold", 81, "ironchest", false),
	DIAMOND("diamond", 108, "ironchest", false),
	EMERALD("emerald", 108, "ironchest", false),
	CRYSTAL("crystal", 108, "ironchest", false),
	OBSIDIAN("obsidian", 108, "ironchest", false),
	NETHERITE("netherite", 126, "ironchest", false),
	/**
	 * AvaritiaNeo's Infinity Chest: a 12 x 25 grid whose slots accept oversized stacks, so its
	 * "infinite" storage comes from the amount per stack rather than from extra slots.
	 */
	INFINITY("infinity", 300, "avaritia", true),
	/**
	 * The plain vanilla chest. Unlike the others it needs no mod, so it is registered statically by
	 * {@code CoasItems} and opens our own {@code ChestMenu}, which already looks like vanilla.
	 */
	CHEST("chest", 27, "minecraft", false);

	public final String id;
	public final int capacity;
	public final String namespace;
	/** True when slots may hold more than the container limit, i.e. AvaritiaNeo semantics. */
	public final boolean unlimitedStacks;

	PortableChestTier(String id, int capacity, String namespace, boolean unlimitedStacks) {
		this.id = id;
		this.capacity = capacity;
		this.namespace = namespace;
		this.unlimitedStacks = unlimitedStacks;
	}

	public String sourceItemPath() {
		// The vanilla chest is simply "chest"; every other tier follows "<tier>_chest".
		return "chest".equals(id) ? id : id + "_chest";
	}

	public ResourceLocation sourceItemId() {
		return ResourceLocation.fromNamespaceAndPath(namespace, sourceItemPath());
	}

	public String portableItemPath() {
		return "chest".equals(id) ? "portable_chest" : "portable_" + id + "_chest";
	}

	public int rows() {
		return capacity / 9;
	}
}
