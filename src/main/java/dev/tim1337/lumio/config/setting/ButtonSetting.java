package dev.tim1337.lumio.config.setting;

import dev.tim1337.lumio.api.feature.KeyPlace;
import dev.tim1337.lumio.api.setting.Action;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.controls.ButtonControl;
import dev.tim1337.lumio.ui.controls.PairControl;

import com.google.gson.JsonElement;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import java.util.function.UnaryOperator;

/** A button that runs an action when pressed. It has no value and is not persisted. */
public class ButtonSetting extends Setting<Void> implements Action {
	/** What a red button says while it waits for its second click. */
	public static final String CLICK_AGAIN = "Click again";

	private final Component buttonText;
	private final Runnable action;
	private final boolean destructive;

	/** Makes the control ask before it runs the action, or leaves it as it is. */
	private UnaryOperator<ButtonControl> confirm = UnaryOperator.identity();

	/** Makes the button ask for confirmation ("Sure?") first, for actions that cannot be undone. */
	public ButtonSetting confirm() {
		confirm = ButtonControl::confirm;
		return this;
	}

	/** Makes the button ask for confirmation with a text of its own, shown until the second click or for a few seconds. */
	public ButtonSetting confirm(String question) {
		confirm = control -> control.confirm(question);
		return this;
	}

	/** The key shown beside the button, or null; and the name of the feature or page the row is on, for the list of keys. */
	private KeySetting keySetting;
	private String owner = "";

	@Override
	public ButtonSetting key(KeyMapping mapping, KeyPlace place) {
		keySetting = new KeySetting(mapping, KeySetting.whereOf(place)).ownedBy(owner);
		return this;
	}

	/** Names the feature or page the row is on, for its key. */
	public void ownedBy(String name) {
		owner = name;
		if (keySetting != null) {
			keySetting.ownedBy(name);
		}
	}

	/** @return the key shown beside the button, or null */
	public KeySetting keySetting() {
		return keySetting;
	}

	/** What its key conflicts with, or else the row's own line. */
	@Override
	public String description() {
		String note = keySetting == null ? null : keySetting.description();
		return note != null ? note : super.description();
	}

	@Override
	public String searchText() {
		return keySetting == null ? super.searchText() : super.searchText() + " " + keySetting.searchText();
	}

	/**
	 * @param label       row label, shown on the left
	 * @param buttonText  text on the button
	 * @param destructive whether the action deletes something; the button is colored accordingly
	 */
	public ButtonSetting(String key, Component label, Component buttonText, boolean destructive, Runnable action) {
		super(key, label, null);
		this.buttonText = buttonText;
		this.destructive = destructive;
		this.action = action;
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
		ButtonControl button = confirm.apply(new ButtonControl(buttonText, destructive, () -> {
			action.run();
			onChanged.run();
		}));
		return keySetting == null ? button : new PairControl(button, keySetting.createControl(onChanged)).inColumn();
	}
}
