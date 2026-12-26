/*
 * Crafting on a Stick: Fabric - portable furnaces.
 */
package com.tinystar.craftingonastick.furnace;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Detached furnace state shared by the vanilla furnace menus and the background ticker. */
public class VirtualFurnace implements Container, ContainerData {
	public static final int SLOT_INPUT = 0;
	public static final int SLOT_FUEL = 1;
	public static final int SLOT_RESULT = 2;
	public static final int SIZE = 3;
	public static final int DATA_COUNT = 4;

	private final PortableFurnaceKind kind;
	private final RecipeManager.CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe> quickCheck;
	private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private String id = "";
	private int litTime;
	private int litDuration;
	private int cookingProgress;
	private int cookingTotalTime = 200;
	private boolean dirty;

	public VirtualFurnace(PortableFurnaceKind kind) {
		this.kind = kind;
		this.quickCheck = RecipeManager.createCheck(kind.recipeType);
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id == null ? "" : id;
	}

	public PortableFurnaceKind getKind() {
		return kind;
	}

	public boolean isLit() {
		return litTime > 0;
	}

	/** 0 = idle, 1 = working. */
	public int visualState() {
		return isLit() ? 1 : 0;
	}

	public boolean isDirty() {
		return dirty;
	}

	public void markClean() {
		dirty = false;
	}

	public boolean tick(Level level, Player player) {
		int oldLit = litTime;
		int oldDuration = litDuration;
		int oldProgress = cookingProgress;
		int oldTotal = cookingTotalTime;
		List<ItemStack> oldItems = itemsSnapshot();

		if (isLit()) {
			--litTime;
		}

		ItemStack fuel = items.get(SLOT_FUEL);
		ItemStack input = items.get(SLOT_INPUT);
		boolean hasInput = !input.isEmpty();
		boolean hasFuel = !fuel.isEmpty();

		if (isLit() || hasFuel && hasInput) {
			RecipeHolder<?> recipe = hasInput
					? quickCheck.getRecipeFor(new SingleRecipeInput(input), level).orElse(null)
					: null;
			int maxStack = getMaxStackSize();

			if (!isLit() && canBurn(level.registryAccess(), recipe, items, maxStack)) {
				litTime = getBurnDuration(fuel);
				litDuration = litTime;
				if (isLit() && hasFuel) {
					Item fuelItem = fuel.getItem();
					fuel.shrink(1);
					if (fuel.isEmpty()) {
						Item remainder = fuelItem.getCraftingRemainingItem();
						items.set(SLOT_FUEL, remainder == null ? ItemStack.EMPTY : new ItemStack(remainder));
					}
				}
			}

			if (isLit() && canBurn(level.registryAccess(), recipe, items, maxStack)) {
				int total = recipe != null && recipe.value() instanceof AbstractCookingRecipe cooking
						? cooking.getCookingTime() : 200;
				if (cookingTotalTime != total) {
					cookingTotalTime = total;
				}
				if (++cookingProgress >= cookingTotalTime) {
					cookingProgress = 0;
					burn(level.registryAccess(), recipe, items, maxStack);
				}
			} else {
				cookingProgress = 0;
			}
		} else if (!isLit() && cookingProgress > 0) {
			cookingProgress = Mth.clamp(cookingProgress - 2, 0, cookingTotalTime);
		}

		if (oldLit == litTime && oldDuration == litDuration
				&& oldProgress == cookingProgress && oldTotal == cookingTotalTime) {
			for (int i = 0; i < SIZE; i++) {
				if (!ItemStack.isSameItemSameComponents(oldItems.get(i), items.get(i))
						|| oldItems.get(i).getCount() != items.get(i).getCount()) {
					dirty = true;
					return true;
				}
			}
			return false;
		}
		dirty = true;
		return true;
	}

	private static boolean canBurn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe,
			NonNullList<ItemStack> items, int maxStack) {
		if (items.get(SLOT_INPUT).isEmpty() || recipe == null) {
			return false;
		}
		ItemStack result = recipe.value().getResultItem(registryAccess);
		if (result.isEmpty()) {
			return false;
		}
		ItemStack output = items.get(SLOT_RESULT);
		if (output.isEmpty()) {
			return true;
		}
		if (!ItemStack.isSameItemSameComponents(output, result)) {
			return false;
		}
		return output.getCount() < maxStack && output.getCount() < output.getMaxStackSize()
				|| output.getCount() < result.getMaxStackSize();
	}

	private static boolean burn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe,
			NonNullList<ItemStack> items, int maxStack) {
		if (!canBurn(registryAccess, recipe, items, maxStack)) {
			return false;
		}
		ItemStack input = items.get(SLOT_INPUT);
		ItemStack result = recipe.value().getResultItem(registryAccess);
		ItemStack output = items.get(SLOT_RESULT);
		if (output.isEmpty()) {
			items.set(SLOT_RESULT, result.copy());
		} else if (ItemStack.isSameItemSameComponents(output, result)) {
			output.grow(1);
		}
		input.shrink(1);
		return true;
	}

	private static int getBurnDuration(ItemStack stack) {
		return stack.isEmpty() ? 0 : AbstractFurnaceBlockEntity.getFuel().getOrDefault(stack.getItem(), 0);
	}

	public List<ItemStack> itemsSnapshot() {
		return items.stream().map(ItemStack::copy).toList();
	}

	public void restore(List<ItemStack> saved, int litTime, int litDuration,
			int cookingProgress, int cookingTotalTime) {
		for (int i = 0; i < SIZE; i++) {
			items.set(i, i < saved.size() ? saved.get(i) : ItemStack.EMPTY);
		}
		this.litTime = litTime;
		this.litDuration = litDuration;
		this.cookingProgress = cookingProgress;
		this.cookingTotalTime = cookingTotalTime <= 0 ? 200 : cookingTotalTime;
		this.dirty = false;
	}

	// --- Container -------------------------------------------------------------------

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
		ItemStack result = ContainerHelper.removeItem(items, slot, amount);
		if (!result.isEmpty()) {
			dirty = true;
		}
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack result = ContainerHelper.takeItem(items, slot);
		if (!result.isEmpty()) {
			dirty = true;
		}
		return result;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		ItemStack old = items.get(slot);
		boolean same = !stack.isEmpty() && ItemStack.isSameItemSameComponents(old, stack);
		items.set(slot, stack);
		stack.limitSize(getMaxStackSize());
		if (slot == SLOT_INPUT && !same) {
			cookingTotalTime = 200;
			cookingProgress = 0;
		}
		dirty = true;
	}

	@Override
	public void setChanged() {
		dirty = true;
	}

	@Override
	public boolean stillValid(Player player) {
		return CoasFurnaces.playerHasFurnace(player, id);
	}

	@Override
	public void clearContent() {
		items.clear();
		dirty = true;
	}

	// --- ContainerData ---------------------------------------------------------------

	@Override
	public int get(int index) {
		return switch (index) {
			case 0 -> litTime;
			case 1 -> litDuration;
			case 2 -> cookingProgress;
			case 3 -> cookingTotalTime;
			default -> 0;
		};
	}

	@Override
	public void set(int index, int value) {
		switch (index) {
			case 0 -> litTime = value;
			case 1 -> litDuration = value;
			case 2 -> cookingProgress = value;
			case 3 -> cookingTotalTime = value;
		}
	}

	@Override
	public int getCount() {
		return DATA_COUNT;
	}
}
