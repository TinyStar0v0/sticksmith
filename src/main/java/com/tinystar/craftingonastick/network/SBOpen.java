/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.network;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Client -> server: "the player picked this representative stack on the selection wheel". */
public record SBOpen(ItemStack selected) implements CustomPacketPayload {
	public static final Type<SBOpen> TYPE = new Type<>(Coas.id("sb_open"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SBOpen> CODEC = StreamCodec.composite(
			ItemStack.STREAM_CODEC, SBOpen::selected,
			SBOpen::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		List<Ref<ItemStack>> inventory = CoasUtils.getFullInventory(player);
		for (Ref<ItemStack> ref : inventory) {
			ItemStack inventoryStack = ref.get();
			if (inventoryStack.isEmpty()) {
				continue;
			}
			if (!(inventoryStack.getItem() instanceof IWheelItem wheelItem)) {
				continue;
			}
			ItemStack representative = wheelItem.getWheelRepresentative(player, inventoryStack);
			if (!ItemStack.isSameItemSameComponents(representative, selected)) {
				continue;
			}
			wheelItem.onWheelAction(player, ref);
			break;
		}
	}
}
