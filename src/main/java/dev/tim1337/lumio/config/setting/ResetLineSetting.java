package dev.tim1337.lumio.config.setting;

import dev.tim1337.lumio.api.experimental.ui.ResetNumbers;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.controls.ResetLineControl;

import com.google.gson.JsonElement;

import net.minecraft.network.chat.Component;

/** A line of the window "Reset numbers": a tracker's name and its three numbers as buttons, or the titles over those columns. It has no value. */
public final class ResetLineSetting extends Setting<Void> {
	private final ResetNumbers.Tracker tracker;

	public ResetLineSetting(String key, ResetNumbers.Tracker tracker) {
		super(key, Component.literal(tracker == null ? "" : tracker.name()), null);
		this.tracker = tracker;
		if (tracker != null && tracker.note() != null) {
			setDescription(tracker.note());
		}
	}

	/** @return the line with the columns' titles */
	public static ResetLineSetting titles(String key) {
		return new ResetLineSetting(key, null);
	}

	@Override
	public JsonElement save() {
		return null;
	}

	@Override
	public void load(JsonElement json) {
	}

	@Override
	public Control createControl(Runnable onChanged) {
		return new ResetLineControl(tracker, onChanged);
	}
}
