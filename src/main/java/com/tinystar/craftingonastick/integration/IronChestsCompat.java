/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.chest.PortableChestContainer;
import com.tinystar.craftingonastick.chest.PortableChestManager;
import com.tinystar.craftingonastick.chest.PortableChestTier;
import com.tinystar.craftingonastick.item.PortableChestItem;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Dynamically registers portable chests when Iron Chests ({@code ironchest}) is installed.
 * Only non-trapped, non-dirt chest tiers are mirrored.
 */
public final class IronChestsCompat {
	private IronChestsCompat() {}

	private static final String MOD_ID = "ironchest";
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/ironchest");

	public record Entry(PortableChestTier tier, Item item, Item sourceItem) {}

	private static final List<Entry> ENTRIES = new ArrayList<>();
	private static final Set<String> REGISTERED_TIERS = new HashSet<>();
	private static final Map<PortableChestTier, Object> CHEST_TYPES = new HashMap<>();
	private static final Map<PortableChestTier, MenuType<?>> MENU_TYPES = new HashMap<>();
	private static Constructor<?> screenHandlerConstructor;

	public static List<Entry> entries() {
		return List.copyOf(ENTRIES);
	}

	/**
	 * Opens Iron Chests' own {@code ChestScreenHandler}, backed by our per-id container.
	 * Iron Chests' client screen, slot layout, GUI textures and shift-click logic are
	 * therefore used directly instead of a reimplementation.
	 */
	public static boolean openChestMenu(Player player, PortableChestContainer container, PortableChestTier tier) {
		try {
			Object chestType = resolveChestType(tier);
			MenuType<?> menuType = resolveMenuType(tier);
			Constructor<?> constructor = resolveScreenHandlerConstructor();
			if (chestType == null || menuType == null || constructor == null) {
				LOGGER.warn("Iron Chests menu API unavailable for tier {}", tier.id);
				return false;
			}

			ContainerLevelAccess access = new ContainerLevelAccess() {
				@Override
				public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> biFunction) {
					// LibGui's getBlockInventory() asks the access for a Container; hand it ours.
					@SuppressWarnings("unchecked")
					T result = (T) container;
					return Optional.of(result);
				}
			};

			player.openMenu(new SimpleMenuProvider((syncId, inventory, p) -> {
				try {
					AbstractContainerMenu menu = (AbstractContainerMenu) constructor.newInstance(
							menuType, chestType, syncId, inventory, access);
					PortableChestManager.attachMenu(p, menu);
					return menu;
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException("Failed to create Iron Chests menu", e);
				}
			}, Component.translatable("block.ironchest." + tier.id + "_chest")));
			return true;
		} catch (Throwable t) {
			LOGGER.warn("Failed to open Iron Chests menu for tier {}", tier.id, t);
			return false;
		}
	}

	private static Object resolveChestType(PortableChestTier tier) throws Exception {
		Object cached = CHEST_TYPES.get(tier);
		if (cached != null) {
			return cached;
		}
		Class<?> enumClass = Class.forName("anner.ironchest.blocks.ChestTypes");
		for (Object constant : enumClass.getEnumConstants()) {
			if (((Enum<?>) constant).name().equals(tier.name())) {
				CHEST_TYPES.put(tier, constant);
				return constant;
			}
		}
		return null;
	}

	private static MenuType<?> resolveMenuType(PortableChestTier tier) throws Exception {
		MenuType<?> cached = MENU_TYPES.get(tier);
		if (cached != null) {
			return cached;
		}
		Class<?> registryClass = Class.forName("anner.ironchest.registry.ModScreenHandlerType");
		Field field = registryClass.getField(tier.name() + "_CHEST");
		Object value = field.get(null);
		if (value instanceof MenuType<?> menuType) {
			MENU_TYPES.put(tier, menuType);
			return menuType;
		}
		return null;
	}

	private static Constructor<?> resolveScreenHandlerConstructor() {
		if (screenHandlerConstructor != null) {
			return screenHandlerConstructor;
		}
		try {
			Class<?> handlerClass = Class.forName("anner.ironchest.screenhandlers.ChestScreenHandler");
			for (Constructor<?> constructor : handlerClass.getConstructors()) {
				Class<?>[] parameters = constructor.getParameterTypes();
				if (parameters.length == 5
						&& parameters[0] == MenuType.class
						&& parameters[3] == Inventory.class
						&& parameters[4] == ContainerLevelAccess.class) {
					screenHandlerConstructor = constructor;
					return constructor;
				}
			}
		} catch (Throwable t) {
			LOGGER.warn("Failed to locate Iron Chests ChestScreenHandler constructor", t);
		}
		return null;
	}

	public static void init() {
		if (!FabricLoader.getInstance().isModLoaded(MOD_ID)) {
			LOGGER.info("Iron Chests not present, portable chests disabled");
			return;
		}

		// The portable chest recipes live in an extra data pack that is only registered
		// when Iron Chests is actually installed, so their outputs always exist.
		FabricLoader.getInstance().getModContainer(Coas.MID).ifPresent(container -> {
			boolean registered = ResourceManagerHelper.registerBuiltinResourcePack(
					Coas.id("sticksmith_ironchest"),
					container,
					ResourcePackActivationType.ALWAYS_ENABLED);
			if (registered) {
				LOGGER.info("Registered Iron Chests compatibility recipe pack");
			} else {
				LOGGER.warn("Failed to register Iron Chests compatibility recipe pack");
			}
		});

		// Handle Iron Chests items registered before us.
		List<Item> existing = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			existing.add(item);
		}
		for (Item item : existing) {
			handle(ResourceLocation.tryParse(BuiltInRegistries.ITEM.getKey(item).toString()), item);
		}

		// Handle Iron Chests items registered after us.
		RegistryEntryAddedCallback.event(BuiltInRegistries.ITEM).register((rawId, id, item) -> handle(id, item));
	}

	private static void handle(ResourceLocation id, Item sourceItem) {
		if (id == null || !MOD_ID.equals(id.getNamespace())) {
			return;
		}
		String path = id.getPath();
		if (path.contains("trapped") || path.contains("dirt")
				|| path.contains("christmas") || path.contains("wood")) {
			return;
		}

		for (PortableChestTier tier : PortableChestTier.values()) {
			if (!tier.sourceItemPath().equals(path) || !REGISTERED_TIERS.add(tier.id)) {
				continue;
			}
			Item portableChest = new PortableChestItem(
					new Item.Properties().stacksTo(1),
					tier,
					sourceItem
			);
			Registry.register(BuiltInRegistries.ITEM, Coas.id(tier.portableItemPath()), portableChest);
			ENTRIES.add(new Entry(tier, portableChest, sourceItem));
			LOGGER.info("Registered portable chest for {}", id);
			return;
		}
	}
}
