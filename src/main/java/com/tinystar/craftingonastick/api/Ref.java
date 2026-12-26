/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.api;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * A mutable reference to a value (usually an ItemStack inside some inventory),
 * so that heterogeneous storages can be written through one interface.
 */
public interface Ref<V> {
	V get();

	void set(V value);

	static <V> Ref<V> of(Supplier<V> getter, Consumer<V> setter) {
		return new Ref<>() {
			@Override
			public V get() {
				return getter.get();
			}

			@Override
			public void set(V value) {
				setter.accept(value);
			}
		};
	}

	static <V> void forEveryIndex(IntFunction<V> getter, BiConsumer<Integer, V> setter, int size, List<Ref<V>> result) {
		for (int i = 0; i < size; i++) {
			final int index = i;
			result.add(new Ref<>() {
				@Override
				public V get() {
					return getter.apply(index);
				}

				@Override
				public void set(V value) {
					setter.accept(index, value);
				}
			});
		}
	}
}
