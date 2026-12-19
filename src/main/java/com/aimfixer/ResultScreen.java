package com.aimfixer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shows the trainer results and lets the player apply the recommended sensitivity. */
public class ResultScreen extends Screen {
	private final Analysis.Result result;
	private final double dpi;
	private String status = "";

	public ResultScreen(Analysis.Result result, double dpi) {
		super(Component.literal("AimFIXER results"));
		this.result = result;
		this.dpi = dpi;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int bottom = this.height / 2 + 78;
		this.addRenderableWidget(
			Button.builder(Component.literal("Apply recommended sensitivity"), b -> apply())
				.bounds(cx - 100, bottom, 200, 20)
				.build()
		);
		this.addRenderableWidget(
			Button.builder(Component.literal("Keep my current sensitivity"), b -> this.onClose())
				.bounds(cx - 100, bottom + 24, 200, 20)
				.build()
		);
	}

	private void apply() {
		this.minecraft.options.sensitivity().set(result.recommendedOption());
		this.minecraft.options.save();
		status = String.format("Applied: sensitivity set to %.1f%%.", SensMath.optionToPct(result.recommendedOption()));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int cx = this.width / 2;
		int y = this.height / 2 - 100;

		g.drawCenteredString(this.font, "AimFIXER results", cx, y, 0xFFFFFFFF);
		y += 16;
		g.drawCenteredString(this.font, result.verdict(), cx, y, 0xFFFFDD55);
		y += 16;
		g.drawCenteredString(
			this.font,
			String.format(
				"Recommended: %.1f%%  (%.1f cm/360)    You typed: %.1f%%  (%.1f cm/360)",
				SensMath.optionToPct(result.recommendedOption()), result.recommendedCm360(),
				SensMath.optionToPct(result.currentOption()), result.currentCm360()
			),
			cx, y, 0xFF88DD88
		);
		y += 14;
		if (result.predictedGainMs() >= 1.0) {
			g.drawCenteredString(
				this.font,
				String.format("Estimated gain: about %.0f ms faster per target (misses counted)", result.predictedGainMs()),
				cx, y, 0xFFCCCCCC
			);
		}
		y += 20;

		g.drawString(this.font, "Tested (slow -> fast)", cx - 150, y, 0xFFAAAAAA);
		g.drawString(this.font, "cm/360", cx - 40, y, 0xFFAAAAAA);
		g.drawString(this.font, "avg ms", cx + 10, y, 0xFFAAAAAA);
		g.drawString(this.font, "acc", cx + 60, y, 0xFFAAAAAA);
		g.drawString(this.font, "score", cx + 100, y, 0xFFAAAAAA);
		y += 12;
		for (Analysis.Row row : result.rows()) {
			g.drawString(this.font, String.format("%.1f%%", SensMath.optionToPct(row.option())), cx - 150, y, 0xFFFFFFFF);
			g.drawString(this.font, String.format("%.1f", row.cmPer360()), cx - 40, y, 0xFFFFFFFF);
			g.drawString(this.font, String.format("%.0f", row.meanMs()), cx + 10, y, 0xFFFFFFFF);
			g.drawString(this.font, String.format("%.0f%%", row.accuracy() * 100.0), cx + 60, y, 0xFFFFFFFF);
			g.drawString(this.font, String.format("%.0f", row.score()), cx + 100, y, 0xFFFFFFFF);
			y += 11;
		}
		y += 4;
		g.drawCenteredString(this.font, "Lower score is better. Run it twice - results vary with how warmed-up you are.", cx, y, 0xFF888888);
		if (!status.isEmpty()) {
			g.drawCenteredString(this.font, status, cx, this.height / 2 + 66, 0xFF55FF55);
		}
	}
}
