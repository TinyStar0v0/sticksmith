/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.client;

import com.tinystar.craftingonastick.Coas;
import com.tinystar.craftingonastick.chest.PortableChestLayout;
import com.tinystar.craftingonastick.chest.PortableChestMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Vanilla-style chest screen using a compact one/two-panel layout. */
public class PortableChestScreen extends AbstractContainerScreen<PortableChestMenu> {
	private final ResourceLocation texture;

	public PortableChestScreen(PortableChestMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		PortableChestLayout layout = menu.getLayout();
		this.imageWidth = layout.width();
		this.imageHeight = layout.height();
		this.inventoryLabelX = layout.inventoryX();
		// Derived from the layout instead of vanilla's "imageHeight - 94": our panel geometry
		// does not match vanilla's fixed 168px chest screen, and the magic number put this label
		// on top of the last chest row.
		this.inventoryLabelY = layout.inventoryY() - 12;
		this.texture = ResourceLocation.fromNamespaceAndPath(
				Coas.MID, "textures/gui/container/portable_chest_" + layout.size() + ".png");
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		graphics.blit(texture, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
	}
}
