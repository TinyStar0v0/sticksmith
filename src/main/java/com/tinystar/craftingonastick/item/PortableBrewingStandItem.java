/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.brewing.CoasBrewing;
import com.tinystar.craftingonastick.brewing.VirtualBrewingStand;
import com.tinystar.craftingonastick.component.CoasComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * The differentiator vs. upstream: a brewing stand that works from your hand/accessory slot.
 *
 * Brewing progress runs on a detached {@link VirtualBrewingStand}. Each stand is assigned a
 * 16-character hex id on first open; its contents and brewing state are persisted under
 * {@code config/sticksmith/<id>/brewing_stand.dat}.
 */
public class PortableBrewingStandItem extends ItemOnAStick {
	public PortableBrewingStandItem(Properties properties, Block block, String containerKey) {
		super(properties, block, containerKey,
				(id, inventory, access) -> {
					throw new UnsupportedOperationException("portable brewing stand opens through its own provider");
				});
	}

	@Override
	public void openContainer(Player player, ItemStack stack) {
		if (player.hasContainerOpen()) {
			return;
		}

		// Assigns the 16-hex id on first open and loads/creates the per-id config file.
		VirtualBrewingStand stand = CoasBrewing.beginSession(player, stack);

		player.openMenu(new SimpleMenuProvider(
				(id, inventory, p) -> {
					BrewingStandMenu menu = new BrewingStandMenu(id, inventory, stand, stand);
					CoasBrewing.attachMenu(p, menu);
					return menu;
				},
				Component.translatable("container.sticksmith.brewing")
		));
	}

	@Override
	protected List<ItemStack> storedContents(Player player, ItemStack stack) {
		return CoasBrewing.storedContents(player, stack);
	}

	@Override
	protected void afterPlaced(Player player, ItemStack stack) {
		// Contents now live in the placed brewing stand block entity: drop the id and file.
		CoasBrewing.discard(player, stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		String id = stack.get(CoasComponents.BREWING_ID);
		if (id != null && !id.isEmpty()) {
			tooltip.add(Component.literal("ID: " + id).withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
