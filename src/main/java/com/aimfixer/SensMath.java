package com.aimfixer;

/**
 * Minecraft sensitivity maths.
 *
 * The option value o is in [0, 1] (shown in the menu as o * 200 %).
 * Vanilla turns the camera by: counts * (o * 0.6 + 0.2)^3 * 8 * 0.15 degrees,
 * i.e. degrees per mouse count = 1.2 * f^3 where f = o * 0.6 + 0.2.
 */
public final class SensMath {
	private SensMath() {}

	public static double pctToOption(double pct) {
		return clamp(pct / 200.0, 0.0, 1.0);
	}

	public static double optionToPct(double opt) {
		return opt * 200.0;
	}

	private static double factor(double opt) {
		return opt * 0.6 + 0.2;
	}

	/** Relative turning speed (proportional to degrees per count). */
	public static double speed(double opt) {
		double f = factor(opt);
		return f * f * f;
	}

	public static double degreesPerCount(double opt) {
		return 1.2 * speed(opt);
	}

	/** Centimetres of mouse travel for a full 360 degree turn. */
	public static double cmPer360(double opt, double dpi) {
		double counts = 360.0 / degreesPerCount(opt);
		return counts / dpi * 2.54;
	}

	/** Counts-per-inch times degrees-per-count: how many degrees you turn per inch of mouse travel. */
	public static double degreesPerInch(double opt, double dpi) {
		return degreesPerCount(opt) * dpi;
	}

	/** Option value that turns the camera {@code ratio} times as fast as {@code baseOpt} (clamped to the valid range). */
	public static double optionForSpeedRatio(double baseOpt, double ratio) {
		double f = factor(baseOpt) * Math.cbrt(ratio);
		return clamp((f - 0.2) / 0.6, 0.0, 1.0);
	}

	public static double optionForSpeed(double speed) {
		double f = Math.cbrt(speed);
		return clamp((f - 0.2) / 0.6, 0.0, 1.0);
	}

	public static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
