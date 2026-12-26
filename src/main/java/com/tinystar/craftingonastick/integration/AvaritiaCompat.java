/*
 * Crafting on a Stick: Fabric - soft compatibility with AvaritiaNeo (无尽贪婪Neo).
 */
package com.tinystar.craftingonastick.integration;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.chest.PortableChestContainer;
import com.tinystar.craftingonastick.chest.PortableChestTier;
import com.tinystar.craftingonastick.item.PortableChestItem;
import com.tinystar.craftingonastick.item.PortableExtremeCraftingTableItem;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Dynamically registers the AvaritiaNeo portable devices when {@code avaritia} is installed:
 * a portable Infinity Chest and a portable 9x9 Extreme Crafting Table.
 *
 * <p>Both open AvaritiaNeo's own menu, so its slot geometry, GUI textures and oversized-stack
 * handling are reused rather than reimplemented. Everything that touches AvaritiaNeo classes lives
 * behind {@link IAvaritiaHooks}, loaded reflectively: verifying a class whose bytecode mentions
 * {@code MenuInfinityChest} already forces that class to load, which crashes the game when the
 * mod is absent.
 */
public final class AvaritiaCompat {
	private AvaritiaCompat() {}

	private static final String MOD_ID = "avaritia";
	private static final String HOOKS_CLASS = "com.tinystar.craftingonastick.integration.AvaritiaHooks";
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/avaritia");

	public record ChestEntry(PortableChestTier tier, Item item, Item sourceItem) {}

	public record TableEntry(Item item, Item sourceItem) {}

	private static final List<ChestEntry> CHESTS = new ArrayList<>();
	private static final List<TableEntry> TABLES = new ArrayList<>();
	@Nullable
	private static IAvaritiaHooks hooks;

	public static boolean isPresent() {
		return hooks != null;
	}

	public static List<ChestEntry> chestEntries() {
		return List.copyOf(CHESTS);
	}

	public static List<TableEntry> tableEntries() {
		return List.copyOf(TABLES);
	}

	@Nullable
	public static Container inventoryOf(BlockEntity blockEntity) {
		return hooks == null || blockEntity == null ? null : hooks.inventoryOf(blockEntity);
	}

	public static boolean openInfinityChestMenu(Player player, PortableChestContainer container, Component title) {
		if (hooks == null) {
			LOGGER.warn("AvaritiaNeo is not loaded, cannot open the portable infinity chest");
			return false;
		}
		return hooks.openInfinityChest(player, container, title);
	}

	public static boolean openExtremeCraftingMenu(Player player, SimpleContainer matrix, Component title) {
		if (hooks == null) {
			LOGGER.warn("AvaritiaNeo is not loaded, cannot open the portable extreme crafting table");
			return false;
		}
		return hooks.openExtremeCrafting(player, matrix, title);
	}

	public static void fillExtremeMatrix(Level level, BlockPos pos, List<ItemStack> grid) {
		if (hooks != null) {
			hooks.fillExtremeMatrix(level, pos, grid);
		}
	}

	public static void init() {
		if (!FabricLoader.getInstance().isModLoaded(MOD_ID)) {
			LOGGER.info("AvaritiaNeo not present, portable extreme crafting table and infinity chest disabled");
			return;
		}
		try {
			hooks = (IAvaritiaHooks) Class.forName(HOOKS_CLASS).getDeclaredConstructor().newInstance();
		} catch (ReflectiveOperationException | LinkageError e) {
			LOGGER.error("AvaritiaNeo is installed but its hooks could not be loaded; portable devices disabled", e);
			return;
		}

		// Recipes for these outputs would reference a missing item otherwise, so they live in a
		// builtin data pack that is only registered now.
		FabricLoader.getInstance().getModContainer(Coas.MID).ifPresent(container -> {
			boolean registered = ResourceManagerHelper.registerBuiltinResourcePack(
					Coas.id("sticksmith_avaritia"),
					container,
					ResourcePackActivationType.ALWAYS_ENABLED);
			if (registered) {
				LOGGER.info("Registered AvaritiaNeo compatibility recipe pack");
			} else {
				LOGGER.warn("Failed to register AvaritiaNeo compatibility recipe pack");
			}
		});

		tryRegister();
		// Only react to AvaritiaNeo's own entries: our portable items land in the same registry,
		// and letting them re-enter tryRegister() recurses until the stack overflows.
		RegistryEntryAddedCallback.event(BuiltInRegistries.ITEM).register((rawId, id, item) -> {
			if (id != null && MOD_ID.equals(id.getNamespace())) {
				tryRegister();
			}
		});
	}

	private static void tryRegister() {
		if (CHESTS.isEmpty()) {
			Item source = BuiltInRegistries.ITEM.get(PortableChestTier.INFINITY.sourceItemId());
			if (source != Items.AIR && source instanceof BlockItem) {
				Item item = new PortableChestItem(
						new Item.Properties().stacksTo(1),
						PortableChestTier.INFINITY,
						source);
				Registry.register(BuiltInRegistries.ITEM,
						Coas.id(PortableChestTier.INFINITY.portableItemPath()), item);
				CHESTS.add(new ChestEntry(PortableChestTier.INFINITY, item, source));
				LOGGER.info("Registered portable infinity chest for {}", PortableChestTier.INFINITY.sourceItemId());
			}
		}

		if (TABLES.isEmpty()) {
			ResourceLocation tableId = ResourceLocation.fromNamespaceAndPath(MOD_ID, "extreme_crafting_table");
			Item source = BuiltInRegistries.ITEM.get(tableId);
			Block block = source == Items.AIR ? Blocks.AIR : Block.byItem(source);
			if (source != Items.AIR && block != Blocks.AIR) {
				Item item = new PortableExtremeCraftingTableItem(new Item.Properties().stacksTo(1), block);
				Registry.register(BuiltInRegistries.ITEM, Coas.id("portable_extreme_crafting_table"), item);
				TABLES.add(new TableEntry(item, source));
				LOGGER.info("Registered portable extreme crafting table for {}", tableId);
			}
		}
	}
}
