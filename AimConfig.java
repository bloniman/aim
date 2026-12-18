package com.aimfixer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Remembers the last DPI the player typed in. Stored in config/aimfixer.json. */
public final class AimConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("aimfixer.json");

	public int dpi = 800;

	private static AimConfig instance;

	public static AimConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static AimConfig load() {
		try {
			if (Files.exists(PATH)) {
				AimConfig cfg = GSON.fromJson(Files.readString(PATH), AimConfig.class);
				if (cfg != null && cfg.dpi >= 100 && cfg.dpi <= 100000) {
					return cfg;
				}
			}
		} catch (Exception ignored) {
			// fall through to defaults
		}
		return new AimConfig();
	}

	public void save() {
		try {
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException ignored) {
			// best effort
		}
	}
}
