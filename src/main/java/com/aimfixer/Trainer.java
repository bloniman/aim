package com.aimfixer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * In-world flick aim trainer.
 *
 * Targets are fixed directions (yaw/pitch) in the world, drawn on the HUD by projecting that direction through the
 * real camera. Because the camera is turned by your real mouse, the test measures your real sensitivity.
 * The trainer temporarily swaps the sensitivity option between rounds and restores it afterwards.
 */
public final class Trainer {
	private Trainer() {}

	public static final class Round {
		final double option;
		final boolean warmup;
		final int targets;
		final List<Double> times = new ArrayList<>();
		int misses;

		Round(double option, boolean warmup, int targets) {
			this.option = option;
			this.warmup = warmup;
			this.targets = targets;
		}
	}

	private enum Phase { IDLE, COUNTDOWN, ACTIVE }

	/** How much faster/slower than the typed sensitivity each scored round turns the camera. */
	private static final double[] SPEED_RATIOS = {0.55, 0.75, 1.0, 1.33, 1.8};
	private static final int WARMUP_TARGETS = 6;
	private static final int TARGETS_PER_ROUND = 12;
	private static final double HIT_RADIUS_DEG = 3.0;
	private static final long COUNTDOWN_NS = 2_000_000_000L;

	private static final Random RANDOM = new Random();

	private static Phase phase = Phase.IDLE;
	private static final List<Round> rounds = new ArrayList<>();
	private static double baseOption;
	private static double dpi;
	private static double restoreOption;
	private static int roundIdx;
	private static int targetIdx;
	private static int missesThisTarget;
	private static double targetYaw;
	private static double targetPitch;
	private static long spawnNs;
	private static long phaseEndNs;
	private static float camYaw;
	private static float camPitch;

	public static boolean isRunning() {
		return phase != Phase.IDLE;
	}

	public static void start(Minecraft mc, double typedOption, double typedDpi) {
		baseOption = typedOption;
		dpi = typedDpi;
		restoreOption = mc.options.sensitivity().get();

		rounds.clear();
		rounds.add(new Round(baseOption, true, WARMUP_TARGETS));
		List<Round> scored = new ArrayList<>();
		for (double ratio : SPEED_RATIOS) {
			scored.add(new Round(SensMath.optionForSpeedRatio(baseOption, ratio), false, TARGETS_PER_ROUND));
		}
		Collections.shuffle(scored, RANDOM);
		rounds.addAll(scored);

		roundIdx = 0;
		if (mc.player != null) {
			camYaw = mc.player.getYRot();
			camPitch = mc.player.getXRot();
		}
		enterCountdown(mc, System.nanoTime());
	}

	public static void cancel(Minecraft mc, String message) {
		if (phase == Phase.IDLE) {
			return;
		}
		phase = Phase.IDLE;
		mc.options.sensitivity().set(restoreOption);
		if (mc.player != null && message != null) {
			mc.player.displayClientMessage(Component.literal(message), false);
		}
	}

	private static void enterCountdown(Minecraft mc, long now) {
		phase = Phase.COUNTDOWN;
		phaseEndNs = now + COUNTDOWN_NS;
		mc.options.sensitivity().set(rounds.get(roundIdx).option);
	}

	/** Called at the start of every client tick. */
	public static void tick(Minecraft mc) {
		if (phase == Phase.IDLE) {
			return;
		}
		if (mc.player == null || mc.level == null || mc.screen != null) {
			cancel(mc, "AimFIXER trainer cancelled.");
			return;
		}

		// Swallow clicks so they don't break/place blocks, but count the attack clicks as shots.
		int clicks = 0;
		while (mc.options.keyAttack.consumeClick()) {
			clicks++;
		}
		mc.options.keyAttack.setDown(false);
		while (mc.options.keyUse.consumeClick()) {
			// ignored
		}
		mc.options.keyUse.setDown(false);

		long now = System.nanoTime();
		if (phase == Phase.COUNTDOWN) {
			if (now >= phaseEndNs) {
				phase = Phase.ACTIVE;
				targetIdx = 0;
				spawnTarget(camYaw, camPitch, now);
			}
			return;
		}
		for (int i = 0; i < clicks && phase == Phase.ACTIVE; i++) {
			shoot(mc, now);
		}
	}

	private static void shoot(Minecraft mc, long now) {
		Round round = rounds.get(roundIdx);
		if (angularDistance(camYaw, camPitch, targetYaw, targetPitch) <= HIT_RADIUS_DEG) {
			round.times.add((now - spawnNs) / 1_000_000.0);
			round.misses += missesThisTarget;
			targetIdx++;
			if (targetIdx >= round.targets) {
				endRound(mc, now);
			} else {
				spawnTarget(targetYaw, targetPitch, now);
			}
		} else {
			missesThisTarget++;
		}
	}

	private static void endRound(Minecraft mc, long now) {
		roundIdx++;
		if (roundIdx >= rounds.size()) {
			finish(mc);
		} else {
			enterCountdown(mc, now);
		}
	}

	private static void finish(Minecraft mc) {
		phase = Phase.IDLE;
		mc.options.sensitivity().set(restoreOption);
		List<Round> scored = new ArrayList<>();
		for (Round r : rounds) {
			if (!r.warmup) {
				scored.add(r);
			}
		}
		Analysis.Result result = Analysis.analyse(scored, baseOption, dpi);
		mc.setScreen(new ResultScreen(result, dpi));
	}

