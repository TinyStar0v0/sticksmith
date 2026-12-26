/*
 * Crafting on a Stick: Fabric - portable furnaces.
 */
package com.tinystar.craftingonastick.furnace;

import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.item.PortableFurnaceItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Loads, ticks and persists portable furnaces carried by online players. */
public final class CoasFurnaces {
	private CoasFurnaces() {}

	private static final int SAVE_INTERVAL_TICKS = 20;

	private static final class ActiveFurnace {
		final String id;
		final VirtualFurnace furnace;
		RegistryAccess registryAccess;
		int lastTick = -1;
		int lastSavedTick = -1;
		boolean dirty;

		ActiveFurnace(String id, VirtualFurnace furnace, RegistryAccess registryAccess) {
			this.id = id;
			this.furnace = furnace;
			this.registryAccess = registryAccess;
		}
	}

	private static final class OpenSession {
		final String id;
		final AbstractContainerMenu menu;

		OpenSession(String id, AbstractContainerMenu menu) {
			this.id = id;
			this.menu = menu;
		}
	}

	private static final Map<String, ActiveFurnace> FURNACES = new ConcurrentHashMap<>();
	private static final Map<UUID, OpenSession> OPEN_SESSIONS = new ConcurrentHashMap<>();

	public static VirtualFurnace beginSession(Player player, ItemStack stack, PortableFurnaceKind kind) {
		String id = stack.get(CoasComponents.FURNACE_ID);
		boolean generated = false;
		if (!PortableFurnaceStorage.isValidId(id)) {
			id = PortableFurnaceStorage.generateId();
			stack.set(CoasComponents.FURNACE_ID, id);
			generated = true;
		}

		ActiveFurnace active = FURNACES.get(id);
		boolean createFile = false;
		if (active == null) {
			RegistryAccess registryAccess = player.level().registryAccess();
			VirtualFurnace furnace = new VirtualFurnace(kind);
			furnace.setId(id);
			active = new ActiveFurnace(id, furnace, registryAccess);
			if (!PortableFurnaceStorage.load(id, furnace, registryAccess)) {
				createFile = true;
			}
			FURNACES.put(id, active);
		}
		if (createFile || generated) {
			save(active);
		}

		OPEN_SESSIONS.put(player.getUUID(), new OpenSession(id, null));
		CoasUtils.notePortable(player);
		return active.furnace;
	}

	public static void attachMenu(Player player, AbstractContainerMenu menu) {
		OpenSession session = OPEN_SESSIONS.get(player.getUUID());
		if (session != null) {
			OPEN_SESSIONS.put(player.getUUID(), new OpenSession(session.id, menu));
		}
	}

