/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A bin, not a bag: right-click opens a plain single-chest screen, and everything still inside when
 * the screen closes is destroyed. Nothing is written to disk and no per-id folder is created, so
 * there is deliberately nothing to recover afterwards.
 */
public class TrashCanItem extends Item {
	/** Players who have already seen the destruction warning this session. */
	private static final Set<UUID> WARNED = new HashSet<>();

	public TrashCanItem(Properties properties) {
		super(properties);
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

	/**
	 * Server-side: a throwaway 27-slot chest screen backed by an in-memory container.
	 *
	 * @return the bin currently bound to the screen, or {@code null} when nothing was opened
	 */
	public SimpleContainer openBin(Player player) {
		if (player.hasContainerOpen()) {
			return null;
		}
		TrashContainer bin = new TrashContainer();
		player.openMenu(new SimpleMenuProvider(
				(syncId, inventory, p) -> ChestMenu.threeRows(syncId, inventory, bin),
				Component.translatable("container." + Coas.MID + ".trash_can")));
		if (WARNED.add(player.getUUID())) {
			player.displayClientMessage(
					Component.translatable("container." + Coas.MID + ".trash_can.warn")
							.withStyle(ChatFormatting.RED), true);
		}
		// An ender chest sound, not a chest one: it marks the bin as "contents go nowhere".
		Level level = player.level();
		level.playSound(null, player.blockPosition(), SoundEvents.ENDER_CHEST_OPEN,
				SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
		CoasUtils.notePortable(player);
		return bin;
	}

	/** Forgets the warning flag so a re-login is warned again. */
	public static void onDisconnected(UUID uuid) {
		WARNED.remove(uuid);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
			TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip." + Coas.MID + ".trash_can")
				.withStyle(ChatFormatting.RED));
		super.appendHoverText(stack, context, tooltip, flag);
	}

	/** A container that erases itself as soon as the last viewer stops looking at it. */
	private static final class TrashContainer extends SimpleContainer {
		TrashContainer() {
			super(27);
		}

		@Override
		public void stopOpen(Player player) {
			super.stopOpen(player);
			// ChestMenu.removed() always calls this, covering ESC, closing the screen, dying and
			// disconnecting - so nothing can leak out of the bin.
			clearContent();
		}
	}
}
