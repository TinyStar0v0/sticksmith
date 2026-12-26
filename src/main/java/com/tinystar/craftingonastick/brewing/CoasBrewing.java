/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.brewing;

import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.component.BrewingState;
import com.tinystar.craftingonastick.component.CoasComponents;
import com.tinystar.craftingonastick.item.PortableBrewingStandItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads, ticks and persists every portable brewing stand that is currently carried by an
 * online player. Brewing no longer depends on a player having the GUI open.
 */
public final class CoasBrewing {
	private CoasBrewing() {}

	private static final int SAVE_INTERVAL_TICKS = 20;

	private static final class ActiveStand {
		final String id;
		final VirtualBrewingStand stand;
		RegistryAccess registryAccess;
		int lastTick = -1;
		int lastSavedTick = -1;
		boolean dirty;

		ActiveStand(String id, VirtualBrewingStand stand, RegistryAccess registryAccess) {
			this.id = id;
			this.stand = stand;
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

	private static final Map<String, ActiveStand> STANDS = new ConcurrentHashMap<>();
	private static final Map<UUID, OpenSession> OPEN_SESSIONS = new ConcurrentHashMap<>();

	public static VirtualBrewingStand beginSession(Player player, ItemStack stack) {
		ActiveStand active = ensureStandForOpen(player, stack);
		CoasUtils.notePortable(player);
		OPEN_SESSIONS.put(player.getUUID(), new OpenSession(active.id, null));
		return active.stand;
	}

	public static void attachMenu(Player player, AbstractContainerMenu menu) {
		OpenSession session = OPEN_SESSIONS.get(player.getUUID());
		if (session != null) {
			OPEN_SESSIONS.put(player.getUUID(), new OpenSession(session.id, menu));
		}
	}

	public static boolean playerHasStand(Player player, String id) {
		if (!BrewingStandStorage.isValidId(id)) {
			return false;
		}
		for (Ref<ItemStack> ref : CoasUtils.inventoryShared(player)) {
			ItemStack stack = ref.get();
			if (!stack.isEmpty()
					&& stack.getItem() instanceof PortableBrewingStandItem
					&& id.equals(stack.get(CoasComponents.BREWING_ID))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Stores a brewing stand that was grabbed out of the world by the grabber:
	 * assigns a fresh id, writes the block's contents and progress to config and
	 * links it to the portable item.
	 */
	public static void storeGrabbed(Player player, ItemStack stack, List<ItemStack> items,
			int brewTime, int fuel) {
		String id = BrewingStandStorage.generateId();
		stack.set(CoasComponents.BREWING_ID, id);

		Item ingredient = null;
		if (items.size() > VirtualBrewingStand.INGREDIENT_SLOT) {
			ItemStack ingredientStack = items.get(VirtualBrewingStand.INGREDIENT_SLOT);
			if (!ingredientStack.isEmpty()) {
				ingredient = ingredientStack.getItem();
			}
		}

		VirtualBrewingStand stand = new VirtualBrewingStand();
		stand.setId(id);
		stand.restore(items, new BrewingState(brewTime, fuel, Optional.ofNullable(ingredient)));
		BrewingStandStorage.save(id, stand, player.level().registryAccess());
		CoasUtils.notePortable(player);
	}

	public static void onDisconnected(Player player) {
		OPEN_SESSIONS.remove(player.getUUID());
		CoasUtils.forget(player);
	}

	/** Slot-aligned contents currently stored for this stand, without deleting anything. */
	public static List<ItemStack> storedContents(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.BREWING_ID);
		if (!BrewingStandStorage.isValidId(id)) {
			return List.of();
		}
		ActiveStand active = STANDS.get(id);
		if (active != null) {
			return active.stand.itemsSnapshot();
		}
		VirtualBrewingStand stand = new VirtualBrewingStand();
		stand.setId(id);
		if (!BrewingStandStorage.load(id, stand, player.level().registryAccess())) {
			return List.of();
		}
		return stand.itemsSnapshot();
	}

	/**
	 * Forgets a stand completely: unloads the running session and deletes
	 * {@code config/sticksmith/<id>/}. Call only after the contents have been moved
	 * somewhere safe, otherwise the stored items are lost.
	 */
	public static void discard(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.BREWING_ID);
		if (!BrewingStandStorage.isValidId(id)) {
			return;
		}
		STANDS.remove(id);
		OPEN_SESSIONS.entrySet().removeIf(entry -> id.equals(entry.getValue().id));
		BrewingStandStorage.delete(id);
		stack.remove(CoasComponents.BREWING_ID);
		stack.remove(CoasComponents.VISUAL_STATE);
	}

	/** Server shutting down: persist everything before the world saves finish. */
	public static void flushAll() {
		for (ActiveStand active : STANDS.values()) {
			save(active);
		}
		STANDS.clear();
		OPEN_SESSIONS.clear();
	}

	/** Called once per server tick. */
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
				if (stack.isEmpty() || !(stack.getItem() instanceof PortableBrewingStandItem)) {
					continue;
				}

				String id = stack.get(CoasComponents.BREWING_ID);
				if (!BrewingStandStorage.isValidId(id)) {
					// The id is assigned only when the player first opens this stand.
					continue;
				}
				CoasUtils.notePortable(player);

				ActiveStand active = STANDS.get(id);
				if (active == null) {
					active = createActive(player, id);
					if (!BrewingStandStorage.load(id, active.stand, active.registryAccess)) {
						active.dirty = true;
					}
					STANDS.put(id, active);
				}

				seen.add(active.id);
				active.registryAccess = player.level().registryAccess();

				if (active.lastTick != tick) {
					active.lastTick = tick;
					if (active.stand.tick(player.level(), player)) {
						active.dirty = true;
					}
				}

				int visual = active.stand.visualState();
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
				ActiveStand active = STANDS.get(session.id);
				if (active != null) {
					save(active);
				}
				OPEN_SESSIONS.remove(player.getUUID());
			}
		}

