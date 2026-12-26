/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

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
 * One portable chest per 16-hex-character id, stored in
 * {@code config/sticksmith/<id>/chest.dat}.
 */
final class PortableChestStorage {
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/chest-storage");
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String ROOT_FOLDER = "sticksmith";
	private static final String FILE_NAME = "chest.dat";
	/** Upper bound accepted by {@code ItemStack.CODEC}'s count field in 1.21.1. */
	private static final int MAX_CODEC_COUNT = 99;
	/** Our own field holding the real amount of a stack that exceeds {@link #MAX_CODEC_COUNT}. */
	private static final String OVERSIZE_KEY = "OversizedCount";

	private PortableChestStorage() {}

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
			LOGGER.error("Failed to delete portable chest folder '{}'", dir, e);
			return false;
		}
	}

	static boolean load(String id, PortableChestContainer container) {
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
			RegistryAccess registryAccess = container.registryAccess();
			List<ItemStack> items = new ArrayList<>(container.getContainerSize());
			for (int i = 0; i < container.getContainerSize(); i++) {
				if (i >= list.size()) {
					items.add(ItemStack.EMPTY);
					continue;
				}
				CompoundTag entry = list.getCompound(i);
				ItemStack stack = ItemStack.parseOptional(registryAccess, entry);
				int oversized = entry.getInt(OVERSIZE_KEY);
				if (oversized > 0 && !stack.isEmpty()) {
					stack.setCount(oversized);
				}
				items.add(stack);
			}
			container.restore(items);
			return true;
		} catch (Exception e) {
			LOGGER.error("Failed to load portable chest '{}' from '{}'", id, path, e);
			return false;
		}
	}

	static boolean save(String id, PortableChestContainer container) {
		if (!isValidId(id) || container.registryAccess() == null) {
			return false;
		}
		Path path = fileFor(id);
		try {
			Files.createDirectories(path.getParent());
			CompoundTag root = new CompoundTag();
			root.putString("Id", id);
			root.putString("Tier", container.tier().id);
			root.putInt("Size", container.getContainerSize());

			ListTag list = new ListTag();
			for (ItemStack stack : container.itemsSnapshot()) {
				if (stack.isEmpty()) {
					list.add(new CompoundTag());
					continue;
				}
				int amount = stack.getCount();
				ItemStack toSave = stack;
				if (amount > MAX_CODEC_COUNT) {
					// 1.21.1 serialises ItemStack through a codec that rejects counts above 99 and
					// throws on save, so an oversized stack (infinity chest) is written with a
					// placeholder count plus its real amount in our own field.
					toSave = stack.copy();
					toSave.setCount(1);
				}
				Tag saved = toSave.save(container.registryAccess());
				CompoundTag entry = saved instanceof CompoundTag compound ? compound : new CompoundTag();
				if (amount > MAX_CODEC_COUNT) {
					entry.putInt(OVERSIZE_KEY, amount);
				}
				list.add(entry);
			}
			root.put("Items", list);

			NbtIo.writeCompressed(root, path);
			return true;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to save portable chest '{}' to '{}'", id, path, e);
			return false;
		}
	}
}
