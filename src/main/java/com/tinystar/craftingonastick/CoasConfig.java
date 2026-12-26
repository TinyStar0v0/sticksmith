/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Gson-backed config, mirroring the two files the upstream Fabric port writes
 * (a common one and a client one). Adds require_fuel for the portable brewing stand.
 */
public final class CoasConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger(Coas.class.getName() + "/config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path COMMON_PATH =
			FabricLoader.getInstance().getConfigDir().resolve("sticksmith-common.json");
	private static final Path CLIENT_PATH =
			FabricLoader.getInstance().getConfigDir().resolve("sticksmith-client.json");

	public static final CoasConfig INSTANCE = new CoasConfig();

	private CommonData common = new CommonData();
	private ClientData client = new ClientData();

	public static final class CommonData {
		/** Whether the contents of a portable station are stored back into the item when its GUI closes. */
		public boolean storeItems = true;
		/** Whether the portable brewing stand consumes blaze powder like the block does. */
		public boolean requireFuel = true;
	}

	public static final class ClientData {
		/** The kind of wheel to use, currently "round" or "list". */
		public String wheelType = "round";
	}

	private CoasConfig() {}

	public boolean storeItems() {
		return common.storeItems;
	}

	public boolean requireFuel() {
		return common.requireFuel;
	}

	public String wheelType() {
		return client.wheelType;
	}

	public void setWheelType(String wheelType) {
		client.wheelType = wheelType;
		save(CLIENT_PATH, client);
	}

	public static void load() {
		INSTANCE.common = loadOrCreate(COMMON_PATH, CommonData.class, new CommonData());
		INSTANCE.client = loadOrCreate(CLIENT_PATH, ClientData.class, new ClientData());
	}

	@SuppressWarnings("ConstantConditions") // fromJson can return null for input like "null"
	private static <T> T loadOrCreate(Path path, Class<T> clazz, T defaults) {
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				T loaded = GSON.fromJson(reader, clazz);
				if (loaded != null) {
					return loaded;
				}
			} catch (IOException | RuntimeException e) {
				LOGGER.error("Failed to read config at '{}', using defaults.", path, e);
			}
		}
		save(path, defaults);
		return defaults;
	}

	private static void save(Path path, Object data) {
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			LOGGER.error("Failed to save config at '{}'", path, e);
		}
	}
}
