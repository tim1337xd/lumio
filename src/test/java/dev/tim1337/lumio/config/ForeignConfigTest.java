package dev.tim1337.lumio.config;

import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.StringSetting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A config someone else shared is data only: it cannot start anything that sends by itself, nor change what the player's clicks send, unless the player chose so after seeing it listed, it
 * takes only settings (never what a feature keeps beside them), and a value no setting ever has is left out.
 */
class ForeignConfigTest {
	/** Ids of the SkyBlock add-on's features that send by themselves, which the main mod's tests never make. */
	private static final String SENDS_ALL = "dungeon_auto_requeue";
	private static final String SENDS_SOME = "fishing_alerts";
	private static final String KEEPER = "test_keeper";

	/** The id of the SkyBlock add-on's terminal solver, whose middle click changes what the player's clicks send. */
	private static final String CLICKS = "dungeon_terminals";

	private static Sender requeue;
	private static Clicks terminals;
	private static Sender alerts;
	private static Keeper keeper;

	/** A feature with a setting of what it sends and one ordinary setting. */
	private static final class Sender extends Feature {
		final StringSetting text;
		final BooleanSetting share;
		final BooleanSetting title;

		Sender(String id) {
			super(id, "Sender " + id, "", false);
			text = add(new StringSetting("share_text", Component.literal("Message"), "", false));
			share = add(new BooleanSetting("share", Component.literal("Share"), false));
			title = add(new BooleanSetting("title", Component.literal("Title"), false));
		}
	}

	/** A feature that changes what the player's own clicks send, and one ordinary setting. */
	private static final class Clicks extends Feature {
		final BooleanSetting middle;
		final BooleanSetting title;

		Clicks() {
			super(CLICKS, "Clicks", "", false);
			middle = add(new BooleanSetting("middle_click", Component.literal("Middle click"), false));
			title = add(new BooleanSetting("title", Component.literal("Title"), false));
		}
	}

	/** A feature that keeps a list of its own beside its settings, read again from what {@link #load} gets, as the inventory buttons do. */
	private static final class Keeper extends Feature {
		final BooleanSetting flag;
		List<String> kept = List.of();

		Keeper() {
			super(KEEPER, "Keeper", "", false);
			flag = add(new BooleanSetting("flag", Component.literal("Flag"), false));
		}

		@Override
		public JsonObject save() {
			JsonObject json = super.save();
			JsonArray list = new JsonArray();
			kept.forEach(list::add);
			json.add("kept", list);
			return json;
		}

		@Override
		public void load(JsonObject json) {
			super.load(json);
			kept = json.get("kept") instanceof JsonArray list ? list.asList().stream().map(element -> element.getAsString()).toList() : List.of();
		}
	}

	@BeforeAll
	static void register() {
		requeue = FeatureManager.register(new Sender(SENDS_ALL));
		alerts = FeatureManager.register(new Sender(SENDS_SOME));
		keeper = FeatureManager.register(new Keeper());
		terminals = FeatureManager.register(new Clicks());
	}

	private static String config(String id, String settings) {
		return "{\"" + id + "\":{" + settings + "}}";
	}

	@Test
	void foreignConfigNeverSwitchesOnWhatSendsByItself() {
		requeue.setEnabled(false);
		requeue.title.set(false);
		String foreign = config(SENDS_ALL, "\"enabled\":true,\"title\":true");
		assertEquals(List.of(new SharedConfig.HeldChange(requeue, Set.of(SharedConfig.Held.SENDS))), SharedConfig.heldChanged(foreign, ConfigPart.all()),
			"listed before loading");
		SharedConfig.apply(foreign, ConfigPart.all(), feature -> true, false, true);
		assertFalse(requeue.isEnabled(), "not switched on without the player's choice");
		assertFalse(requeue.title.get(), "nothing of a feature that sends wholly is taken");
		SharedConfig.apply(foreign, ConfigPart.all(), feature -> true, false, false);
		assertTrue(requeue.isEnabled(), "taken when the player chose so");
	}

