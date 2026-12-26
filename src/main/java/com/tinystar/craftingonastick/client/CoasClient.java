/*
 * Derived from Crafting on a Stick by OfekN_, licensed under GPL-3.0-or-later.
 */
package com.tinystar.craftingonastick.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.ApiStatus;

public final class CoasClient {
	private CoasClient() {}

	@ApiStatus.Internal
	public static void tick(Minecraft minecraft) {
		if (!CoasKeyMappings.OPEN_WHEEL_KEY.consumeClick()) {
			return;
		}
		if (minecraft.screen != null) {
			return;
		}
		Player player = minecraft.player;
		if (player == null) {
			return;
		}
		CoasWheelScreen.trigger(minecraft, player);
	}
}