	public static boolean playerHasFurnace(Player player, String id) {
		if (!PortableFurnaceStorage.isValidId(id)) {
			return false;
		}
		for (Ref<ItemStack> ref : CoasUtils.inventoryShared(player)) {
			ItemStack stack = ref.get();
			if (!stack.isEmpty()
					&& stack.getItem() instanceof PortableFurnaceItem
					&& id.equals(stack.get(CoasComponents.FURNACE_ID))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Stores a furnace that was grabbed out of the world by the grabber: fresh id,
	 * contents plus burn/cook progress written to config and linked to the portable item.
	 */
	public static void storeGrabbed(Player player, ItemStack stack, PortableFurnaceKind kind,
			List<ItemStack> items, int litTime, int litDuration, int cookingProgress, int cookingTotalTime) {
		String id = PortableFurnaceStorage.generateId();
		stack.set(CoasComponents.FURNACE_ID, id);

		VirtualFurnace furnace = new VirtualFurnace(kind);
		furnace.setId(id);
		furnace.restore(items, litTime, litDuration, cookingProgress,
				cookingTotalTime <= 0 ? 200 : cookingTotalTime);
		PortableFurnaceStorage.save(id, furnace, player.level().registryAccess());
		CoasUtils.notePortable(player);
	}

	public static void onDisconnected(Player player) {
		OPEN_SESSIONS.remove(player.getUUID());
		CoasUtils.forget(player);
	}

	/** Slot-aligned contents currently stored for this furnace, without deleting anything. */
	public static List<ItemStack> storedContents(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.FURNACE_ID);
		if (!PortableFurnaceStorage.isValidId(id)) {
			return List.of();
		}
		ActiveFurnace active = FURNACES.get(id);
		if (active != null) {
			return active.furnace.itemsSnapshot();
		}
		if (!(stack.getItem() instanceof PortableFurnaceItem item)) {
			return List.of();
		}
		VirtualFurnace furnace = new VirtualFurnace(item.getKind());
		furnace.setId(id);
		if (!PortableFurnaceStorage.load(id, furnace, player.level().registryAccess())) {
			return List.of();
		}
		return furnace.itemsSnapshot();
	}

	/** Unloads the furnace and deletes {@code config/sticksmith/<id>/}. */
	public static void discard(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.FURNACE_ID);
		if (!PortableFurnaceStorage.isValidId(id)) {
			return;
		}
		FURNACES.remove(id);
		OPEN_SESSIONS.entrySet().removeIf(entry -> id.equals(entry.getValue().id));
		PortableFurnaceStorage.delete(id);
		stack.remove(CoasComponents.FURNACE_ID);
		stack.remove(CoasComponents.VISUAL_STATE);
	}

	public static void flushAll() {
		for (ActiveFurnace active : FURNACES.values()) {
			save(active);
		}
		FURNACES.clear();
		OPEN_SESSIONS.clear();
	}

	public static void tickServer(MinecraftServer server) {
		int tick = server.getTickCount();
		Set<String> seen = new HashSet<>();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isRemoved() || !player.isAlive()) {
				continue;
			}
			List<Ref<ItemStack>> inventory = CoasUtils.inventorySharedIfRelevant(player);
			if (inventory == null) {
				continue;
			}
			for (Ref<ItemStack> ref : inventory) {
				ItemStack stack = ref.get();
				if (stack.isEmpty() || !(stack.getItem() instanceof PortableFurnaceItem item)) {
					continue;
				}

				String id = stack.get(CoasComponents.FURNACE_ID);
				if (!PortableFurnaceStorage.isValidId(id)) {
					continue;
				}
				CoasUtils.notePortable(player);

				ActiveFurnace active = FURNACES.get(id);
				if (active == null) {
					RegistryAccess registryAccess = player.level().registryAccess();
					VirtualFurnace furnace = new VirtualFurnace(item.getKind());
					furnace.setId(id);
					active = new ActiveFurnace(id, furnace, registryAccess);
					if (!PortableFurnaceStorage.load(id, furnace, registryAccess)) {
						active.dirty = true;
					}
					FURNACES.put(id, active);
				}

				seen.add(active.id);
				active.registryAccess = player.level().registryAccess();

				if (active.lastTick != tick) {
					active.lastTick = tick;
					if (active.furnace.tick(player.level(), player)) {
						active.dirty = true;
					}
					if (active.furnace.isLit() && player.getRandom().nextFloat() < 0.1F) {
						player.level().playSound(
								null,
								player.getX(), player.getY(), player.getZ(),
								active.furnace.getKind().ambientSound(),
								SoundSource.BLOCKS,
								1.0F, 1.0F
						);
					}
				}

				int visual = active.furnace.visualState();
				Integer currentVisual = stack.get(CoasComponents.VISUAL_STATE);
				if (currentVisual == null || currentVisual != visual) {
					stack.set(CoasComponents.VISUAL_STATE, visual);
					ref.set(stack);
				}
			}
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			OpenSession session = OPEN_SESSIONS.get(player.getUUID());
			if (session != null && (session.menu == null || player.containerMenu != session.menu)) {
				ActiveFurnace active = FURNACES.get(session.id);
				if (active != null) {
					save(active);
				}
				OPEN_SESSIONS.remove(player.getUUID());
			}
		}

		for (Iterator<Map.Entry<String, ActiveFurnace>> iterator = FURNACES.entrySet().iterator(); iterator.hasNext(); ) {
			ActiveFurnace active = iterator.next().getValue();
			if (!seen.contains(active.id)) {
				save(active);
				iterator.remove();
			} else if (active.dirty && tick - active.lastSavedTick >= SAVE_INTERVAL_TICKS) {
				save(active);
			}
		}
	}

	private static void save(ActiveFurnace active) {
		if (active.registryAccess == null) {
			return;
		}
		if (PortableFurnaceStorage.save(active.id, active.furnace, active.registryAccess)) {
			active.dirty = false;
		}
		active.lastSavedTick = active.lastTick;
	}
}
