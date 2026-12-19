package com.aimfixer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Turns the per-round trainer data into a recommended sensitivity. */
public final class Analysis {
	/** Extra "time cost" of each missed click, in milliseconds. */
	public static final double MISS_PENALTY_MS = 400.0;

	public record Row(double option, double cmPer360, double meanMs, double missesPerTarget, double accuracy, double score) {}

	public record Result(
		List<Row> rows,
		double currentOption,
		double recommendedOption,
		double currentCm360,
		double recommendedCm360,
		double predictedGainMs,
		String verdict
	) {}

	public static Result analyse(List<Trainer.Round> scoredRounds, double baseOption, double dpi) {
		List<Row> rows = new ArrayList<>();
		for (Trainer.Round r : scoredRounds) {
			List<Double> times = new ArrayList<>(r.times);
			if (times.isEmpty()) {
				continue;
			}
			// Drop the single slowest target (usually a distraction/lapse), average the rest.
			double mean;
			if (times.size() > 3) {
				double max = times.stream().max(Double::compare).orElse(0.0);
				mean = (times.stream().mapToDouble(Double::doubleValue).sum() - max) / (times.size() - 1);
			} else {
				mean = times.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
			}
			double missesPer = (double) r.misses / times.size();
			double accuracy = (double) times.size() / (times.size() + r.misses);
			double score = mean + MISS_PENALTY_MS * missesPer;
			rows.add(new Row(r.option, SensMath.cmPer360(r.option, dpi), mean, missesPer, accuracy, score));
		}
		rows.sort(Comparator.comparingDouble(Row::cmPer360).reversed());

		double baseSpeed = SensMath.speed(baseOption);
		double[] xs = new double[rows.size()];
		double[] ys = new double[rows.size()];
		for (int i = 0; i < rows.size(); i++) {
			xs[i] = Math.log(SensMath.speed(rows.get(i).option()) / baseSpeed);
			ys[i] = rows.get(i).score();
		}

		int best = 0;
		for (int i = 1; i < rows.size(); i++) {
			if (ys[i] < ys[best]) {
				best = i;
			}
		}

		double recX = xs.length > 0 ? xs[best] : 0.0;
		double predictedGain = 0.0;
		double[] coef = fitQuadratic(xs, ys);
		if (coef != null && coef[0] > 1e-9) {
			double vertex = -coef[1] / (2.0 * coef[0]);
			double lo = min(xs);
			double hi = max(xs);
			recX = SensMath.clamp(vertex, lo, hi);
			double atRec = eval(coef, recX);
			double atBase = eval(coef, 0.0);
			predictedGain = Math.max(0.0, atBase - atRec);
		} else if (xs.length > 0) {
			double bestScore = ys[best];
			double baseScore = Double.NaN;
			for (int i = 0; i < xs.length; i++) {
				if (Math.abs(xs[i]) < 1e-9) {
					baseScore = ys[i];
				}
			}
			if (!Double.isNaN(baseScore)) {
				predictedGain = Math.max(0.0, baseScore - bestScore);
			}
		}

		double recOpt = SensMath.optionForSpeed(baseSpeed * Math.exp(recX));
		double curCm = SensMath.cmPer360(baseOption, dpi);
		double recCm = SensMath.cmPer360(recOpt, dpi);

		String verdict;
		if (rows.size() < 3) {
			verdict = "Not enough data - try again.";
		} else if (Math.abs(recX) < 0.06) {
			verdict = "Your current sensitivity is already about as good as it gets.";
		} else if (recX > 0) {
			verdict = "You aim better with a FASTER sensitivity.";
		} else {
			verdict = "You aim better with a SLOWER sensitivity.";
		}
		if (recOpt >= 0.999 && recX > 0.06) {
			verdict += " (You hit Minecraft's 200% cap - raise your mouse DPI to go faster.)";
		}

		return new Result(rows, baseOption, recOpt, curCm, recCm, predictedGain, verdict);
	}

	private static double min(double[] a) {
		double m = Double.MAX_VALUE;
		for (double v : a) {
			m = Math.min(m, v);
		}
		return m;
	}

	private static double max(double[] a) {
		double m = -Double.MAX_VALUE;
		for (double v : a) {
			m = Math.max(m, v);
		}
		return m;
	}

	private static double eval(double[] c, double x) {
		return c[0] * x * x + c[1] * x + c[2];
	}

	/** Least-squares fit y = a x^2 + b x + c. Returns {a, b, c} or null when it is not solvable. */
	private static double[] fitQuadratic(double[] x, double[] y) {
		int n = x.length;
		if (n < 3) {
			return null;
		}
		double s0 = n, s1 = 0, s2 = 0, s3 = 0, s4 = 0, t0 = 0, t1 = 0, t2 = 0;
		for (int i = 0; i < n; i++) {
			double xi = x[i];
			double x2 = xi * xi;
			s1 += xi;
			s2 += x2;
			s3 += x2 * xi;
			s4 += x2 * x2;
			t0 += y[i];
			t1 += xi * y[i];
			t2 += x2 * y[i];
		}
		double[][] m = {
			{s4, s3, s2, t2},
			{s3, s2, s1, t1},
			{s2, s1, s0, t0}
		};
		for (int col = 0; col < 3; col++) {
			int pivot = col;
			for (int r = col + 1; r < 3; r++) {
				if (Math.abs(m[r][col]) > Math.abs(m[pivot][col])) {
					pivot = r;
				}
			}
			if (Math.abs(m[pivot][col]) < 1e-12) {
				return null;
			}
			double[] tmp = m[col];
			m[col] = m[pivot];
			m[pivot] = tmp;
			for (int r = 0; r < 3; r++) {
				if (r == col) {
					continue;
				}
				double factor = m[r][col] / m[col][col];
				for (int k = col; k < 4; k++) {
					m[r][k] -= factor * m[col][k];
				}
			}
		}
		return new double[] {m[0][3] / m[0][0], m[1][3] / m[1][1], m[2][3] / m[2][2]};
	}
}
