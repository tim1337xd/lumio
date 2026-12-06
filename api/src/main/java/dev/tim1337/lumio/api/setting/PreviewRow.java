package dev.tim1337.lumio.api.setting;

import dev.tim1337.lumio.api.draw.Canvas;

/** A row that draws a small picture of what the settings above it do, such as a few markers in the chosen color. It has no value. */
public interface PreviewRow extends AddonSetting<Void> {
	/** Draws the picture into its box, in menu pixels, every frame the row is shown: keep it light. */
	@FunctionalInterface
	interface Painter {
		void draw(Canvas ui, int x, int y, int width, int height);
	}
}
