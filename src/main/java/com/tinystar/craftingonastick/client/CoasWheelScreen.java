/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 *
 * MC 1.21.1 adaptation: render(GuiGraphics, ...) instead of 26.x's
 * extractRenderState(GuiGraphicsExtractor); polygons are filled immediately through
 * the GuiGraphics buffer source (see WheelPolygon), and the item preview uses
 * GuiGraphics#renderFakeItem inside the screen pose.
 */
package com.tinystar.craftingonastick.client;

import com.tinystar.craftingonastick.CoasUtils;
import com.tinystar.craftingonastick.CoasConfig;
import com.tinystar.craftingonastick.api.IWheelItem;
import com.tinystar.craftingonastick.api.Ref;
import com.tinystar.craftingonastick.network.SBOpen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;

public class CoasWheelScreen extends Screen {
	public static final List<WheelLayoutSupplier> POSSIBLE_LAYOUTS = new ArrayList<>();

	static {
		POSSIBLE_LAYOUTS.add(RoundWheelLayout.INSTANCE);
		POSSIBLE_LAYOUTS.add(ListWheelLayout.INSTANCE);
	}

	private static ItemStack lastSelection = ItemStack.EMPTY;
	private final Player player;
	private ItemStack selectionItem;
	private int selectionIndex;
	private WheelLayoutSupplier layoutSupplier = RoundWheelLayout.INSTANCE;
	private int openTick;

	public static void trigger(Minecraft minecraft, Player player) {
		List<ItemStack> options = getOptions(player);
		if (options.isEmpty()) {
			return;
		}
		ItemStack firstOption = options.get(0);
		if (options.size() == 1 || !CoasKeyMappings.OPEN_WHEEL_KEY.isDown()) {
			ClientPlayNetworking.send(new SBOpen(firstOption));
			return;
		}
		minecraft.setScreen(new CoasWheelScreen(Component.empty(), player, firstOption));
	}

	protected CoasWheelScreen(Component title, Player player, ItemStack firstOption) {
		super(title);
		this.player = player;
		this.selectionItem = firstOption;
		this.selectionIndex = 0;
		this.openTick = 0;

		String layoutName = CoasConfig.INSTANCE.wheelType();
		for (WheelLayoutSupplier possibleLayout : POSSIBLE_LAYOUTS) {
			if (possibleLayout.getSerializedName().equalsIgnoreCase(layoutName)) {
				this.layoutSupplier = possibleLayout;
				break;
			}
		}
	}

	public static List<ItemStack> getOptions(Player player) {
		List<ItemStack> allOptions = CoasUtils.getFullInventory(player)
				.stream()
				.map(Ref::get)
				.map(stack -> stack.getItem() instanceof IWheelItem item
						? item.getWheelRepresentative(player, stack)
						: ItemStack.EMPTY)
				.filter(stack -> !stack.isEmpty())
				.toList();

		// Deduplicate by item + components (the anvil tiers already share a representative).
		List<ItemStack> result = new ArrayList<>();
		for (ItemStack stack : allOptions) {
			boolean isDuplicate = false;
			for (ItemStack existing : result) {
				if (ItemStack.isSameItemSameComponents(stack, existing)) {
					isDuplicate = true;
					break;
				}
			}
			if (!isDuplicate) {
				result.add(stack);
			}
		}

		for (int i = 0; i < result.size(); i++) {
			if (ItemStack.isSameItemSameComponents(result.get(i), lastSelection)) {
				ItemStack moved = result.remove(i);
				result.add(0, moved);
				break;
			}
		}
		return result;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == 0) {
			select();
			return true;
		}
		if (button == 1) {
			int index = POSSIBLE_LAYOUTS.indexOf(layoutSupplier);
			int newIndex = (index + 1) % POSSIBLE_LAYOUTS.size();
			this.layoutSupplier = POSSIBLE_LAYOUTS.get(newIndex);
			CoasConfig.INSTANCE.setWheelType(layoutSupplier.getSerializedName());
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Do not run vanilla's blurred/menu background: keep the live world visible.
	}

