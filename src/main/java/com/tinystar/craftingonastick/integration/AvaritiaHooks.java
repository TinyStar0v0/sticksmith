/*
 * Crafting on a Stick: Fabric - soft compatibility with AvaritiaNeo (无尽贪婪Neo).
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.chest.PortableChestContainer;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import net.byAqua3.avaritia.inventory.MenuExtremeCrafting;
import net.byAqua3.avaritia.inventory.MenuInfinityChest;
import net.byAqua3.avaritia.tile.TileExtremeCraftingTable;
import net.byAqua3.avaritia.tile.TileInfinityChest;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The only class in this mod that references AvaritiaNeo types. It is loaded reflectively from
 * {@link AvaritiaCompat} once - and only once - the mod is known to be installed.
 */
public final class AvaritiaHooks implements IAvaritiaHooks {

	@Override
	public boolean openInfinityChest(Player player, PortableChestContainer container, Component title) {
		// ContainerLevelAccess.NULL is what AvaritiaNeo's own client constructor uses, and both
		// menus treat an access without a position as "still valid".
		player.openMenu(new SimpleMenuProvider((syncId, inventory, p) -> {
			MenuInfinityChest menu = new MenuInfinityChest(syncId, inventory, ContainerLevelAccess.NULL, container);
			PortableChestManager.attachMenu(p, menu);
			return menu;
		}, title));
		return true;
	}

	@Override
	public boolean openExtremeCrafting(Player player, SimpleContainer matrix, Component title) {
		player.openMenu(new SimpleMenuProvider(
				(syncId, inventory, p) -> new MenuExtremeCrafting(syncId, inventory, ContainerLevelAccess.NULL, matrix),
				title));
		return true;
	}

	@Override
	@Nullable
	public Container inventoryOf(BlockEntity blockEntity) {
		if (blockEntity instanceof TileInfinityChest chest) {
			return chest.chest;
		}
		if (blockEntity instanceof TileExtremeCraftingTable table) {
			return table.matrix;
		}
		return null;
	}

	@Override
	public void fillExtremeMatrix(Level level, BlockPos pos, List<ItemStack> grid) {
		if (!(level.getBlockEntity(pos) instanceof TileExtremeCraftingTable table)) {
			return;
		}
		Container matrix = table.matrix;
		for (int i = 0; i < grid.size() && i < matrix.getContainerSize(); i++) {
			ItemStack stack = grid.get(i);
			if (!stack.isEmpty()) {
				matrix.setItem(i, stack);
			}
		}
		matrix.setChanged();
		level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
	}
}
