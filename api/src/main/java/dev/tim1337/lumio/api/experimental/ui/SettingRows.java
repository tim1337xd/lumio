package dev.tim1337.lumio.api.experimental.ui;

import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.setting.AddonSetting;
import dev.tim1337.lumio.api.setting.Choice;
import dev.tim1337.lumio.api.setting.ColorChoice;
import dev.tim1337.lumio.api.setting.MultiToggle;
import dev.tim1337.lumio.api.setting.TextInput;
import dev.tim1337.lumio.api.spi.Backend;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Settings rows beyond the usual ones, for a tidy settings sheet: a row with several buttons (and, if wanted, a choice in it), highlighted for the
 * row that matters most; colors for chip switches; and a question the sheet asks before something changes, with what was found and a choice.
 */
public final class SettingRows {
	/** How a button looks: a usual one, the main one (in the accent) or one that removes something (red). */
	public enum Kind {
		NORMAL, PRIMARY, DANGER
	}

	/** A button of a row: its name, its look and what a click does. */
	public record Button(String label, Kind kind, Runnable action) {
	}

	/**
	 * A question before something changes: the title and under it what was found, a choice between a few options (or none), and
	 * Cancel and a confirming button.
	 *
	 * @param options the options to choose from, such as Merge and Replace; empty for none
	 * @param confirm the name of the confirming button, such as "Import"
	 * @param chosen  what a click on the confirming button does, with the option chosen (0 without options)
	 */
	public record Question(String title, String detail, List<String> options, int option, String confirm, IntConsumer chosen) {
		public Question {
			options = List.copyOf(options);
		}
	}

	/** What the main mod provides for the rows. */
	public interface Provider {
		AddonSetting<Void> buttons(String key, Component label, Supplier<String> subtext, boolean highlighted, Choice<?> inline,
			Supplier<List<Button>> buttons);

		void colors(MultiToggle chips, int[] rgb);

		void color(AddonSetting<Void> row, ColorChoice color);

		void viewOnly(MultiToggle choices);

		void whenEmpty(TextInput field, Supplier<String> text);

		AddonSetting<Void> link(String key, String text, AddonFeature target, boolean inCard);

		AddonSetting<Void> table(String key, Component label, int[] rowRgb, List<MultiToggle> columns);

		void ask(Question question);
	}

	private SettingRows() {
	}

	/**
	 * @param label       the row's title
	 * @param subtext     the line under the title, read when drawn (null or empty for none)
	 * @param highlighted whether the row stands out, in the accent
	 * @param inline      a choice shown as a small segmented control before the buttons, or null
	 * @param buttons     the buttons, read when drawn (they may change, such as Delete becoming Undo)
	 * @return a row of buttons, which has no value of its own
	 */
	public static AddonSetting<Void> buttons(String key, Component label, Supplier<String> subtext, boolean highlighted, Choice<?> inline,
		Supplier<List<Button>> buttons) {
		return Backend.get().rows().buttons(key, label, subtext, highlighted, inline, buttons);
	}

	/** Colors the chips of a chip switch, one 0xRRGGBB per option, in their order. */
	public static void colors(MultiToggle chips, int... rgb) {
		Backend.get().rows().colors(chips, rgb);
	}

	/**
	 * Shows a color's swatch in a row of buttons, before them; a click opens its picker. The color is a setting of its own, saved under its own key: add
	 * it to the feature as well, hidden, as the row shows it.
	 *
	 * @param row made by {@link #buttons}
	 */
	public static void color(AddonSetting<Void> row, ColorChoice color) {
		Backend.get().rows().color(row, color);
	}

	/** Makes a chip switch or list show switches that are settings of their own, each saved under its own key: the row itself saves nothing. */
	public static void viewOnly(MultiToggle choices) {
		Backend.get().rows().viewOnly(choices);
	}

	/** Gives an empty text field its grey text, read when drawn, instead of "Not set": such as what is used while nothing is typed. The value stays empty. */
	public static void whenEmpty(TextInput field, Supplier<String> text) {
		Backend.get().rows().whenEmpty(field, text);
	}

	/**
	 * @param text   what the link is about, such as "Price and style"
	 * @param inCard whether it stands among other rows of a group, on their card; otherwise in a group of its own, without a card
	 * @return a quiet row for the end of a sheet that opens another feature's settings: the text, an arrow and that feature's name; it has no value
	 */
	public static AddonSetting<Void> link(String key, String text, AddonFeature target, boolean inCard) {
		return Backend.get().rows().link(key, text, target, inCard);
	}

	/**
	 * Shows several lists of the same things as one table: the things down, a list per column, a tick where they meet. A click on a column's name ticks or
	 * clears it. The columns are settings of their own, saved under their own keys and found by their own names: add them to the feature as well; they
	 * have no rows then.
	 *
	 * @param label   the quiet text over the things' names, such as "Tick what you want"
	 * @param rowRgb  the names' colors (0xRRGGBB), one per thing, or empty for the text's color
	 * @param columns lists with the same things in the same order
	 * @return the row, which has no value of its own
	 */
	public static AddonSetting<Void> table(String key, Component label, int[] rowRgb, List<MultiToggle> columns) {
		return Backend.get().rows().table(key, label, rowRgb, columns);
	}

	/** Asks a question in the open settings sheet, under the row whose button was clicked; nothing changes before the player confirms. */
	public static void ask(Question question) {
		Backend.get().rows().ask(question);
	}
}
