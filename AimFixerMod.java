package com.aimfixer;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class AimFixerMod implements ClientModInitializer {
	private static KeyMapping openMenuKey;

	@Override
	public void onInitializeClient() {
		openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.aimfixer.open",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			KeyMapping.Category.MISC
		));

		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			Trainer.tick(mc);
			while (openMenuKey.consumeClick()) {
				if (mc.level != null && mc.screen == null && !Trainer.isRunning()) {
					mc.setScreen(new AimFixerScreen());
				}
			}
		});

		HudRenderCallback.EVENT.register((graphics, deltaTracker) -> Trainer.render(graphics));
	}
}
