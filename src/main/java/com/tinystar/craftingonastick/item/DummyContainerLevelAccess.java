/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.BiFunction;

/**
 * A ContainerLevelAccess pinned to an entity instead of a real block,
 * so vanilla block menus can be opened from nowhere.
 */
public class DummyContainerLevelAccess implements ContainerLevelAccess {
	private final Entity entity;
	private BiFunction<Level, BlockPos, Object> dummySupplier;

	public DummyContainerLevelAccess(Entity entity) {
		this.entity = entity;
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> func) {
		if (dummySupplier != null) {
			return Optional.ofNullable((T) dummySupplier.apply(entity.level(), entity.blockPosition()));
		}
		return Optional.ofNullable(func.apply(entity.level(), entity.blockPosition()));
	}

	public void setDummySupplier(BiFunction<Level, BlockPos, Object> dummySupplier) {
		this.dummySupplier = dummySupplier;
	}
}
