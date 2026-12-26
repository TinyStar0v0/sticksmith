/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.brewing;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.component.BrewingState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * One portable brewing stand per 16-hex-character id, stored in
 * {@code config/sticksmith/<id>/brewing_stand.dat}.
 */
final class BrewingStandStorage {
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/brewing-storage");
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String ROOT_FOLDER = "sticksmith";
	private static final String FILE_NAME = "brewing_stand.dat";

	private BrewingStandStorage() {}

	static boolean isValidId(String id) {
		return id != null && id.matches("[0-9a-f]{16}");
	}

	static String generateId() {
		while (true) {
			byte[] bytes = new byte[8];
			RANDOM.nextBytes(bytes);
			StringBuilder builder = new StringBuilder(16);
			for (byte value : bytes) {
				builder.append(String.format(Locale.ROOT, "%02x", value));
			}
			String id = builder.toString();
			if (!Files.exists(directoryFor(id))) {
				return id;
			}
		}
	}

	private static Path directoryFor(String id) {
		return FabricLoader.getInstance().getConfigDir().resolve(ROOT_FOLDER).resolve(id);
	}

	private static Path fileFor(String id) {
		return directoryFor(id).resolve(FILE_NAME);
	}

	/** Removes the whole {@code <id>} folder once its contents have been handed back. */
	static boolean delete(String id) {
		if (!isValidId(id)) {
			return false;
		}
		Path dir = directoryFor(id);
		if (!Files.exists(dir)) {
			return true;
		}
		try (var walk = Files.walk(dir)) {
			List<Path> paths = walk.sorted(Comparator.reverseOrder()).toList();
			for (Path path : paths) {
				Files.deleteIfExists(path);
			}
			return true;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to delete portable brewing stand folder '{}'", dir, e);
			return false;
		}
	}

	static boolean load(String id, VirtualBrewingStand stand, RegistryAccess registryAccess) {
		if (!isValidId(id)) {
			return false;
		}
		Path path = fileFor(id);
		if (!Files.isRegularFile(path)) {
			return false;
		}
		try {
			CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
			List<ItemStack> items = new ArrayList<>(VirtualBrewingStand.SIZE);
			ListTag list = root.getList("Items", Tag.TAG_COMPOUND);
			for (int i = 0; i < VirtualBrewingStand.SIZE; i++) {
				if (i < list.size()) {
					items.add(ItemStack.parseOptional(registryAccess, list.getCompound(i)));
				} else {
					items.add(ItemStack.EMPTY);
				}
			}

			Item ingredient = null;
			if (root.contains("Ingredient", Tag.TAG_STRING)) {
				ResourceLocation location = ResourceLocation.tryParse(root.getString("Ingredient"));
				if (location != null) {
					ingredient = BuiltInRegistries.ITEM.getOptional(location).orElse(null);
				}
			}

			BrewingState state = new BrewingState(
					root.getInt("BrewTime"),
					root.getInt("Fuel"),
					Optional.ofNullable(ingredient)
			);
			stand.restore(items, state);
			return true;
		} catch (Exception e) {
			LOGGER.error("Failed to load portable brewing stand '{}' from '{}'", id, path, e);
			return false;
		}
	}

	static boolean save(String id, VirtualBrewingStand stand, RegistryAccess registryAccess) {
		if (!isValidId(id) || registryAccess == null) {
			return false;
		}
		Path path = fileFor(id);
		try {
			Files.createDirectories(path.getParent());
			CompoundTag root = new CompoundTag();
			root.putString("Id", id);

			ListTag list = new ListTag();
			for (ItemStack stack : stand.itemsSnapshot()) {
				if (stack.isEmpty()) {
					list.add(new CompoundTag());
				} else {
					Tag saved = stack.save(registryAccess);
					list.add(saved instanceof CompoundTag compound ? compound : new CompoundTag());
				}
			}
			root.put("Items", list);

			BrewingState state = stand.stateSnapshot();
			root.putInt("BrewTime", state.brewTime());
			root.putInt("Fuel", state.fuel());
			state.ingredient().ifPresent(item ->
					root.putString("Ingredient", BuiltInRegistries.ITEM.getKey(item).toString()));

			NbtIo.writeCompressed(root, path);
			return true;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to save portable brewing stand '{}' to '{}'", id, path, e);
			return false;
		}
	}
}
