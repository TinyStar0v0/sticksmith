/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 *
 * MC 1.21.1 adaptation notes:
 * - Item.Properties.setId() does not exist yet (items are registered positionally).
 * - AnvilMenu.onTake() checks the block under the ContainerLevelAccess position,
 *   so the dummy access must swap in a sound-only replacement (same as upstream).
 */
package com.tinystar.craftingonastick.item;

import com.tinystar.craftingonastick.CoasConfig;
import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.chest.PortableChestTier;
import com.tinystar.craftingonastick.furnace.PortableFurnaceKind;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Registry-independent definitions of all portable tools (mirrors upstream CoasItem),
 * plus the close-time persistence used by the portable crafting table.
 */
public final class CoasItems {
	private CoasItems() {}

	public record Entry(String name, Item item) {}

	public static final class Handle<I extends Item> implements Supplier<I> {
		private final String name;
		private final Function<Item.Properties, I> constructor;
		private final UnaryOperator<Item.Properties> properties;
		private Supplier<I> bound;

		Handle(String name, Function<Item.Properties, I> constructor, UnaryOperator<Item.Properties> properties) {
			this.name = name;
			this.constructor = constructor;
			this.properties = properties;
		}

		public String getName() {
			return name;
		}

		public Function<Item.Properties, I> getConstructor() {
			return constructor;
		}

		public UnaryOperator<Item.Properties> getProperties() {
			return properties;
		}

		public void bind(Supplier<I> value) {
			if (this.bound != null) {
				throw new IllegalStateException("called bind twice for " + name);
			}
			this.bound = value;
		}

		@Override
		public I get() {
			if (this.bound == null) {
				throw new IllegalStateException("called get on an unbound item: " + name);
			}
			return this.bound.get();
		}
	}

	private static final List<Handle<?>> HANDLES = new ArrayList<>();

	private static void remember(Handle<?> handle) {
		HANDLES.add(handle);
	}

	public static List<Handle<?>> handles() {
		return List.copyOf(HANDLES);
	}

	public static List<Entry> all() {
		return HANDLES.stream().map(h -> new Entry(h.getName(), (Item) h.get())).toList();
	}

	private static boolean doPlayerHave(Player player, Handle<? extends Item> handle) {
		return CoasUtils.searchInventory(player, handle.get()).isPresent();
	}

	private static void onContainerClosed(Player player, Handle<? extends Item> handle,
			AbstractContainerMenu menu, int offset, int slotCount) {
		if (!CoasConfig.INSTANCE.storeItems()) {
			return;
		}
		if (player.isRemoved()) {
			// On world exit the inventory saves before the container closes;
			// updating it now would not persist, so upstream drops the items instead
			// and we simply keep the old behaviour of doing nothing here.
			return;
		}

		CoasUtils.searchInventory(player, handle.get(), stack -> !stack.has(DataComponents.CONTAINER))
				.ifPresent(ref -> {
					ItemStack stack = ref.get();
					ItemContainerContents result = getWorkbenchContent(menu, offset, slotCount);
					if (result != null) {
						stack.set(DataComponents.CONTAINER, result);
						ref.set(stack);
					}
				});
	}

	private static boolean shouldKeepItem(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem().canFitInsideContainerItems();
	}

	private static ItemContainerContents getWorkbenchContent(AbstractContainerMenu menu, int offset, int slotCount) {
		List<ItemStack> result = new ArrayList<>();
		for (int i = 0; i < offset; i++) {
			result.add(ItemStack.EMPTY);
		}
		boolean hasItems = false;
		for (int i = 0; i < slotCount; i++) {
			Slot slot = menu.getSlot(offset + i);
			ItemStack stack = slot.getItem();
			if (!shouldKeepItem(stack)) {
				result.add(ItemStack.EMPTY);
				continue;
			}
			hasItems = true;
			result.add(stack.copy());
			slot.set(ItemStack.EMPTY);
		}
		if (!hasItems) {
			return null;
		}
		return ItemContainerContents.fromItems(result);
	}

	// --- definitions -----------------------------------------------------------------

