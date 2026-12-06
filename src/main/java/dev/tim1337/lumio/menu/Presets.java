package dev.tim1337.lumio.menu;

import dev.tim1337.lumio.addon.Addons;
import dev.tim1337.lumio.api.AddonInfo;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.config.ConfigPart;
import dev.tim1337.lumio.config.ConfigUpgrade;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.SharedConfig;
import dev.tim1337.lumio.hud.HudPanelFeature;
import dev.tim1337.lumio.ui.MacTheme;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;

/**
 * The presets that ship with Lumio: a whole setup to start from, the look, the HUD and which features are on. Both share the main mod's part;
 * SkyBlock adds each installed add-on's own part (a file the add-on ships, {@code assets/<add-on id>/presets/skyblock.json}), and Vanilla turns
 * every feature of an add-on off. Nothing private is in them: what is never shared is never imported either (see {@link FeatureManager}).
 */
public final class Presets {
	/**
	 * A preset: its name and line, and the colors of its picture on the configs page (the menu theme, the accent and second color, the top and
	 * bottom of its sky).
	 */
	public record Preset(String id, String name, String note, boolean withAddons, MacTheme theme, int primary, int secondary, int skyTop, int skyBottom) {
	}

	/** The main mod's part of every preset. */
	private static final String MAIN_PART = "/assets/lumio/presets/lumio.json";

	public static final List<Preset> ALL = List.of(
		new Preset("skyblock", "SkyBlock", "With the SkyBlock helpers", true, MacTheme.COLORED, 0x0A84FF, 0x5B00FF, 0x0B0640, 0x3A1A9E),
		new Preset("vanilla", "Vanilla", "Same look, no SkyBlock", false, MacTheme.COLORED, 0x0A84FF, 0x5B00FF, 0x0B1A30, 0x1E5A9E));

	private Presets() {
	}

	/** Sets the whole setup of a preset: every part of the main mod's settings, then the add-ons' part or their features off. */
	public static void apply(Preset preset) {
		String main = read(MAIN_PART);
		if (main != null) {
			SharedConfig.importText(main, EnumSet.allOf(ConfigPart.class));
		}
		for (AddonInfo addon : Addons.loaded()) {
			String part = preset.withAddons() ? read("/assets/" + addon.id() + "/presets/" + preset.id() + ".json") : null;
			if (part != null) {
				SharedConfig.importText(part, EnumSet.allOf(ConfigPart.class));
			}
		}
		if (!preset.withAddons()) {
			// every one; a part goes off with the feature it belongs to, which remembers the parts that were on
			for (Feature feature : FeatureManager.features()) {
				if (FeatureManager.addonOf(feature) != null && !feature.isChild()) {
					feature.setEnabled(false);
				}
			}
		}
		FeatureManager.saveSoon();
	}

	/**
	 * Tells every HUD panel where a preset puts it and how large, so that a panel left there has its default place on a smaller screen like one nobody
	 * moved, also for a player who picked the preset long ago. Called once at the start, when all features are there.
	 */
	public static void tellPlaces() {
		tellPlaces(read(MAIN_PART));
		for (Preset preset : ALL) {
			if (preset.withAddons()) {
				for (AddonInfo addon : Addons.loaded()) {
					tellPlaces(read("/assets/" + addon.id() + "/presets/" + preset.id() + ".json"));
				}
			}
		}
	}

	private static void tellPlaces(String part) {
		if (part == null) {
			return;
		}
		JsonObject root;
		try {
			root = JsonParser.parseString(part).getAsJsonObject();
			// the values as they are taken over when the preset is picked
			ConfigUpgrade.upgrade(root);
		} catch (RuntimeException e) {
			Logs.warn("Could not read the places of a preset", e);
			return;
		}
		for (Feature feature : FeatureManager.features()) {
			if (feature instanceof HudPanelFeature panel && root.get(panel.id()) instanceof JsonObject values && values.has("x") && values.has("y")
				&& values.has("anchor_x") && values.has("anchor_y") && values.has("scale")) {
				panel.presetPlace(values.get("anchor_x").getAsFloat(), values.get("anchor_y").getAsFloat(), values.get("x").getAsFloat(), values.get("y").getAsFloat(),
					values.get("scale").getAsFloat());
			}
		}
	}

	private static String read(String path) {
		try (InputStream in = Presets.class.getResourceAsStream(path)) {
			return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Logs.warn("Could not read the preset {}", path, e);
			return null;
		}
	}
}
