package dev.tim1337.lumio.api.experimental.draw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.draw.Canvas;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

/**
 * Bold text is as wide as it was measured, in both fonts and at every opacity, and its shadow has its letter places (2026-12-02: in the Minecraft
 * font a dark copy with other letter places lay behind the Diana mob names); the header's status gives way to the title. The fonts are modelled by
 * their advances, as the game has no fonts without its resources: the canvas draws as Lumio's does, in the face {@link BoldText#drawnBold} names.
 */
class BoldTextTest {
	private static final String[] NAMES = {"King Minos", "Minos Inquisitor", "Minos Champion", "Diana stats", "ill"};
	private static final int NAME = 0xFFFF5555;
	private static final int SHADOW = 0xC0000000;

	/** The width the last text was drawn with. */
	private float drawn;

	private final Canvas canvas = (Canvas) Proxy.newProxyInstance(Canvas.class.getClassLoader(), new Class<?>[] {Canvas.class}, (proxy, method, args) ->
		switch (method.getName()) {
			case "widthScaled" -> width((String) args[0], (Float) args[1], false);
			case "boldWidthScaled" -> width((String) args[0], (Float) args[1], true);
			case "textAtScaled" -> {
				drawn = width((String) args[0], (Float) args[3], false);
				yield null;
			}
			case "textAtScaledBold" -> {
				drawn = width((String) args[0], (Float) args[3], BoldText.drawnBold((Integer) args[4]));
				yield null;
			}
			default -> throw new UnsupportedOperationException(method.getName());
		});

	/** The game's font has a bold a pixel wider per glyph; Lumio's a bold face a little wider. */
	private static float width(String text, float scale, boolean bold) {
		float width = 0f;
		for (int i = 0; i < text.length(); i++) {
			char letter = text.charAt(i);
			boolean thin = letter == 'i' || letter == 'l' || letter == '.';
			width += Draw.pixelFont() ? (thin ? 2f : letter == ' ' ? 4f : 6f) + (bold ? 1f : 0f) : (thin ? 2.4f : 5.6f) * (bold ? 1.06f : 1f);
		}
		return width * scale;
	}

	@AfterEach
	void reset() {
		Draw.setPixelFont(false);
		Draw.setAlpha(1f);
		Draw.setZoom(1f);
	}

	@Test
	void drawnAsWideAsMeasuredBoldAndDimInBothFonts() {
		for (boolean pixelFont : new boolean[] {false, true}) {
			Draw.setPixelFont(pixelFont);
			for (float opacity : new float[] {1f, 0.97f, 0.9f, 0.4f}) {
				for (float window : new float[] {1f, 0.5f}) {
					Draw.setAlpha(window);
					int color = Draw.withOpacity(NAME, opacity);
					for (String name : NAMES) {
						canvas.textAtScaledBold(name, 0f, 0f, 0.85f, color);
						assertEquals(BoldText.width(canvas, name, 0.85f, color), drawn, 0.001f, name + " pixel font " + pixelFont + " at " + opacity * window);
					}
				}
			}
		}
	}

	@Test
	void aShadowHasItsTextsLetterPlaces() {
		for (boolean pixelFont : new boolean[] {false, true}) {
			Draw.setPixelFont(pixelFont);
			for (float window : new float[] {1f, 0.6f}) {
				Draw.setAlpha(window);
				for (float opacity : new float[] {1f, 0.4f}) {
					int color = Draw.withOpacity(NAME, opacity);
					for (String name : NAMES) {
						BoldText.shadow(canvas, name, 0.5f, 0.5f, 0.85f, Draw.withOpacity(SHADOW, opacity), color);
						float shadow = drawn;
						canvas.textAtScaledBold(name, 0f, 0f, 0.85f, color);
						assertEquals(drawn, shadow, 0.001f, name + " pixel font " + pixelFont + " at " + opacity * window);
					}
				}
			}
		}
	}

	/** The mistake this guards against: a see-through shadow drawn as bold text of its own is drawn in the regular face under an opaque bold name. */
	@Test
	void aShadowDrawnOnItsOwnWasNarrower() {
		Draw.setPixelFont(true);
		canvas.textAtScaledBold("King Minos", 0.5f, 0.5f, 1f, SHADOW);
		float shadow = drawn;
		canvas.textAtScaledBold("King Minos", 0f, 0f, 1f, NAME);
		assertEquals("King Minos".length(), drawn - shadow, 0.001f);
	}

	@Test
	void drawingAShadowLeavesTheRuleAsItWas() {
		Draw.setPixelFont(true);
		BoldText.shadow(canvas, "King Minos", 0f, 0f, 1f, SHADOW, NAME);
		assertTrue(!BoldText.drawnBold(SHADOW) && BoldText.drawnBold(NAME));
	}

	@Test
	void cutTextFitsItsRoomAsDrawnAndFollowsTheFontAndColor() {
		float room = 60f;
		String cut = null;
		for (boolean pixelFont : new boolean[] {false, true, false}) {
			Draw.setPixelFont(pixelFont);
			for (float opacity : new float[] {1f, 0.4f}) {
				int color = Draw.withOpacity(NAME, opacity);
				String shown = BoldText.fit(canvas, "Minos Inquisitor", room, 1f, color);
				assertTrue(shown.endsWith("..."), shown);
				canvas.textAtScaledBold(shown, 0f, 0f, 1f, color);
				assertTrue(drawn <= room, shown + " is " + drawn);
				if (pixelFont && opacity < 1f) {
					assertNotEquals(cut, shown, "dim text is narrower in the pixel font, so more of it fits");
				}
				cut = shown;
			}
		}
		assertEquals("ill", BoldText.fit(canvas, "ill", room, 1f, NAME));
	}

	@Test
	void theStatusGivesWayToTheTitle() {
		Draw.setPixelFont(true);
		float whole = canvas.widthScaled("54:12", PanelKit.META);
		assertEquals(PanelKit.HeaderStatus.WHOLE, PanelKit.statusBeside(canvas, whole + 9f, "54:12", true));
		assertEquals(PanelKit.HeaderStatus.DOT, PanelKit.statusBeside(canvas, whole + 8f, "54:12", true));
		assertEquals(PanelKit.HeaderStatus.NOTHING, PanelKit.statusBeside(canvas, 8f, "54:12", true));
		assertEquals(PanelKit.HeaderStatus.WHOLE, PanelKit.statusBeside(canvas, whole, "54:12", false));
		assertEquals(PanelKit.HeaderStatus.NOTHING, PanelKit.statusBeside(canvas, whole - 1f, "54:12", false));
	}
}
