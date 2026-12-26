/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * An ender chest you can open without placing one.
 *
 * <p>Like vanilla's ender chest block, this opens the player's own
 * {@link Player#getEnderChestInventory()} through the plain three-row chest menu, so the contents
 * are shared with every ender chest in the world and are saved with the player. There is no
 * per-item id and nothing under {@code config/} - deliberately, since a private copy would stop it
 * being an ender chest.
 */
public class PortableEnderChestItem extends Item implements IWheelItem {

	public PortableEnderChestItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable(this.getDescriptionId(),
				Component.translatable("item." + Coas.MID + ".template",
						net.minecraft.world.level.block.Blocks.ENDER_CHEST.getName()));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResultHolder.success(stack);
		}
		openBin(player);
		return InteractionResultHolder.success(stack);
	}

	/** Server-side: the vanilla ender chest screen over the player's shared ender inventory. */
	public void openBin(Player player) {
		if (player.hasContainerOpen()) {
			return;
		}
		player.openMenu(new SimpleMenuProvider(
				(syncId, inventory, p) -> ChestMenu.threeRows(syncId, inventory, p.getEnderChestInventory()),
				Component.translatable("container.enderchest")));
		Level level = player.level();
		level.playSound(null, player.blockPosition(), SoundEvents.ENDER_CHEST_OPEN,
				SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
		CoasUtils.notePortable(player);
	}

	@Override
	public void onWheelAction(Player player, Ref<ItemStack> stackRef) {
		openBin(player);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
			TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip." + Coas.MID + ".portable_ender_chest")
				.withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