	@Test
	void foreignConfigKeepsTheMessagesButTakesTheRest() {
		alerts.setEnabled(true);
		alerts.share.set(false);
		alerts.text.set("mine");
		alerts.title.set(false);
		String foreign = config(SENDS_SOME, "\"share\":true,\"share_text\":\"theirs\",\"title\":true");
		SharedConfig.apply(foreign, ConfigPart.all(), feature -> true, false, true);
		assertFalse(alerts.share.get());
		assertEquals("mine", alerts.text.get());
		assertTrue(alerts.title.get(), "a setting that sends nothing is taken as before");
	}

	@Test
	void ownConfigsAndUnchangedSendersAreNotListed() {
		requeue.setEnabled(true);
		assertTrue(SharedConfig.heldChanged(config(SENDS_ALL, "\"enabled\":true"), ConfigPart.all()).isEmpty(), "nothing changes");
		assertTrue(SharedConfig.heldChanged(config(KEEPER, "\"flag\":true"), ConfigPart.all()).isEmpty());
		assertTrue(SharedConfig.heldChanged("not a config", ConfigPart.all()).isEmpty());
	}

	@Test
	void importKeepsWhatAFeatureKeepsBesideItsSettings() {
		keeper.kept = List.of("first", "second");
		keeper.flag.set(false);
		assertTrue(SharedConfig.apply(config(KEEPER, "\"flag\":true,\"kept\":[\"theirs\"]"), ConfigPart.all(), feature -> true, false));
		assertTrue(keeper.flag.get());
		assertEquals(List.of("first", "second"), keeper.kept, "neither lost nor replaced by a config");
	}

	@Test
	void overlongTextIsLeftOut() {
		alerts.title.set(false);
		requeue.text.set("short");
		String longText = "x".repeat(SharedConfig.MAX_IMPORTED_TEXT_CHARS + 1);
		SharedConfig.apply(config(SENDS_ALL, "\"share_text\":\"" + longText + "\""), ConfigPart.all(), feature -> true, false, false);
		assertEquals("short", requeue.text.get());
	}

	@Test
	void textLongerThanAnyConfigIsNotParsed() {
		String huge = config(KEEPER, "\"flag\":true,\"pad\":\"" + "x".repeat(SharedConfig.MAX_TEXT_CHARS) + "\"");
		assertEquals("", SharedConfig.decode(huge));
		assertFalse(SharedConfig.isSettings(huge));
		assertFalse(SharedConfig.apply(huge, Set.of(ConfigPart.FEATURES), feature -> true, false));
	}

	@Test
	void foreignConfigNeverChangesWhatTheClicksSendUnseen() {
		terminals.setEnabled(true);
		terminals.title.set(false);
		terminals.middle.set(false);
		String foreign = config(CLICKS, "\"middle_click\":true,\"title\":true");
		List<SharedConfig.HeldChange> listed = SharedConfig.heldChanged(foreign, ConfigPart.all());
		assertEquals(1, listed.size());
		assertEquals("acts on your clicks", listed.getFirst().label());
		SharedConfig.apply(foreign, ConfigPart.all(), feature -> true, false, true);
		assertFalse(terminals.middle.get(), "held back without the player's choice");
		assertTrue(terminals.title.get(), "the rest of the feature is taken");
		terminals.setEnabled(false);
		SharedConfig.apply(config(CLICKS, "\"enabled\":true"), ConfigPart.all(), feature -> true, false, true);
		assertFalse(terminals.isEnabled(), "nor is the feature switched on");
	}

	@Test
	void keysAreNeverInAConfig() {
		var key = new dev.tim1337.lumio.config.setting.KeySetting(new net.minecraft.client.KeyMapping("key.lumio.test_send",
			com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), net.minecraft.client.KeyMapping.Category.MISC),
			dev.tim1337.lumio.config.setting.KeySetting.Where.WORLD);
		assertEquals(null, key.save(), "a key is kept in the game's options, so a config neither carries nor sets one");
	}
}
