/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick;

import com.tinystar.craftingonastick.brewing.CoasBrewing;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.furnace.CoasFurnaces;
import com.tinystar.craftingonastick.integration.AvaritiaCompat;
import com.tinystar.craftingonastick.integration.CoasIntegrations;
import com.tinystar.craftingonastick.integration.IronChestsCompat;
import com.tinystar.craftingonastick.item.CoasItems;
import com.tinystar.craftingonastick.item.ItemOnAStick;
import com.tinystar.craftingonastick.network.SBOpen;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CoasFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		CoasComponents.init();
		PortableChestManager.init();
		registerItems();
		registerTab();
		registerPackets();
		registerDriver();
		CoasConfig.load();
		CoasIntegrations.init();
		IronChestsCompat.init();
		AvaritiaCompat.init();
	}

	private void registerItems() {
		for (CoasItems.Handle<?> handle : CoasItems.handles()) {
			registerItem(handle);
		}
		for (CoasItems.Handle<?> handle : CoasItems.extraHandles()) {
			registerItem(handle);
		}
	}

	private <I extends Item> void registerItem(CoasItems.Handle<I> handle) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Coas.id(handle.getName()));
		I item = handle.getConstructor().apply(handle.getProperties().apply(new Item.Properties()));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		handle.bind(() -> item);
	}

	private void registerTab() {
		CreativeModeTab tab = FabricItemGroup.builder()
				.title(Component.translatable("itemGroup." + Coas.MID))
				.icon(() -> new ItemStack(CoasItems.CRAFTING_TABLE.get()))
				.displayItems((params, output) -> {
					// Vanilla-derived tools first, then third-party compatibility items, and the
					// grabber always last so it never shifts position.
					for (CoasItems.Entry entry : CoasItems.all()) {
						output.accept(entry.item());
					}
					output.accept(CoasItems.PORTABLE_CHEST.get());
					output.accept(CoasItems.PORTABLE_ENDER_CHEST.get());
					output.accept(CoasItems.TRASH_CAN.get());
					for (IronChestsCompat.Entry entry : IronChestsCompat.entries()) {
						output.accept(entry.item());
					}
					for (AvaritiaCompat.ChestEntry entry : AvaritiaCompat.chestEntries()) {
						output.accept(entry.item());
					}
					for (AvaritiaCompat.TableEntry entry : AvaritiaCompat.tableEntries()) {
						output.accept(entry.item());
					}
					output.accept(CoasItems.GRABBER.get());
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
				ResourceKey.create(Registries.CREATIVE_MODE_TAB, Coas.id("tab")), tab);
	}

	private void registerPackets() {
		PayloadTypeRegistry.playC2S().register(SBOpen.TYPE, SBOpen.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SBOpen.TYPE,
				(payload, context) -> payload.handle(context.player()));
	}

	/** Drives the virtual brewing stands, furnaces and portable chests: tick + persist + close detection. */
	private void registerDriver() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			CoasBrewing.tickServer(server);
			CoasFurnaces.tickServer(server);
			PortableChestManager.tickServer(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			CoasBrewing.onDisconnected(handler.player);
			CoasFurnaces.onDisconnected(handler.player);
			PortableChestManager.onDisconnected(handler.player);
			com.tinystar.craftingonastick.item.TrashCanItem.onDisconnected(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CoasBrewing.flushAll();
			CoasFurnaces.flushAll();
			PortableChestManager.flushAll();
		});
	}
}
