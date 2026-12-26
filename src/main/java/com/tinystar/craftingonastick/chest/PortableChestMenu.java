/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Generic chest menu that supports rows beyond vanilla's six-row limit. */
public class PortableChestMenu extends AbstractContainerMenu {
	private final Container container;
	private final PortableChestLayout layout;

	/** Client-side constructor: only the slot count is synced in the open-screen payload. */
	public PortableChestMenu(int syncId, Inventory playerInventory, int size) {
		this(syncId, playerInventory, new SimpleContainer(size), size);
	}

	public PortableChestMenu(int syncId, Inventory playerInventory, Container container, int size) {
		super(PortableChestManager.PORTABLE_CHEST_MENU, syncId);
		this.container = container;
		this.layout = PortableChestLayout.of(size);

		container.startOpen(playerInventory.player);
		for (int index = 0; index < size; index++) {
			this.addSlot(new Slot(container, index, layout.slotX(index), layout.slotY(index)));
		}

		int inventoryX = layout.inventoryX();
		int playerInventoryY = layout.inventoryY();
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				this.addSlot(new Slot(playerInventory, 9 + row * 9 + column,
						inventoryX + column * 18, playerInventoryY + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			this.addSlot(new Slot(playerInventory, column,
					inventoryX + column * 18, playerInventoryY + 58));
		}

		if (container instanceof PortableChestContainer) {
			PortableChestManager.attachMenu(playerInventory.player, this);
		}
	}

	public PortableChestLayout getLayout() {
		return layout;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int chestSlots = layout.size();
		if (index < chestSlots) {
			if (!this.moveItemStackTo(stack, chestSlots, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (!this.moveItemStackTo(stack, 0, chestSlots, false)) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		container.stopOpen(player);
		if (container instanceof PortableChestContainer) {
			PortableChestManager.close(player);
		}
	}
}
