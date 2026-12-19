package com.aimfixer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The AimFIXER menu: enter sensitivity + DPI, then start the trainer. */
public class AimFixerScreen extends Screen {
	private EditBox sensBox;
	private EditBox dpiBox;
	private String error = "";

	public AimFixerScreen() {
		super(Component.literal("AimFIXER"));
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int top = this.height / 2 - 60;

		sensBox = new EditBox(this.font, cx - 50, top + 28, 100, 20, Component.literal("Sensitivity"));
		sensBox.setFilter(s -> s.matches("\\d{0,3}(\\.\\d{0,2})?"));
		double currentPct = SensMath.optionToPct(this.minecraft.options.sensitivity().get());
		sensBox.setValue(trim(currentPct));
		this.addRenderableWidget(sensBox);

		dpiBox = new EditBox(this.font, cx - 50, top + 68, 100, 20, Component.literal("DPI"));
		dpiBox.setFilter(s -> s.matches("\\d{0,6}"));
		dpiBox.setValue(Integer.toString(AimConfig.get().dpi));
		this.addRenderableWidget(dpiBox);

		this.addRenderableWidget(
			Button.builder(Component.literal("Start aim trainer"), b -> onStart())
				.bounds(cx - 100, top + 130, 200, 20)
				.build()
		);
		this.addRenderableWidget(
			Button.builder(Component.literal("Cancel"), b -> this.onClose())
				.bounds(cx - 100, top + 154, 200, 20)
				.build()
		);
	}

	private static String trim(double v) {
		String s = String.format("%.2f", v);
		if (s.contains(".")) {
			s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		}
		return s;
	}

	private Double parseSensPct() {
		try {
			double v = Double.parseDouble(sensBox.getValue());
			return (v >= 1.0 && v <= 200.0) ? v : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private Integer parseDpi() {
		try {
			int v = Integer.parseInt(dpiBox.getValue());
			return (v >= 100 && v <= 100000) ? v : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void onStart() {
		Double pct = parseSensPct();
		Integer dpi = parseDpi();
		if (pct == null) {
			error = "Sensitivity must be between 1 and 200 (%).";
			return;
		}
		if (dpi == null) {
			error = "DPI must be between 100 and 100000.";
			return;
		}
		AimConfig.get().dpi = dpi;
		AimConfig.get().save();
		this.minecraft.setScreen(null);
		Trainer.start(this.minecraft, SensMath.pctToOption(pct), dpi);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int cx = this.width / 2;
		int top = this.height / 2 - 60;

		g.drawCenteredString(this.font, "AimFIXER", cx, top - 20, 0xFFFFFFFF);
		g.drawCenteredString(this.font, "Mouse sensitivity (%, as shown in Options > Controls > Mouse)", cx, top + 16, 0xFFCCCCCC);
		g.drawCenteredString(this.font, "Mouse DPI", cx, top + 56, 0xFFCCCCCC);

		Double pct = parseSensPct();
		Integer dpi = parseDpi();
		if (pct != null && dpi != null) {
			double cm = SensMath.cmPer360(SensMath.pctToOption(pct), dpi);
			double edpi = SensMath.degreesPerInch(SensMath.pctToOption(pct), dpi);
			g.drawCenteredString(
				this.font,
				String.format("Right now: %.1f cm per 360 (%.0f degrees per inch)", cm, edpi),
				cx, top + 96, 0xFF88DD88
			);
		}
		g.drawCenteredString(this.font, "~2 minutes. Your sensitivity is changed during the test and restored afterwards.", cx, top + 112, 0xFF888888);
		if (!error.isEmpty()) {
			g.drawCenteredString(this.font, error, cx, top + 180, 0xFFFF5555);
		}
	}
}
