/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Server-side container backed by the per-id {@code chest.dat} file. */
public class PortableChestContainer implements Container {
	private final String id;
	private final PortableChestTier tier;
	private final RegistryAccess registryAccess;
	private final NonNullList<ItemStack> items;
	private boolean dirty;

	public PortableChestContainer(String id, PortableChestTier tier, RegistryAccess registryAccess) {
		this.id = id;
		this.tier = tier;
		this.registryAccess = registryAccess;
		this.items = NonNullList.withSize(tier.capacity, ItemStack.EMPTY);
	}

	public String id() {
		return id;
	}

	public PortableChestTier tier() {
		return tier;
	}

	public RegistryAccess registryAccess() {
		return registryAccess;
	}

	public boolean isDirty() {
		return dirty;
	}

	public void markClean() {
		dirty = false;
	}

	public List<ItemStack> itemsSnapshot() {
		return items.stream().map(ItemStack::copy).toList();
	}

	public void restore(List<ItemStack> saved) {
		for (int i = 0; i < items.size(); i++) {
			items.set(i, i < saved.size() ? saved.get(i) : ItemStack.EMPTY);
		}
		dirty = false;
	}

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = ContainerHelper.removeItem(items, slot, amount);
		if (!result.isEmpty()) {
			dirty = true;
		}
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack result = ContainerHelper.takeItem(items, slot);
		if (!result.isEmpty()) {
			dirty = true;
		}
		return result;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		if (!tier.unlimitedStacks && stack.getCount() > getMaxStackSize()) {
			stack.setCount(getMaxStackSize());
		}
		dirty = true;
	}

	/**
	 * AvaritiaNeo's {@code SlotInfinity} asks the backing container for its limit, so raising it
	 * here is what lets the portable infinity chest keep oversized stacks in its own GUI.
	 */
	@Override
	public int getMaxStackSize() {
		return tier.unlimitedStacks ? Integer.MAX_VALUE : Container.super.getMaxStackSize();
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return tier.unlimitedStacks
				? Math.max(Integer.MAX_VALUE, stack.getMaxStackSize())
				: Container.super.getMaxStackSize(stack);
	}

	@Override
	public void setChanged() {
		dirty = true;
	}

	@Override
	public boolean stillValid(Player player) {
		return PortableChestManager.playerHasChest(player, id);
	}

	@Override
	public void clearContent() {
		items.clear();
		dirty = true;
	}
}
