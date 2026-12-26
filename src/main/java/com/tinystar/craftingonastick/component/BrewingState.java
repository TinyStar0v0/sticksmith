/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.Optional;

/**
 * Progress of a portable brewing stand that cannot live in the {@code minecraft:container}
 * component: current brew countdown, remaining fuel batches, and the ingredient item
 * the countdown belongs to (so opening the GUI again does not reset an in-progress brew).
 */
public record BrewingState(int brewTime, int fuel, Optional<Item> ingredient) {
	public static final BrewingState EMPTY = new BrewingState(0, 0, Optional.empty());

	public static final Codec<BrewingState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.intRange(0, 400).fieldOf("brew_time").forGetter(BrewingState::brewTime),
			Codec.intRange(0, 20).fieldOf("fuel").forGetter(BrewingState::fuel),
			BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("ingredient").forGetter(BrewingState::ingredient)
	).apply(instance, BrewingState::new));
}
