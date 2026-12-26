/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.brewing;

import com.tinystar.craftingonastick.CoasConfig;
import com.tinystar.craftingonastick.component.BrewingState;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The virtual brewing stand that powers the portable brewing station.
 *
 * Vanilla's BrewingStandBlockEntity.serverTick writes block states into the world
 * (HAS_BOTTLE properties) and expects a block entity in the level, so instead of faking
 * a block entity this class mirrors the vanilla tick logic onto a detached Container:
 * slots 0-2 bottles, 3 ingredient, 4 fuel; data 0 brewTime, 1 fuel - same indexing as
 * {@code net.minecraft.world.inventory.BrewingStandMenu} expects.
 */
public class VirtualBrewingStand implements Container, ContainerData {
	public static final int BOTTLE_SLOTS = 3;
	public static final int INGREDIENT_SLOT = 3;
	public static final int FUEL_SLOT = 4;
	public static final int SIZE = 5;
	public static final int DATA_BREW_TIME = 0;
	public static final int DATA_FUEL = 1;
	public static final int FUEL_USES = 20;
	public static final int BREW_TICKS = 400;

	private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private String id = "";
	private int brewTime;
	private int fuel;
	@Nullable
	private Item ingredient;

	// --- vanilla logic port -----------------------------------------------------------

	/** Returns whether anything changed so callers know when the persisted state is dirty. */
	public boolean tick(Level level, Player player) {
		int oldBrewTime = brewTime;
		int oldFuel = fuel;
		List<ItemStack> oldItems = itemsSnapshot();

		ItemStack fuelStack = items.get(FUEL_SLOT);
		if (!CoasConfig.INSTANCE.requireFuel() && fuel <= 0) {
			fuel = FUEL_USES;
		}
		if (fuel <= 0 && fuelStack.is(Items.BLAZE_POWDER)) {
			fuel = FUEL_USES;
			if (CoasConfig.INSTANCE.requireFuel()) {
				fuelStack.shrink(1);
			}
		}

		boolean brewable = isBrewable(level.potionBrewing());
		ItemStack ingredientStack = items.get(INGREDIENT_SLOT);
		if (brewTime > 0) {
			brewTime--;
			if (brewTime == 0 && brewable) {
				doBrew(level, player, ingredientStack);
			} else if (!brewable || (ingredient != null && !ingredientStack.is(ingredient))) {
				brewTime = 0;
			}
		} else if (brewable && fuel > 0) {
			fuel--;
			brewTime = BREW_TICKS;
			ingredient = ingredientStack.getItem();
		}

		if (oldBrewTime == brewTime && oldFuel == fuel) {
			for (int i = 0; i < SIZE; i++) {
				if (!ItemStack.isSameItemSameComponents(oldItems.get(i), items.get(i))
						|| oldItems.get(i).getCount() != items.get(i).getCount()) {
					return true;
				}
			}
			return false;
		}
		return true;
	}

	private boolean isBrewable(PotionBrewing potionBrewing) {
		ItemStack ingredientStack = items.get(INGREDIENT_SLOT);
		if (ingredientStack.isEmpty() || !potionBrewing.isIngredient(ingredientStack)) {
			return false;
		}
		for (int i = 0; i < BOTTLE_SLOTS; i++) {
			ItemStack bottle = items.get(i);
			if (!bottle.isEmpty() && potionBrewing.hasMix(bottle, ingredientStack)) {
				return true;
			}
		}
		return false;
	}

	private void doBrew(Level level, Player player, ItemStack ingredientStack) {
		PotionBrewing potionBrewing = level.potionBrewing();
		for (int i = 0; i < BOTTLE_SLOTS; i++) {
			items.set(i, potionBrewing.mix(ingredientStack, items.get(i)));
		}
		ingredientStack.shrink(1);
		Item ingredientItem = ingredientStack.getItem();
		if (ingredientItem.hasCraftingRemainingItem()) {
			ItemStack containerItem = new ItemStack(ingredientItem.getCraftingRemainingItem());
			if (ingredientStack.isEmpty()) {
				items.set(INGREDIENT_SLOT, containerItem);
			} else {
				Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), containerItem);
			}
		}
		level.levelEvent(LevelEvent.SOUND_BREWING_STAND_BREW, player.blockPosition(), 0);
	}

	// --- persistence ------------------------------------------------------------------

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id == null ? "" : id;
	}

	/** 0 = idle empty, 1 = idle with potion/water bottles, 2 = actively brewing. */
	public int visualState() {
		if (brewTime > 0) {
			return 2;
		}
		for (int slot = 0; slot < BOTTLE_SLOTS; slot++) {
			ItemStack stack = items.get(slot);
			if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
				return 1;
			}
		}
		return 0;
	}

	public boolean isEmptyStand() {
		for (ItemStack stack : items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return brewTime == 0 && fuel == 0;
	}

	public List<ItemStack> itemsSnapshot() {
		return items.stream().map(ItemStack::copy).toList();
	}

	public BrewingState stateSnapshot() {
		return new BrewingState(brewTime, fuel, Optional.ofNullable(ingredient));
	}

	public void restore(List<ItemStack> savedItems, BrewingState state) {
		for (int i = 0; i < SIZE && i < savedItems.size(); i++) {
			items.set(i, savedItems.get(i));
		}
		brewTime = state.brewTime();
		fuel = state.fuel();
		ingredient = state.ingredient().orElse(null);
	}

	// --- Container / ContainerData ------------------------------------------------------

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		return ContainerHelper.removeItem(items, slot, amount);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		if (stack.getCount() > getMaxStackSize()) {
			stack.setCount(getMaxStackSize());
		}
	}

	@Override
	public void setChanged() {}

	@Override
	public boolean stillValid(Player player) {
		return CoasBrewing.playerHasStand(player, id);
	}

	@Override
	public void clearContent() {
		items.clear();
	}

	@Override
	public int getCount() {
		return 2;
	}

	@Override
	public int get(int index) {
		return switch (index) {
			case DATA_BREW_TIME -> brewTime;
			case DATA_FUEL -> fuel;
			default -> 0;
		};
	}

	@Override
	public void set(int index, int value) {
		switch (index) {
			case DATA_BREW_TIME -> brewTime = value;
			case DATA_FUEL -> fuel = value;
		}
	}
}
