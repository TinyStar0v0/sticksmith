/*
 * Crafting on a Stick: Fabric - soft compatibility with AvaritiaNeo (无尽贪婪Neo).
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.integration.AvaritiaCompat;
import com.tinystar.craftingonastick.util.PortablePlacement;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * The extreme crafting table on a stick: AvaritiaNeo's 9x9 grid, opened anywhere.
 *
 * <p>The grid lives on the item itself in {@link CoasComponents#EXTREME_MATRIX}, so it follows the
 * stack through death, dropping and storage without a per-id config folder, and is written back on
 * every slot change rather than on close. This class deliberately mentions no AvaritiaNeo type -
 * see {@link AvaritiaCompat} for why.
 */
public class PortableExtremeCraftingTableItem extends Item implements IWheelItem {
	public static final int GRID_WIDTH = 9;
	public static final int GRID_SLOTS = GRID_WIDTH * GRID_WIDTH;

	private final Block block;

	public PortableExtremeCraftingTableItem(Properties properties, Block block) {
		super(properties);
		this.block = block;
	}

	public Block getBlock() {
		return block;
	}

	@Override
	public Component getName(ItemStack stack) {
		// Same shape as ItemOnAStick: the description id holds "%s", and the block name is resolved
		// at display time because doing it during registration would fall back to minecraft:air.
		return Component.translatable(this.getDescriptionId(),
				Component.translatable("item." + Coas.MID + ".template", block.getName()));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResultHolder.pass(ItemStack.EMPTY);
		}
		ItemStack stack = player.getItemInHand(hand);
		openGrid(player, stack);
		return InteractionResultHolder.success(stack);
	}

	/** Server-side: hand AvaritiaNeo's menu our saved 9x9 grid. */
	public void openGrid(Player player, ItemStack stack) {
		if (player.hasContainerOpen()) {
			return;
		}
		MatrixContainer matrix = new MatrixContainer(stack);
		List<ItemStack> stored = stack.getOrDefault(CoasComponents.EXTREME_MATRIX, List.<ItemStack>of());
		for (int i = 0; i < stored.size() && i < GRID_SLOTS; i++) {
			ItemStack saved = stored.get(i);
			if (!saved.isEmpty()) {
				matrix.setItem(i, saved.copy());
			}
		}
		AvaritiaCompat.openExtremeCraftingMenu(player, matrix,
				Component.translatable("block.avaritia.extreme_crafting_table"));
		CoasUtils.notePortable(player);
	}

	/**
	 * Sneak + right-click against a block places the real extreme crafting table and pushes the
	 * saved grid into it, so an in-progress recipe is not lost.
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
		List<ItemStack> grid = stack.getOrDefault(CoasComponents.EXTREME_MATRIX, List.<ItemStack>of());
		return PortablePlacement.placeWithFiller(
				context,
				block,
				(target, pos) -> AvaritiaCompat.fillExtremeMatrix(target, pos, grid),
				() -> stack.remove(CoasComponents.EXTREME_MATRIX));
	}

	@Override
	public void onWheelAction(Player player, Ref<ItemStack> stackRef) {
		openGrid(player, stackRef.get());
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
			TooltipFlag flag) {
		int filled = 0;
		for (ItemStack entry : stack.getOrDefault(CoasComponents.EXTREME_MATRIX, List.<ItemStack>of())) {
			if (!entry.isEmpty()) {
				filled++;
			}
		}
		if (filled > 0) {
			tooltip.add(Component.translatable("tooltip.sticksmith.extreme_matrix", filled)
					.withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}

	/** A 9x9 grid that saves itself back into the owning item on every change. */
	private static final class MatrixContainer extends SimpleContainer {
		private final ItemStack owner;

		MatrixContainer(ItemStack owner) {
			super(GRID_SLOTS);
			this.owner = owner;
		}

		@Override
		public void setChanged() {
			super.setChanged();
			boolean any = false;
			for (ItemStack stack : getItems()) {
				if (!stack.isEmpty()) {
					any = true;
					break;
				}
			}
			// An empty grid should not leave a component behind at all.
			if (any) {
				owner.set(CoasComponents.EXTREME_MATRIX, List.copyOf(getItems()));
			} else {
				owner.remove(CoasComponents.EXTREME_MATRIX);
			}
		}
	}
}
