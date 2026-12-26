/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.util;

import com.tinystar.craftingonastick.integration.AvaritiaCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.Container;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Places the real block behind a portable device and moves the device's stored contents
 * into the resulting block entity, so a full portable chest becomes a full chest instead
 * of spilling everything on the floor.
 */
public final class PortablePlacement {
	private PortablePlacement() {}

	public static InteractionResult placeWithContents(UseOnContext context, Block block,
			List<ItemStack> contents, Runnable onSuccess) {
		Player player = context.getPlayer();
		return place(context, block, (level, pos) -> {
			Container container = effectiveContainer(level.getBlockEntity(pos));
			if (container == null) {
				// The placed block has no inventory (e.g. a crafting table grid): keep the items
				// in the player's hands rather than dropping them on the ground.
				giveBack(contents, player);
				return;
			}
			int size = container.getContainerSize();
			for (int i = 0; i < contents.size(); i++) {
				ItemStack stack = contents.get(i);
				if (stack.isEmpty()) {
					continue;
				}
				if (i < size) {
					container.setItem(i, stack);
				} else {
					giveBack(List.of(stack), player);
				}
			}
			container.setChanged();
			level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
		}, onSuccess);
	}

	/** Same placement, but the caller decides how the freshly placed block entity is filled. */
	public static InteractionResult placeWithFiller(UseOnContext context, Block block,
			BiConsumer<Level, BlockPos> filler, Runnable onSuccess) {
		return place(context, block, filler, onSuccess);
	}

	private static InteractionResult place(UseOnContext context, Block block,
			BiConsumer<Level, BlockPos> filler, Runnable onSuccess) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (level.isClientSide || player == null || block == null) {
			return InteractionResult.PASS;
		}

		Item blockItem = block.asItem();
		if (!(blockItem instanceof BlockItem vanillaItem)) {
			return InteractionResult.PASS;
		}

		BlockPos clicked = context.getClickedPos();
		BlockPos against = clicked.relative(context.getClickedFace());

		// Let vanilla decide orientation, replaceability, collision and consumption.
		InteractionResult result = vanillaItem.place(new BlockPlaceContext(context));
		if (!result.consumesAction()) {
			return result;
		}

		BlockPos target = null;
		if (level.getBlockState(clicked).is(block)) {
			target = clicked;
		} else if (level.getBlockState(against).is(block)) {
			target = against;
		}

		if (target != null && filler != null) {
			filler.accept(level, target);
		}
		if (onSuccess != null) {
			onSuccess.run();
		}
		return result;
	}

	/**
	 * The container of a freshly placed block entity, including the AvaritiaNeo devices that keep
	 * their items in a field rather than implementing {@link Container} themselves.
	 */
	@Nullable
	private static Container effectiveContainer(BlockEntity blockEntity) {
		if (blockEntity == null) {
			return null;
		}
		Container avaritia = AvaritiaCompat.inventoryOf(blockEntity);
		if (avaritia != null) {
			return avaritia;
		}
		return blockEntity instanceof Container container ? container : null;
	}

	private static void giveBack(List<ItemStack> stacks, Player player) {
		for (ItemStack stack : stacks) {
			if (stack.isEmpty()) {
				continue;
			}
			if (!player.getInventory().add(stack)) {
				Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), stack);
			}
		}
	}
}
