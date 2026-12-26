/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.chest.PortableChestContainer;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import com.tinystar.craftingonastick.chest.PortableChestMenu;
import com.tinystar.craftingonastick.chest.PortableChestTier;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.integration.AvaritiaCompat;
import com.tinystar.craftingonastick.integration.IronChestsCompat;
import com.tinystar.craftingonastick.util.PortablePlacement;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Portable version of an Iron Chests chest; contents live in config/sticksmith/<id>/chest.dat. */
public class PortableChestItem extends Item implements IWheelItem {
	private final PortableChestTier tier;
	private final Item sourceItem;

	public PortableChestItem(Properties properties, PortableChestTier tier, Item sourceItem) {
		super(properties);
		this.tier = tier;
		this.sourceItem = sourceItem;
	}

	public PortableChestTier getTier() {
		return tier;
	}

	@Override
	public Component getName(ItemStack stack) {
		// Resolve the source item's name lazily: during registration callbacks the item may not
		// be bound in the registry yet, which would otherwise resolve to "Air".
		return Component.translatable(
				"item." + Coas.MID + ".portable_chest",
				sourceItem.getDefaultInstance().getHoverName()
		);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResultHolder.pass(ItemStack.EMPTY);
		}
		ItemStack stack = player.getItemInHand(hand);
		openContainer(player, stack);
		return InteractionResultHolder.success(stack);
	}

	/**
	 * Sneak + right-click against a block places the real Iron Chests chest and moves the
	 * stored items into it, so a full portable chest becomes a full chest.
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
		Block block = Block.byItem(sourceItem);
		return PortablePlacement.placeWithContents(
				context,
				block,
				PortableChestManager.storedContents(player, stack, tier),
				() -> PortableChestManager.discard(player, stack));
	}

	/** Server-side: assign/read the id and open the sized chest menu. */
	public void openContainer(Player player, ItemStack stack) {
		if (player.hasContainerOpen()) {
			return;
		}
		PortableChestContainer container = PortableChestManager.beginSession(player, stack, tier);

		// AvaritiaNeo's own chest menu: its slots read the limit back from our container, which is
		// what keeps oversized stacks. Our fallback layout cannot express a 12 x 25 grid, so when
		// the menu is unavailable the chest simply stays closed instead of opening a broken GUI.
		if (tier.unlimitedStacks) {
			if (AvaritiaCompat.openInfinityChestMenu(player, container, getName(stack))) {
				playChestSound(player);
			}
			return;
		}

		// Iron Chests' own menu, layout and GUI textures when available.
		if (IronChestsCompat.openChestMenu(player, container, tier)) {
			playChestSound(player);
			return;
		}

		// Vanilla chest sizes go straight through vanilla's own menu and screen, which draws its
		// title and "Inventory" label from its own geometry and therefore always lines up.
		if (tier.capacity == 27 || tier.capacity == 54) {
			player.openMenu(new SimpleMenuProvider((syncId, inventory, p) -> {
				ChestMenu menu = tier.capacity == 27
						? ChestMenu.threeRows(syncId, inventory, container)
						: ChestMenu.sixRows(syncId, inventory, container);
				PortableChestManager.attachMenu(p, menu);
				return menu;
			}, getName(stack)));
			playChestSound(player);
			return;
		}

		// Fallback for an unexpected Iron Chests API change.
		player.openMenu(new ExtendedScreenHandlerFactory<Integer>() {
			@Override
			public Component getDisplayName() {
				return PortableChestItem.this.getName(stack);
			}

			@Override
			public Integer getScreenOpeningData(ServerPlayer serverPlayer) {
				return container.getContainerSize();
			}

			@Override
			public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player p) {
				return new PortableChestMenu(syncId, inventory, container, container.getContainerSize());
			}
		});
		playChestSound(player);
	}

	/** The same click a real chest makes, so opening one from hand still sounds right. */
	private void playChestSound(Player player) {
		Level level = player.level();
		level.playSound(null, player.blockPosition(), SoundEvents.CHEST_OPEN, SoundSource.BLOCKS,
				0.5F, level.random.nextFloat() * 0.1F + 0.9F);
	}

	@Override
	public void onWheelAction(Player player, Ref<ItemStack> stackRef) {
		openContainer(player, stackRef.get());
		// The id component may have just been assigned in place.
		stackRef.set(stackRef.get());
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		String id = stack.get(CoasComponents.CHEST_ID);
		if (id != null && !id.isEmpty()) {
			tooltip.add(Component.literal("ID: " + id).withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
