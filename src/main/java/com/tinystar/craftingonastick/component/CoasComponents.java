/*
 * Crafting on a Stick: Fabric - unofficial port of a work by OfekN_, GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tinystar.craftingonastick.Coas;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class CoasComponents {
	private CoasComponents() {}

	/**
	 * Same shape as vanilla's {@code ItemStack.CODEC}, but with an unbounded integer count, so an
	 * infinity-chest stack moved into the 9x9 grid survives a world save instead of throwing.
	 */
	private static final Codec<ItemStack> STACK_WITH_BIG_COUNT = RecordCodecBuilder.create(instance ->
			instance.group(
					ItemStack.ITEM_NON_AIR_CODEC.fieldOf("id").forGetter(ItemStack::getItemHolder),
					Codec.intRange(0, Integer.MAX_VALUE).fieldOf("count").orElse(1).forGetter(ItemStack::getCount),
					DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
							.forGetter(ItemStack::getComponentsPatch)
			).apply(instance, ItemStack::new));

	public static final DataComponentType<BrewingState> BREWING_STATE =
			register("brewing_state", builder -> builder
					.persistent(BrewingState.CODEC)
					.networkSynchronized(ByteBufCodecs.fromCodec(BrewingState.CODEC))
					.cacheEncoding());

	/** 16-character lowercase hexadecimal id assigned the first time a portable stand is opened. */
	public static final DataComponentType<String> BREWING_ID =
			register("brewing_id", builder -> builder
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.cacheEncoding());

	/** 16-character lowercase hexadecimal id assigned the first time a portable chest is opened. */
	public static final DataComponentType<String> CHEST_ID =
			register("chest_id", builder -> builder
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.cacheEncoding());

	/** 16-character lowercase hexadecimal id assigned the first time a portable furnace is opened. */
	public static final DataComponentType<String> FURNACE_ID =
			register("furnace_id", builder -> builder
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.cacheEncoding());

	/**
	 * Client-visible state for item texture overrides.
	 * Brewing stand: 0 = idle empty, 1 = idle with potion bottles, 2 = working.
	 * Furnaces: 0 = idle, 1 = working.
	 */
	public static final DataComponentType<Integer> VISUAL_STATE =
			register("visual_state", builder -> builder
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.cacheEncoding());

	/**
	 * Empty-slot tolerant form of {@link #STACK_WITH_BIG_COUNT}: vanilla encodes a missing stack as
	 * an empty compound, because the item codec itself rejects {@code minecraft:air}.
	 */
	private static final Codec<ItemStack> OPTIONAL_STACK_WITH_BIG_COUNT =
			ExtraCodecs.optionalEmptyMap(STACK_WITH_BIG_COUNT)
					.xmap(optional -> optional.orElse(ItemStack.EMPTY),
							stack -> stack.isEmpty() ? Optional.empty() : Optional.of(stack));

	/**
	 * 9x9 grid of a portable extreme crafting table. Written with a count-safe stack codec,
	 * because vanilla's {@code ItemStack.CODEC} rejects counts above 99.
	 */
	public static final DataComponentType<List<ItemStack>> EXTREME_MATRIX =
			register("extreme_matrix", builder -> builder
					.persistent(Codec.list(OPTIONAL_STACK_WITH_BIG_COUNT)));

	/** Touch this class before any item that uses the component. */
	public static void init() {}

	private static <T> DataComponentType<T> register(String name,
			UnaryOperator<DataComponentType.Builder<T>> builder) {
		return Registry.register(
				BuiltInRegistries.DATA_COMPONENT_TYPE,
				Coas.id(name),
				builder.apply(DataComponentType.builder()).build()
		);
	}
}