	@Override
	public void tick() {
		super.tick();
		openTick++;
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (!CoasKeyMappings.OPEN_WHEEL_KEY.isDown()) {
			select();
			return true;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	private void select() {
		this.onClose();
		if (!selectionItem.isEmpty()) {
			lastSelection = selectionItem;
			ClientPlayNetworking.send(new SBOpen(selectionItem));
		}
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		super.mouseMoved(mouseX, mouseY);

		float dmx = (float) mouseX - (float) width / 2;
		float dmy = (float) mouseY - (float) height / 2;

		List<ItemStack> options = getOptions(player);
		WheelPolygon[] layout = getLayout(getLayoutSlotCount(options.size()));
		float smallestDistance = Float.POSITIVE_INFINITY;
		int newSelection = 0;
		for (int i = 0; i < layout.length; i++) {
			for (Vector2f point : layout[i].points()) {
				float distance = point.distanceSquared(dmx, dmy);
				if (distance < smallestDistance) {
					smallestDistance = distance;
					newSelection = i;
				}
			}
		}

		if (hasCloseCenter() && newSelection == 0) {
			selectionIndex = -1;
			selectionItem = ItemStack.EMPTY;
		} else {
			selectionIndex = hasCloseCenter() ? newSelection - 1 : newSelection;
			selectionItem = selectionIndex < options.size() ? options.get(selectionIndex) : ItemStack.EMPTY;
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		float t = getAnimationT(partialTick);

		graphics.fill(0, 0, this.width, this.height, applyAlpha(0x40000000, t));

		List<ItemStack> options = getOptions(player);

		int numOptions = options.size();
		if (numOptions == 0) {
			int textColor = applyAlpha(0xFFFFFFFF, t);
			graphics.drawCenteredString(this.font,
					Component.translatable("gui." + com.tinystar.craftingonastick.Coas.MID + ".selection_wheel.no_tool"),
					this.width / 2, this.height / 2, textColor);
			super.render(graphics, mouseX, mouseY, partialTick);
			return;
		}

		float centerX = this.width * 0.5f;
		float centerY = this.height * 0.5f;
		float scale = easeScale(t);

		var pose = graphics.pose();
		pose.pushPose();
		pose.translate(centerX, centerY, 0.0F);
		pose.scale(scale, scale, 1.0F);

		int slotCount = getLayoutSlotCount(numOptions);
		WheelPolygon[] layout = getLayout(slotCount);

		for (int i = 0; i < slotCount; i++) {
			WheelPolygon polygon = layout[i];
			boolean closeSlot = hasCloseCenter() && i == 0;
			int optionIndex = hasCloseCenter() ? i - 1 : i;
			boolean selected = closeSlot ? selectionIndex == -1 : selectionIndex == optionIndex;
			int baseColor = selected ? 0xFFFFFFFF : 0x80FFFFFF;
			polygon.fill(graphics, applyAlpha(baseColor, t));

			if (closeSlot) {
				graphics.drawCenteredString(this.font, Component.literal("×"),
						(int) polygon.center().x, (int) polygon.center().y - 4,
						applyAlpha(0xFFFFFFFF, t));
			} else {
				graphics.renderFakeItem(options.get(optionIndex),
						(int) polygon.center().x - 8, (int) polygon.center().y - 8);
			}

			if (selected) {
				polygon.fill(graphics, applyAlpha(0x7FFFFFFF, t));
			}
		}
		pose.popPose();

		super.render(graphics, mouseX, mouseY, partialTick);

		if (t > 0.99f && !selectionItem.isEmpty()) {
			// Only show tooltip when mostly faded in.
			graphics.renderTooltip(this.font, selectionItem, mouseX, mouseY);
		}
	}

	private float easeScale(float t) {
		// easeOutBack, like upstream
		float c1 = 1.70158f;
		float c3 = c1 + 1;
		return (float) (1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2));
	}

	private float getAnimationT(float partialTick) {
		float raw = (openTick + partialTick - 4) / 6;
		return Math.clamp(raw, 0.0f, 1.0f);
	}

	private int applyAlpha(int color, float t) {
		int a = (int) ((color >>> 24) * t) & 0xFF;
		return (a << 24) | (color & 0x00FFFFFF);
	}

	private boolean hasCloseCenter() {
		return layoutSupplier == RoundWheelLayout.INSTANCE;
	}

	private int getLayoutSlotCount(int optionCount) {
		return hasCloseCenter() ? optionCount + 1 : optionCount;
	}

	private WheelPolygon[] getLayout(int slotCount) {
		return layoutSupplier.apply(slotCount);
	}
}