	public static final Handle<ItemOnAStick> CRAFTING_TABLE = createSimple(
			Blocks.CRAFTING_TABLE, "container.crafting",
			(a, b, c) -> new CraftingMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, CRAFTING_TABLE);
				}

				@Override
				public void removed(Player player) {
					onContainerClosed(player, CRAFTING_TABLE, this, 1, 9);
					super.removed(player);
				}
			});

	public static final Handle<ItemOnAStick> LOOM = createSimple(
			Blocks.LOOM, "container.loom",
			(a, b, c) -> new LoomMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, LOOM);
				}
			});

	public static final Handle<ItemOnAStick> GRINDSTONE = createSimple(
			Blocks.GRINDSTONE, "container.grindstone_title",
			(a, b, c) -> new GrindstoneMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, GRINDSTONE);
				}
			});

	public static final Handle<ItemOnAStick> CARTOGRAPHY_TABLE = createSimple(
			Blocks.CARTOGRAPHY_TABLE, "container.cartography_table",
			(a, b, c) -> new CartographyTableMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, CARTOGRAPHY_TABLE);
				}
			});

	public static final Handle<ItemOnAStick> STONECUTTER = createSimple(
			Blocks.STONECUTTER, "container.stonecutter",
			(a, b, c) -> new StonecutterMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, STONECUTTER);
				}
			});

	public static final Handle<ItemOnAStick> SMITHING_TABLE = createSimple(
			Blocks.SMITHING_TABLE, "container.upgrade",
			(a, b, c) -> new SmithingMenu(a, b, c) {
				@Override
				public boolean stillValid(Player player) {
					return doPlayerHave(player, SMITHING_TABLE);
				}
			});

	public static final Handle<ItemOnAStick> ANVIL = createAnvil(Blocks.ANVIL);
	public static final Handle<ItemOnAStick> CHIPPED_ANVIL = createAnvil(Blocks.CHIPPED_ANVIL);
	public static final Handle<ItemOnAStick> DAMAGED_ANVIL = createAnvil(Blocks.DAMAGED_ANVIL);

	/** The new device the upstream mod never had - see PortableBrewingStandItem. */
	public static final Handle<PortableBrewingStandItem> BREWING_STAND = createBrewingStand();

	public static final Handle<PortableFurnaceItem> FURNACE = createFurnace(PortableFurnaceKind.FURNACE);
	public static final Handle<PortableFurnaceItem> BLAST_FURNACE = createFurnace(PortableFurnaceKind.BLAST_FURNACE);
	public static final Handle<PortableFurnaceItem> SMOKER = createFurnace(PortableFurnaceKind.SMOKER);

	/**
	 * Hand-held helper tool. Deliberately kept out of {@link #HANDLES} so it never joins the
	 * wheel, the accessory item tags or the Trinkets / Accessories slot registration.
	 */
	public static final Handle<GrabberItem> GRABBER =
			new Handle<>("grabber", GrabberItem::new, props -> props.durability(5));

	/**
	 * Vanilla chest on a stick. Needs no other mod, so unlike the Iron Chests and AvaritiaNeo tiers
	 * it is registered here rather than from a compatibility hook.
	 */
	public static final Handle<PortableChestItem> PORTABLE_CHEST =
			new Handle<>(PortableChestTier.CHEST.portableItemPath(),
					props -> new PortableChestItem(props, PortableChestTier.CHEST, Items.CHEST),
					props -> props.stacksTo(1));

	/**
	 * Opens the player's shared ender chest inventory from anywhere. Kept out of the wheel like the
	 * other chests, so an accidental wheel click cannot dump you into it mid-fight.
	 */
	public static final Handle<PortableEnderChestItem> PORTABLE_ENDER_CHEST =
			new Handle<>("portable_ender_chest", PortableEnderChestItem::new, props -> props.stacksTo(1));

	/**
	 * Disposable 27-slot bin: everything left inside is destroyed when the screen closes. Also kept
	 * out of the wheel, because a mis-click there would silently delete a stack.
	 */
	public static final Handle<TrashCanItem> TRASH_CAN =
			new Handle<>("trash_can", TrashCanItem::new, props -> props.stacksTo(1));

	public static List<Handle<?>> extraHandles() {
		return List.of(GRABBER, PORTABLE_CHEST, PORTABLE_ENDER_CHEST, TRASH_CAN);
	}

	private static Handle<ItemOnAStick> createSimple(Block block, String containerKey, MinecraftMenuBuilder builder) {
		String name = blockKey(block);
		Handle<ItemOnAStick> handle = new Handle<>(name,
				props -> new ItemOnAStick(props, block, containerKey, builder),
				CoasItems::stickProperties);
		remember(handle);
		return handle;
	}

	private static Handle<PortableBrewingStandItem> createBrewingStand() {
		String name = blockKey(Blocks.BREWING_STAND);
		Handle<PortableBrewingStandItem> handle = new Handle<>(name,
				props -> new PortableBrewingStandItem(props, Blocks.BREWING_STAND, "container.brewing"),
				CoasItems::stickProperties);
		remember(handle);
		return handle;
	}

	private static Handle<PortableFurnaceItem> createFurnace(PortableFurnaceKind kind) {
		Handle<PortableFurnaceItem> handle = new Handle<>(blockKey(kind.block),
				props -> new PortableFurnaceItem(props, kind),
				CoasItems::stickProperties);
		remember(handle);
		return handle;
	}

	private static Handle<ItemOnAStick> createAnvil(Block block) {
		Handle<ItemOnAStick> handle = new Handle<>(blockKey(block), props -> {
			// The dummy access is captured so onTake can swap the vanilla
			// "damage the block in the world" step for item damage.
			final DummyContainerLevelAccess[] accessRef = new DummyContainerLevelAccess[1];
			return new ItemOnAStick(props, block, "container.repair",
					(a, b, c) -> {
						accessRef[0] = (DummyContainerLevelAccess) c;
						return new AnvilMenu(a, b, c) {
							@Override
							public boolean stillValid(Player player) {
								return doPlayerHave(player, DAMAGED_ANVIL)
										|| doPlayerHave(player, CHIPPED_ANVIL)
										|| doPlayerHave(player, ANVIL);
							}

							@Override
							protected void onTake(Player player, ItemStack carried) {
								DummyContainerLevelAccess dummy = accessRef[0];
								if (dummy != null) {
									dummy.setDummySupplier((level, pos) -> {
										level.levelEvent(
												damageAnvil(player, 0.12F)
														? LevelEvent.SOUND_ANVIL_BROKEN
														: LevelEvent.SOUND_ANVIL_USED,
												player.blockPosition(),
												0);
										return null;
									});
								}
								try {
									super.onTake(player, carried);
								} finally {
									if (dummy != null) {
										dummy.setDummySupplier(null);
									}
								}
							}
						};
					}) {
				// All three anvil tiers share one wheel slot, shown as a plain anvil.
				@Override
				public ItemStack getWheelRepresentative(Player player, ItemStack stack) {
					return stack.transmuteCopy(ANVIL.get(), 1);
				}
			};
		}, CoasItems::stickProperties);
		remember(handle);
		return handle;
	}

	private static Item.Properties stickProperties(Item.Properties properties) {
		return properties.stacksTo(1);
	}

	private static String blockKey(Block block) {
		// e.g. "crafting_table" - same naming upstream uses for its item ids
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
	}

	/** Upstream's anvil wear: damaged -> gone, chipped -> damaged, anvil -> chipped. */
	private static boolean damageAnvil(Player player, float breakChance) {
		if (player.getAbilities().instabuild || player.getRandom().nextFloat() >= breakChance) {
			return false;
		}

		Optional<Ref<ItemStack>> anvilRef = CoasUtils.searchInventory(player, DAMAGED_ANVIL.get());
		if (anvilRef.isPresent()) {
			anvilRef.get().set(ItemStack.EMPTY);
			return true;
		}

		anvilRef = CoasUtils.searchInventory(player, CHIPPED_ANVIL.get());
		if (anvilRef.isPresent()) {
			anvilRef.get().set(anvilRef.get().get().transmuteCopy(DAMAGED_ANVIL.get(), 1));
			return false;
		}

		anvilRef = CoasUtils.searchInventory(player, ANVIL.get());
		if (anvilRef.isPresent()) {
			anvilRef.get().set(anvilRef.get().get().transmuteCopy(CHIPPED_ANVIL.get(), 1));
			return false;
		}

		return false;
	}
}
