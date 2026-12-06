package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.waypoint.WaypointStyle;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.config.setting.Setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The look of all waypoints, the player's own and those of add-ons (such as dungeon waypoints, Diana's burrows or the Hotspot Radar's guess): four
 * rows on the page's All waypoints (label size, label background, strength and how far points show). Everything else of the look is fixed at the
 * value it had by default before 2026-11-30, when fifteen rows became these four, so nothing looks different for a player who never changed them;
 * what a group decides (its marker, its label) is the group's. The style is made anew once a tick, so drawing reads one finished value.
 */
public final class WaypointLookSettings {
	/** The group's title, for the search's path. */
	static final String GROUP = "Look";
	static final String STRENGTH_KEY = "look_strength";
	/** The saved keys of the two strengths that became {@link #STRENGTH_KEY}. */
	static final String OLD_FILL_KEY = "look_fill";
	static final String OLD_BEAM_STRENGTH_KEY = "look_beam_strength";
	static final float PERCENT = 100f;
	/** A beam is never weaker than this share, as the beam's own strength never was: the strength alone may take the fill away. */
	static final float LEAST_BEAM_STRENGTH = 0.2f;

	private final WaypointLookPreviewSetting preview = new WaypointLookPreviewSetting("look_preview", this);
	private final FloatSetting textSize = new FloatSetting("look_text_size", Component.literal("Label size"), PERCENT, 50f, 200f, 0).unit("%");
	private final BooleanSetting textBackground = new BooleanSetting("look_text_background", Component.literal("Label background"), false);
	private final FloatSetting strength = new FloatSetting(STRENGTH_KEY, Component.literal("Strength"), PERCENT, 0f, 200f, 0).unit("%");
	private final FloatSetting maxDistance = new FloatSetting("look_max_distance", Component.literal("Max distance"), 0f, 0f, 512f, 0).unit(" blocks")
		.offAtZero("Any");

	private WaypointStyle style = WaypointStyle.DEFAULT;

	WaypointLookSettings() {
		strength.setDescription("Fill and beam");
	}

	/** @return the rows, in the order they show; the preview first */
	List<Setting<?>> settings() {
		return List.of(preview, textSize, textBackground, strength, maxDistance);
	}

	WaypointLookPreviewSetting preview() {
		return preview;
	}

	/** Makes the style anew from the settings; called once a tick and while the preview shows. */
	void refresh() {
		style = styleOf(textSize.get() / PERCENT, textBackground.get(), strength.get() / PERCENT, Math.round(maxDistance.get()));
	}

	/**
	 * @return the look of these four values, the rest as {@link WaypointStyle#DEFAULT} has it: the label smaller far away, with name, distance (where
	 *         a group shows one) and shadow, a box with an outline of 2 px, beams 80 blocks high where a group has one, fading when close, the icon
	 *         at its usual size
	 */
	static WaypointStyle styleOf(float textSize, boolean textBackground, float strength, int maxDistance) {
		WaypointStyle fixed = WaypointStyle.DEFAULT;
		return new WaypointStyle(textSize, fixed.textScaling(), fixed.showName(), fixed.showDistance(), fixed.textShadow(), textBackground, fixed.marker(),
			fixed.lineWidth(), strength, fixed.beam(), fixed.beamHeight(), Math.max(LEAST_BEAM_STRENGTH, strength), fixed.fadeNear(), maxDistance,
			fixed.iconSize());
	}

	/** @return the look all waypoints draw by, as of the last tick */
	public WaypointStyle style() {
		return style;
	}

	/** Turns the label background on: an older group had its own on (see {@link WaypointGroup#oldLabelBackground()}). */
	void labelBackgroundOn() {
		textBackground.set(true);
	}

	/**
	 * Moves a config of before 2026-11-30 on, before it is read: the fill and the beam strength became one Strength, which takes the fill where the
	 * player changed it, else the beam's; values at their default leave nothing behind. The other removed keys are simply not read again, and are
	 * gone from the next save. Never fails: a value that is not a number counts as not set.
	 */
	static void migrate(JsonObject json) {
		if (json == null || json.has(STRENGTH_KEY)) {
			return;
		}
		float fill = percent(json.get(OLD_FILL_KEY));
		float beam = percent(json.get(OLD_BEAM_STRENGTH_KEY));
		float chosen = fill != PERCENT ? fill : beam;
		if (chosen != PERCENT) {
			json.addProperty(STRENGTH_KEY, chosen);
		}
	}

	/** @return a saved percentage, or 100 when it is missing or no finite number */
	private static float percent(JsonElement element) {
		if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
			float value = primitive.getAsFloat();
			return Float.isFinite(value) ? value : PERCENT;
		}
		return PERCENT;
	}
}
