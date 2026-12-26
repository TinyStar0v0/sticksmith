/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.item.PortableChestItem;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Opens, saves and unloads portable chests by their per-item 16-hex id. */
public final class PortableChestManager {
	private PortableChestManager() {}

	public static final ExtendedScreenHandlerType<PortableChestMenu, Integer> PORTABLE_CHEST_MENU =
			Registry.register(
					BuiltInRegistries.MENU,
					Coas.id("portable_chest"),
					new ExtendedScreenHandlerType<>(
							(syncId, inventory, size) -> new PortableChestMenu(syncId, inventory, size),
							ByteBufCodecs.VAR_INT
					)
			);

	private static final int SAVE_INTERVAL_TICKS = 20;

	private static final class Session {
		final PortableChestContainer container;
		AbstractContainerMenu menu;
		int lastSavedTick;

		Session(PortableChestContainer container, int lastSavedTick) {
			this.container = container;
			this.lastSavedTick = lastSavedTick;
		}
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

	/** Force class initialization so the menu type is registered before registries freeze. */
	public static void init() {}

	public static PortableChestContainer beginSession(Player player, ItemStack stack, PortableChestTier tier) {
		String id = stack.get(CoasComponents.CHEST_ID);
		if (!PortableChestStorage.isValidId(id)) {
			id = PortableChestStorage.generateId();
			stack.set(CoasComponents.CHEST_ID, id);
		}

		PortableChestContainer container = new PortableChestContainer(id, tier, player.level().registryAccess());
		boolean loaded = PortableChestStorage.load(id, container);
		if (!loaded) {
			// First open: record the empty chest immediately under its new id.
			if (PortableChestStorage.save(id, container)) {
				container.markClean();
			}
		}

		int tick = (int) player.level().getGameTime();
		SESSIONS.put(player.getUUID(), new Session(container, tick));
		CoasUtils.notePortable(player);
		return container;
	}

	public static void attachMenu(Player player, AbstractContainerMenu menu) {
		Session session = SESSIONS.get(player.getUUID());
		if (session != null) {
			session.menu = menu;
		}
	}

	public static void close(Player player) {
		Session session = SESSIONS.remove(player.getUUID());
		if (session != null) {
			save(session);
		}
	}

	/** Stores a chest grabbed out of the world: fresh id + contents written to config. */
	public static void storeGrabbed(Player player, ItemStack stack, PortableChestTier tier,
			List<ItemStack> items) {
		String id = PortableChestStorage.generateId();
		stack.set(CoasComponents.CHEST_ID, id);

		PortableChestContainer container = new PortableChestContainer(id, tier, player.level().registryAccess());
		container.restore(items);
		PortableChestStorage.save(id, container);
		CoasUtils.notePortable(player);
	}

	public static void onDisconnected(Player player) {
		close(player);
		CoasUtils.forget(player);
	}

	/** Slot-aligned contents currently stored for this chest, without deleting anything. */
	public static List<ItemStack> storedContents(Player player, ItemStack stack, PortableChestTier tier) {
		String id = stack.get(CoasComponents.CHEST_ID);
		if (!PortableChestStorage.isValidId(id)) {
			return List.of();
		}
		Session session = SESSIONS.get(player.getUUID());
		if (session != null && id.equals(session.container.id())) {
			return session.container.itemsSnapshot();
		}
		PortableChestContainer container = new PortableChestContainer(id, tier, player.level().registryAccess());
		if (!PortableChestStorage.load(id, container)) {
			return List.of();
		}
		return container.itemsSnapshot();
	}

	/** Unloads the chest and deletes {@code config/sticksmith/<id>/}. */
	public static void discard(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.CHEST_ID);
		if (!PortableChestStorage.isValidId(id)) {
			return;
		}
		SESSIONS.entrySet().removeIf(entry -> id.equals(entry.getValue().container.id()));
		PortableChestStorage.delete(id);
		stack.remove(CoasComponents.CHEST_ID);
	}

	public static boolean playerHasChest(Player player, String id) {
		if (!PortableChestStorage.isValidId(id)) {
			return false;
		}
		for (Ref<ItemStack> ref : CoasUtils.inventoryShared(player)) {
			ItemStack stack = ref.get();
			if (!stack.isEmpty()
					&& stack.getItem() instanceof PortableChestItem
					&& id.equals(stack.get(CoasComponents.CHEST_ID))) {
				return true;
			}
		}
		return false;
	}

	public static void tickServer(MinecraftServer server) {
		int tick = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Session session = SESSIONS.get(player.getUUID());
			if (session != null && session.menu != null && player.containerMenu != session.menu) {
				SESSIONS.remove(player.getUUID());
				save(session);
			}
		}
		for (Session session : SESSIONS.values()) {
			if (session.container.isDirty() && tick - session.lastSavedTick >= SAVE_INTERVAL_TICKS) {
				save(session);
				session.lastSavedTick = tick;
			}
		}
	}

	public static void flushAll() {
		for (Session session : SESSIONS.values()) {
			save(session);
		}
		SESSIONS.clear();
	}

	private static void save(Session session) {
		if (PortableChestStorage.save(session.container.id(), session.container)) {
			session.container.markClean();
		}
	}
}