		for (Iterator<Map.Entry<String, ActiveStand>> iterator = STANDS.entrySet().iterator(); iterator.hasNext(); ) {
			ActiveStand active = iterator.next().getValue();
			if (!seen.contains(active.id)) {
				// The item left the online players' inventories (dropped, stored, disconnected).
				save(active);
				iterator.remove();
			} else if (active.dirty && tick - active.lastSavedTick >= SAVE_INTERVAL_TICKS) {
				save(active);
			}
		}
	}

	private static ActiveStand createActive(Player player, String id) {
		RegistryAccess registryAccess = player.level().registryAccess();
		VirtualBrewingStand stand = new VirtualBrewingStand();
		stand.setId(id);
		return new ActiveStand(id, stand, registryAccess);
	}

	/** Called when the GUI opens: assigns the id if needed and creates/loads its config file. */
	private static ActiveStand ensureStandForOpen(Player player, ItemStack stack) {
		String id = stack.get(CoasComponents.BREWING_ID);
		boolean generated = false;
		if (!BrewingStandStorage.isValidId(id)) {
			id = BrewingStandStorage.generateId();
			stack.set(CoasComponents.BREWING_ID, id);
			generated = true;
		}

		ActiveStand active = STANDS.get(id);
		boolean createFile = false;
		if (active == null) {
			active = createActive(player, id);
			boolean loaded = BrewingStandStorage.load(id, active.stand, active.registryAccess);
			if (!loaded) {
				// One-time migration from the old item-component storage.
				ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
				BrewingState state = stack.get(CoasComponents.BREWING_STATE);
				if (contents != null || state != null) {
					active.stand.restore(
							contents == null ? List.of() : contents.stream().toList(),
							state == null ? BrewingState.EMPTY : state
					);
					active.dirty = true;
				}
				createFile = true;
			}
			STANDS.put(id, active);
		}

		if (stack.has(DataComponents.CONTAINER)) {
			stack.remove(DataComponents.CONTAINER);
		}
		if (stack.has(CoasComponents.BREWING_STATE)) {
			stack.remove(CoasComponents.BREWING_STATE);
		}

		if (createFile || generated) {
			// Record the stand's current contents immediately under its new id.
			save(active);
		}

		return active;
	}

	private static void save(ActiveStand active) {
		if (active.registryAccess == null) {
			return;
		}
		if (BrewingStandStorage.save(active.id, active.stand, active.registryAccess)) {
			active.dirty = false;
		}
		active.lastSavedTick = active.lastTick;
	}
}
