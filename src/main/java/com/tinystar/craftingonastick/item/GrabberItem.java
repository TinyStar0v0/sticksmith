/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.brewing.CoasBrewing;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import com.tinystar.craftingonastick.chest.PortableChestTier;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.furnace.CoasFurnaces;
import com.tinystar.craftingonastick.integration.AvaritiaCompat;
import com.tinystar.craftingonastick.integration.IronChestsCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.Container;

import java.util.ArrayList;
import java.util.List;

/**
 * The grabber: right-click one of our placeable devices in the world to pull it back into
 * its portable form, keeping everything inside it.
 *
 * It is a plain hand-held tool - intentionally not a wheel item and not equippable in the
 * Trinkets / Accessories portable-tool slot.
 */
public class GrabberItem extends Item {
	private enum Kind { STATION, BREWING, FURNACE, CHEST, EXTREME }

	private record Target(Item portableItem, Kind kind, PortableChestTier chestTier) {}

	/**
	 * The inventory to move out of a block entity. AvaritiaNeo's chest and extreme crafting table
	 * keep their items in a field instead of implementing {@link Container}, so without this their
	 * contents would silently be left behind (and then dropped, duplicating the portable item).
	 */
	@Nullable
	private static Container effectiveInventory(BlockEntity blockEntity) {
		if (blockEntity == null) {
			return null;
		}
		Container avaritia = AvaritiaCompat.inventoryOf(blockEntity);
		if (avaritia != null) {
			return avaritia;
		}
		return blockEntity instanceof Container container ? container : null;
	}

	public GrabberItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (level.isClientSide) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		if (player == null || player.getCooldowns().isOnCooldown(this)) {
			return InteractionResult.PASS;
		}

		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (!level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		Target target = findTarget(state.getBlock());
		if (target == null) {
			return InteractionResult.PASS;
		}

		// A double chest shares one inventory with its partner; refuse rather than duping.
		if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			return InteractionResult.PASS;
		}

		BlockEntity blockEntity = level.getBlockEntity(pos);
		Container inventory = effectiveInventory(blockEntity);
		List<ItemStack> contents = inventory != null ? snapshot(inventory) : List.of();

		ItemStack result = new ItemStack(target.portableItem());
		storeContents(player, target, result, contents, blockEntity);

		// Empty the block BEFORE removing it: some chest/furnace blocks drop their contents on
		// removal regardless of destroyBlock's drop flag, which would duplicate everything.
		if (inventory != null) {
			inventory.clearContent();
			inventory.setChanged();
		}

		if (!player.getInventory().add(result)) {
			Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), result);
		}
		// No drops: everything the block held has already been moved into the portable item.
		level.destroyBlock(pos, false, player);
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7F,
				(level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F);
		player.getCooldowns().addCooldown(this, 10);

		ItemStack held = context.getItemInHand();
		held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context,
			List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.sticksmith.grabber").withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, context, tooltip, flag);
	}

	private static List<ItemStack> snapshot(Container container) {
		List<ItemStack> copy = new ArrayList<>(container.getContainerSize());
		for (int i = 0; i < container.getContainerSize(); i++) {
			ItemStack stack = container.getItem(i);
			copy.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return copy;
	}

	private static void storeContents(Player player, Target target, ItemStack portable,
			List<ItemStack> contents, BlockEntity blockEntity) {
		switch (target.kind()) {
			case BREWING -> {
				int brewTime = 0;
				int fuel = 0;
				if (blockEntity instanceof BrewingStandBlockEntity stand) {
					brewTime = stand.brewTime;
					fuel = stand.fuel;
				}
				CoasBrewing.storeGrabbed(player, portable, contents, brewTime, fuel);
			}
			case FURNACE -> {
				int litTime = 0;
				int litDuration = 0;
				int cookingProgress = 0;
				int cookingTotalTime = 200;
				if (blockEntity instanceof AbstractFurnaceBlockEntity furnace) {
					litTime = furnace.litTime;
					litDuration = furnace.litDuration;
					cookingProgress = furnace.cookingProgress;
					cookingTotalTime = furnace.cookingTotalTime;
				}
				CoasFurnaces.storeGrabbed(player, portable,
						((PortableFurnaceItem) portable.getItem()).getKind(), contents,
						litTime, litDuration, cookingProgress, cookingTotalTime);
			}
			case CHEST -> PortableChestManager.storeGrabbed(player, portable, target.chestTier(), contents);
			case STATION -> portable.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
			case EXTREME -> portable.set(CoasComponents.EXTREME_MATRIX, contents);
		}
	}

	private static Target findTarget(Block block) {
		if (block == Blocks.CHEST) {
			// The double-chest guard above still applies: two halves share one inventory.
			return new Target(CoasItems.PORTABLE_CHEST.get(), Kind.CHEST, PortableChestTier.CHEST);
		}
		for (IronChestsCompat.Entry entry : IronChestsCompat.entries()) {
			if (Block.byItem(entry.sourceItem()) == block) {
				return new Target(entry.item(), Kind.CHEST, entry.tier());
			}
		}
		for (AvaritiaCompat.ChestEntry entry : AvaritiaCompat.chestEntries()) {
			if (Block.byItem(entry.sourceItem()) == block) {
				return new Target(entry.item(), Kind.CHEST, entry.tier());
			}
		}
		for (AvaritiaCompat.TableEntry entry : AvaritiaCompat.tableEntries()) {
			if (Block.byItem(entry.sourceItem()) == block) {
				return new Target(entry.item(), Kind.EXTREME, null);
			}
		}
		for (CoasItems.Entry entry : CoasItems.all()) {
			Item item = entry.item();
			if (item instanceof PortableFurnaceItem furnaceItem) {
				if (furnaceItem.getKind().block == block) {
					return new Target(item, Kind.FURNACE, null);
				}
			} else if (item instanceof PortableBrewingStandItem) {
				if (item instanceof ItemOnAStick stick && stick.getBlock() == block) {
					return new Target(item, Kind.BREWING, null);
				}
			} else if (item instanceof ItemOnAStick stick) {
				if (stick.getBlock() == block) {
					return new Target(item, Kind.STATION, null);
				}
			}
		}
		return null;
	}
}
