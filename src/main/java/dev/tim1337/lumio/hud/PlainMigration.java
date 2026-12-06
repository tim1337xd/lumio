package dev.tim1337.lumio.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The move of 2026-11-29: the "Background" switch of the HUD panels is gone, and its off state became the Plain panel style, the panel's text
 * over the game without a surface. A config saved with the background off and no style yet gets Plain once, for all panels (the HUD theme's
 * switch) and for each panel that had its own; everything else keeps its style. Plain logic, tested without the game.
 */
public final class PlainMigration {
	/** The saved keys of the old switch: in the menu's HUD theme and on each panel. */
	public static final String HUD_BACKGROUND = "hud_background";
	public static final String PANEL_BACKGROUND = "background";

	private PlainMigration() {
	}

	/**
	 * A later move of 2026-11-29: the Panel style of all panels became the HUD theme "Plain". A config saved with the style Plain gets the theme
	 * Plain, once (the theme set before is kept to go back to); the style Glass changes nothing.
	 *
	 * @return whether the saved style is Plain and the saved theme not Plain yet
	 */
	public static boolean themeBecomesPlain(JsonObject json, String styleKey, String themeKey) {
		if (json == null) {
			return false;
		}
		try {
			JsonElement style = json.get(styleKey);
			JsonElement theme = json.get(themeKey);
			boolean plainStyle = style != null && style.isJsonPrimitive() && "PLAIN".equalsIgnoreCase(style.getAsString());
			boolean plainTheme = theme != null && theme.isJsonPrimitive() && "PLAIN".equalsIgnoreCase(theme.getAsString());
			return plainStyle && !plainTheme;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** @return whether a saved feature had the background switched off and has no saved style yet: it then gets Plain */
	public static boolean becomesPlain(JsonObject json, String backgroundKey, String styleKey) {
		if (json == null || json.has(styleKey)) {
			return false;
		}
		JsonElement background = json.get(backgroundKey);
		try {
			return background != null && background.isJsonPrimitive() && background.getAsJsonPrimitive().isBoolean() && !background.getAsBoolean();
		} catch (RuntimeException e) {
			return false;
		}
	}
}
