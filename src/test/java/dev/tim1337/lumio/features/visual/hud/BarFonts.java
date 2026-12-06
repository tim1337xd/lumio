package dev.tim1337.lumio.features.visual.hud;

import dev.tim1337.lumio.api.experimental.draw.Draw;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

/** The info bar's two fonts as it measures them at a GUI scale, from the font files themselves: Lumio's Inter, and the game's pixel font. */
final class BarFonts {
	private static final FontRenderContext EXACT = new FontRenderContext(null, true, true);
	/** The size of Inter at one font step (a quarter of a GUI pixel), as the mod's font files name it. */
	private static final float POINTS_PER_QUARTER = 2.375f;
	private static final int SHEET = 16;
	private static final int PIXEL_SPACE = 4;
	private static final Font SEMIBOLD = inter("inter_semibold.ttf");
	private static final Font REGULAR = inter("inter.ttf");
	private static final int[] PIXEL_ADVANCE = pixelAdvances();

	private BarFonts() {
	}

	static InfoBarLayout.Measure inter(int guiScale) {
		return (text, scale, bold) -> {
			int quarters = Math.max(4, Math.round(guiScale * scale * 4f));
			Font font = (bold ? SEMIBOLD : REGULAR).deriveFont(quarters * POINTS_PER_QUARTER);
			float advance = 0f;
			for (int i = 0; i < text.length(); i++) {
				advance += (float) font.getStringBounds(text.substring(i, i + 1), EXACT).getWidth();
			}
			return (float) Math.ceil(advance) / guiScale;
		};
	}

	static InfoBarLayout.Measure pixel(int guiScale) {
		return (text, scale, bold) -> {
			int advance = 0;
			for (int i = 0; i < text.length(); i++) {
				advance += PIXEL_ADVANCE[text.charAt(i)] + (bold ? 1 : 0);
			}
			return advance * Draw.wholePixelScale(scale, guiScale);
		};
	}

	/** @return the advance of each letter in the game's font: its drawn columns and one empty one */
	private static int[] pixelAdvances() {
		try (InputStream in = BarFonts.class.getResourceAsStream("/assets/minecraft/textures/font/ascii.png")) {
			BufferedImage sheet = ImageIO.read(in);
			int cell = sheet.getWidth() / SHEET;
			int[] advance = new int[SHEET * SHEET];
			for (int c = 0; c < advance.length; c++) {
				for (int x = 0; x < cell; x++) {
					for (int y = 0; y < cell; y++) {
						if (sheet.getRGB(c % SHEET * cell + x, c / SHEET * cell + y) >>> 24 != 0) {
							advance[c] = x + 2;
						}
					}
				}
			}
			advance[' '] = PIXEL_SPACE;
			return advance;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Font inter(String file) {
		try (InputStream in = BarFonts.class.getResourceAsStream("/assets/lumio/font/" + file)) {
			return Font.createFont(Font.TRUETYPE_FONT, in);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
