/*
 * Crafting on a Stick: Fabric - soft compatibility with AvaritiaNeo (无尽贪婪Neo).
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.chest.PortableChestContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The AvaritiaNeo operations this mod needs, expressed only with vanilla types.
 *
 * <p>The implementation is loaded reflectively (see {@link AvaritiaCompat}): merely verifying a
 * class that mentions {@code MenuInfinityChest} in its bytecode forces that class to load, which
 * crashes the game when AvaritiaNeo is not installed.
 */
public interface IAvaritiaHooks {

	/** Opens AvaritiaNeo's own infinity chest menu over our per-id container. */
	boolean openInfinityChest(Player player, PortableChestContainer container, Component title);

	/** Opens AvaritiaNeo's own 9x9 extreme crafting menu over the given grid. */
	boolean openExtremeCrafting(Player player, SimpleContainer matrix, Component title);

	/**
	 * The inventory a AvaritiaNeo block entity keeps in a field instead of implementing
	 * {@link Container}, or {@code null} for any other block entity.
	 */
	@Nullable
	Container inventoryOf(BlockEntity blockEntity);

	/** Moves a saved 9x9 grid into a freshly placed extreme crafting table. */
	void fillExtremeMatrix(Level level, BlockPos pos, List<ItemStack> grid);
}
