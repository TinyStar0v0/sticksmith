/*
 * Crafting on a Stick: Fabric - portable furnaces.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.furnace.CoasFurnaces;
import com.tinystar.craftingonastick.furnace.PortableFurnaceKind;
import com.tinystar.craftingonastick.furnace.VirtualFurnace;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Portable furnace / blast furnace / smoker backed by a per-id config file. */
public class PortableFurnaceItem extends ItemOnAStick {
	/** How long a strike keeps the target burning: matches Fire Aspect I. */
	private static final float FIRE_SECONDS = 4.0F;

	private final PortableFurnaceKind kind;

	public PortableFurnaceItem(Properties properties, PortableFurnaceKind kind) {
		super(properties, kind.block, kind.containerKey,
				(id, inventory, access) -> {
					throw new UnsupportedOperationException("portable furnace opens through its own provider");
				});
		this.kind = kind;
	}

	public PortableFurnaceKind getKind() {
		return kind;
	}

	@Override
	public void openContainer(Player player, ItemStack stack) {
		if (player.hasContainerOpen()) {
			return;
		}

		VirtualFurnace furnace = CoasFurnaces.beginSession(player, stack, kind);
		player.openMenu(new SimpleMenuProvider(
				(id, inventory, p) -> {
					AbstractFurnaceMenu menu = kind.createMenu(id, inventory, furnace);
					CoasFurnaces.attachMenu(p, menu);
					return menu;
				},
				Component.translatable(kind.containerKey)
		));
	}

	@Override
	protected List<ItemStack> storedContents(Player player, ItemStack stack) {
		return CoasFurnaces.storedContents(player, stack);
	}

	@Override
	protected void afterPlaced(Player player, ItemStack stack) {
		// Contents now live in the placed furnace block entity: drop the id and file.
		CoasFurnaces.discard(player, stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		if (isWorking(stack)) {
			tooltip.add(Component.translatable("tooltip." + Coas.MID + ".furnace_hot")
					.withStyle(ChatFormatting.RED));
		}
		String id = stack.get(CoasComponents.FURNACE_ID);
		if (id != null && !id.isEmpty()) {
			tooltip.add(Component.literal("ID: " + id).withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}

	/**
	 * A lit furnace is hot, so swinging it at something sets it alight - the same feel as Fire
	 * Aspect I, without actually enchanting the item (no glint, no stored enchantment).
	 *
	 * <p>This has to be {@code hurtEnemy}, not {@code postHurtEnemy}: vanilla only calls
	 * {@code postHurtEnemy} when {@code hurtEnemy} returned true, and the base {@code Item}
	 * implementation always returns false, so a non-tool item would never get the callback.
	 * Returning true here only awards the "item used" statistic; durability is ours to manage.
	 */
	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!isWorking(stack) || target.fireImmune()) {
			return false;
		}
		target.igniteForSeconds(FIRE_SECONDS);
		return true;
	}

	/** {@code VISUAL_STATE} is 1 while the virtual furnace still has fuel burning. */
	private static boolean isWorking(ItemStack stack) {
		Integer state = stack.get(CoasComponents.VISUAL_STATE);
		return state != null && state == 1;
	}
}
