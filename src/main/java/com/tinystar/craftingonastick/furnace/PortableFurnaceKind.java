/*
 * Crafting on a Stick: Fabric - portable furnaces.
 */
package com.tinystar.craftingonastick.furnace;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public enum PortableFurnaceKind {
	FURNACE("furnace", Blocks.FURNACE, "container.furnace", RecipeType.SMELTING),
	BLAST_FURNACE("blast_furnace", Blocks.BLAST_FURNACE, "container.blast_furnace", RecipeType.BLASTING),
	SMOKER("smoker", Blocks.SMOKER, "container.smoker", RecipeType.SMOKING);

	public final String id;
	public final Block block;
	public final String containerKey;
	public final RecipeType<? extends AbstractCookingRecipe> recipeType;

	PortableFurnaceKind(String id, Block block, String containerKey,
			RecipeType<? extends AbstractCookingRecipe> recipeType) {
		this.id = id;
		this.block = block;
		this.containerKey = containerKey;
		this.recipeType = recipeType;
	}

	public AbstractFurnaceMenu createMenu(int syncId, Inventory inventory, VirtualFurnace furnace) {
		return switch (this) {
			case FURNACE -> new FurnaceMenu(syncId, inventory, furnace, furnace);
			case BLAST_FURNACE -> new BlastFurnaceMenu(syncId, inventory, furnace, furnace);
			case SMOKER -> new SmokerMenu(syncId, inventory, furnace, furnace);
		};
	}

	/** Same ambient working sound as the corresponding vanilla furnace block. */
	public SoundEvent ambientSound() {
		return switch (this) {
			case FURNACE -> SoundEvents.FURNACE_FIRE_CRACKLE;
			case BLAST_FURNACE -> SoundEvents.BLASTFURNACE_FIRE_CRACKLE;
			case SMOKER -> SoundEvents.SMOKER_SMOKE;
		};
	}
}
