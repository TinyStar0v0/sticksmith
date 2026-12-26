/*
 * Crafting on a Stick: Fabric - portable furnaces.
 */
package com.tinystar.craftingonastick.furnace;

import com.tinystar.craftingonastick.Coas;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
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

/**
 * One portable furnace per 16-hex-character id, stored in
 * {@code config/sticksmith/<id>/furnace.dat}.
 */
final class PortableFurnaceStorage {
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/furnace-storage");
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String ROOT_FOLDER = "sticksmith";
	private static final String FILE_NAME = "furnace.dat";

	private PortableFurnaceStorage() {}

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
			for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(path);
			}
			return true;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to delete portable furnace folder '{}'", dir, e);
			return false;
		}
	}

	static boolean load(String id, VirtualFurnace furnace, RegistryAccess registryAccess) {
		if (!isValidId(id)) {
			return false;
		}
		Path path = fileFor(id);
		if (!Files.isRegularFile(path)) {
			return false;
		}
		try {
			CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
			ListTag list = root.getList("Items", Tag.TAG_COMPOUND);
			List<ItemStack> items = new ArrayList<>(VirtualFurnace.SIZE);
			for (int i = 0; i < VirtualFurnace.SIZE; i++) {
				if (i < list.size()) {
					items.add(ItemStack.parseOptional(registryAccess, list.getCompound(i)));
				} else {
					items.add(ItemStack.EMPTY);
				}
			}
			furnace.restore(
					items,
					root.getInt("LitTime"),
					root.getInt("LitDuration"),
					root.getInt("CookingProgress"),
					root.getInt("CookingTotalTime")
			);
			return true;
		} catch (Exception e) {
			LOGGER.error("Failed to load portable furnace '{}' from '{}'", id, path, e);
			return false;
		}
	}

	static boolean save(String id, VirtualFurnace furnace, RegistryAccess registryAccess) {
		if (!isValidId(id) || registryAccess == null) {
			return false;
		}
		Path path = fileFor(id);
		try {
			Files.createDirectories(path.getParent());
			CompoundTag root = new CompoundTag();
			root.putString("Id", id);
			root.putString("Kind", furnace.getKind().id);

			ListTag list = new ListTag();
			for (ItemStack stack : furnace.itemsSnapshot()) {
				if (stack.isEmpty()) {
					list.add(new CompoundTag());
				} else {
					Tag saved = stack.save(registryAccess);
					list.add(saved instanceof CompoundTag compound ? compound : new CompoundTag());
				}
			}
			root.put("Items", list);
			root.putInt("LitTime", furnace.get(0));
			root.putInt("LitDuration", furnace.get(1));
			root.putInt("CookingProgress", furnace.get(2));
			root.putInt("CookingTotalTime", furnace.get(3));

			NbtIo.writeCompressed(root, path);
			return true;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to save portable furnace '{}' to '{}'", id, path, e);
			return false;
		}
	}
}
