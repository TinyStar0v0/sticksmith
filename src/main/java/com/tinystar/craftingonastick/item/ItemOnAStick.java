/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 *
 * MC 1.21.1 adaptation: InteractionResult.heldItemTransformedTo does not exist yet,
 * so the ItemStack held by the player is mutated in place (the server syncs the
 * slot through the regular inventory update anyway).
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.util.PortablePlacement;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A workbench device on a stick: right-click (or pick it on the wheel) to open its menu. */
public class ItemOnAStick extends Item implements IWheelItem {
	private final MenuProvider menuProvider;
	private final Component templateName;
	private final Block block;

	public ItemOnAStick(Properties properties, Block block, String containerKey, MinecraftMenuBuilder builder) {
		super(properties);
		this.block = block;
		this.menuProvider = new SimpleMenuProvider(
				(id, inv, player) -> builder.create(id, inv, new DummyContainerLevelAccess(player)),
				Component.translatable(containerKey)
		);
		Component blockName = block.getName();
		this.templateName = Component.translatable("item." + Coas.MID + ".template", blockName);
	}

	@Override
	public Component getName(ItemStack stack) {
		// Resolve the description ID only after registry assignment. Calling
		// getDescriptionId() in the constructor would fall back to minecraft:air.
		return Component.translatable(this.getDescriptionId(), templateName);
	}

	protected final Block getBlock() {
		return block;
	}

	/**
	 * Wraps the plain menu provider so that contents saved on the stack (if any)
	 * are placed back into the freshly created menu before it is shown.
	 */
	protected MenuProvider createMenuProviderWrapper(ItemContainerContents contents) {
		if (contents == null || contents == ItemContainerContents.EMPTY) {
			return menuProvider;
		}
		return new MenuProvider() {
			@Override
			public Component getDisplayName() {
				return menuProvider.getDisplayName();
			}

			@Override
			public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
				AbstractContainerMenu result = menuProvider.createMenu(containerId, playerInventory, player);
				if (result == null) {
					return null;
				}
				List<ItemStack> contentsList = contents.stream().toList();
				for (int i = 0; i < contentsList.size(); i++) {
					if (result.isValidSlotIndex(i)) {
						result.setItem(i, 0, contentsList.get(i));
					}
				}
				return result;
			}
		};
	}

	/** Server-side: open this station's menu, moving saved contents into it. */
	public void openContainer(Player player, ItemStack stack) {
		// The client should not send the wheel packet while a container is open,
		// but guard against desync anyway.
		if (player.hasContainerOpen()) {
			return;
		}
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		stack.remove(DataComponents.CONTAINER);
		player.openMenu(createMenuProviderWrapper(contents));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResultHolder.pass(ItemStack.EMPTY);
		}
		ItemStack stack = player.getItemInHand(hand);
		openContainer(player, stack);
		return InteractionResultHolder.success(stack);
	}

	@Override
	public void onWheelAction(Player player, Ref<ItemStack> stackRef) {
		openContainer(player, stackRef.get());
		// Components were removed in place; push the reference so accessory-slot
		// inventories notice the change and sync it.
		stackRef.set(stackRef.get());
	}

	/**
	 * Sneak + right-click against a block places the real block and carries the stored
	 * contents into it, instead of opening the portable menu.
	 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!context.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		if (level.isClientSide) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		if (player == null || stack.isEmpty() || stack.getItem() != this) {
			return InteractionResult.PASS;
		}
		return PortablePlacement.placeWithContents(
				context, getBlock(), storedContents(player, stack), () -> afterPlaced(player, stack));
	}

	/** Slot-aligned contents currently stored in this device. */
	protected List<ItemStack> storedContents(Player player, ItemStack stack) {
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		return contents == null ? List.of() : contents.stream().toList();
	}

	/** Called once the block is placed: forget the stored data so it cannot duplicate. */
	protected void afterPlaced(Player player, ItemStack stack) {
		stack.remove(DataComponents.CONTAINER);
	}
}