	private static void spawnTarget(double fromYaw, double fromPitch, long now) {
		double yaw;
		double pitch;
		int guard = 0;
		do {
			double dist = 25.0 + RANDOM.nextDouble() * 45.0;
			double angle = RANDOM.nextDouble() * Math.PI * 2.0;
			yaw = fromYaw + dist * Math.cos(angle);
			pitch = SensMath.clamp(fromPitch + dist * Math.sin(angle) * 0.6, -40.0, 40.0);
			guard++;
		} while (angularDistance(fromYaw, fromPitch, yaw, pitch) < 15.0 && guard < 20);
		targetYaw = yaw;
		targetPitch = pitch;
		spawnNs = now;
		missesThisTarget = 0;
	}

	// ---------------------------------------------------------------- geometry

	private static double[] direction(double yawDeg, double pitchDeg) {
		double yaw = Math.toRadians(yawDeg);
		double pitch = Math.toRadians(pitchDeg);
		return new double[] {
			-Math.sin(yaw) * Math.cos(pitch),
			-Math.sin(pitch),
			Math.cos(yaw) * Math.cos(pitch)
		};
	}

	private static double angularDistance(double yawA, double pitchA, double yawB, double pitchB) {
		double[] a = direction(yawA, pitchA);
		double[] b = direction(yawB, pitchB);
		double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
		return Math.toDegrees(Math.acos(SensMath.clamp(dot, -1.0, 1.0)));
	}

	// ---------------------------------------------------------------- HUD

	/** Called every frame from the HUD render event. */
	public static void render(GuiGraphics g) {
		if (phase == Phase.IDLE) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		Camera camera = mc.gameRenderer.getMainCamera();
		camYaw = camera.getYRot();
		camPitch = camera.getXRot();

		int w = g.guiWidth();
		int h = g.guiHeight();
		Round round = rounds.get(roundIdx);
		int scoredTotal = rounds.size() - 1;

		String title = round.warmup
			? "AimFIXER - warm-up"
			: "AimFIXER - round " + roundIdx + "/" + scoredTotal;
		g.drawCenteredString(mc.font, title, w / 2, 10, 0xFFFFFFFF);

		if (phase == Phase.COUNTDOWN) {
			double secs = Math.max(0.0, (phaseEndNs - System.nanoTime()) / 1e9);
			String what = round.warmup ? "Warm-up (not scored)" : "Sensitivity changed - get used to it";
			g.drawCenteredString(mc.font, what, w / 2, h / 2 - 30, 0xFFFFDD55);
			g.drawCenteredString(mc.font, String.format("Starting in %.1f", secs), w / 2, h / 2 - 18, 0xFFFFFFFF);
			g.drawCenteredString(mc.font, "Left-click the red targets. Esc cancels.", w / 2, h / 2 + 30, 0xFFAAAAAA);
			return;
		}

		g.drawCenteredString(mc.font, "Target " + (targetIdx + 1) + "/" + round.targets, w / 2, 22, 0xFFCCCCCC);
		drawTarget(g, mc, w, h);
	}

	private static void drawTarget(GuiGraphics g, Minecraft mc, int w, int h) {
		double[] d = direction(targetYaw, targetPitch);
		double yaw = Math.toRadians(camYaw);
		double pitch = Math.toRadians(camPitch);

		double[] fwd = direction(camYaw, camPitch);
		double[] right = {-Math.cos(yaw), 0.0, -Math.sin(yaw)};
		double[] up = {
			right[1] * fwd[2] - right[2] * fwd[1],
			right[2] * fwd[0] - right[0] * fwd[2],
			right[0] * fwd[1] - right[1] * fwd[0]
		};

		double xc = d[0] * right[0] + d[1] * right[1] + d[2] * right[2];
		double yc = d[0] * up[0] + d[1] * up[1] + d[2] * up[2];
		double zc = d[0] * fwd[0] + d[1] * fwd[1] + d[2] * fwd[2];

		double fovRad = Math.toRadians(mc.options.fov().get());
		double k = (h / 2.0) / Math.tan(fovRad / 2.0);
		double aspect = (double) w / h;
		double maxX = Math.tan(fovRad / 2.0) * aspect;
		double maxY = Math.tan(fovRad / 2.0);

		boolean onScreen = false;
		double sx = 0;
		double sy = 0;
		if (zc > 0.05) {
			double nx = xc / zc;
			double ny = yc / zc;
			if (Math.abs(nx) < maxX * 0.98 && Math.abs(ny) < maxY * 0.98) {
				sx = w / 2.0 + nx * k;
				sy = h / 2.0 - ny * k;
				onScreen = true;
			}
		}

		if (onScreen) {
			int radius = Math.max(3, (int) Math.round(Math.tan(Math.toRadians(HIT_RADIUS_DEG)) * k));
			disk(g, (int) sx, (int) sy, radius, 0xFFE02020);
			disk(g, (int) sx, (int) sy, Math.max(2, radius * 2 / 3), 0xFFFFFFFF);
			disk(g, (int) sx, (int) sy, Math.max(1, radius / 3), 0xFFE02020);
		} else {
			// Off-screen: draw a marker at the screen edge pointing toward the target.
			double dx = xc;
			double dy = -yc;
			double len = Math.hypot(dx, dy);
			if (len < 1e-6) {
				dx = 1;
				dy = 0;
				len = 1;
			}
			dx /= len;
			dy /= len;
			double ex = w / 2.0 + dx * (w / 2.0 - 24);
			double ey = h / 2.0 + dy * (h / 2.0 - 24);
			disk(g, (int) ex, (int) ey, 5, 0xFFFFDD55);
		}
	}

	private static void disk(GuiGraphics g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
		}
	}
}
