package dev.tim1337.lumio.features.visual.screen;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.addon.Addons;
import dev.tim1337.lumio.api.ChatTabProvider;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.config.setting.OrderedListSetting;
import dev.tim1337.lumio.config.setting.StringSetting;

import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A line that arrives for a chat tab that is not open (2026-12-04: the game drops what its filter refuses, and the tabs are such a filter): it is stored once,
 * and its tab shows it when it is opened. For every kind of tab, against every other one.
 */
class ChatTabStoreTest {
	private static final Map<String, String> LINES = new LinkedHashMap<>();
	static {
		LINES.put("all", "Player0 found a chest ");
		LINES.put("party", "§9Party §8> §bPlayer1§f: hello ");
		LINES.put("guild", "§2Guild > §bPlayer2§f: hello ");
		LINES.put("officer", "§3Officer > Player3: hello ");
		LINES.put("private", "§dFrom §7Player4: hello ");
		LINES.put("own1", "Player5 wants to swap ");
		LINES.put("own2", "Trade: offer ");
		LINES.put("test_tab", "[Event] round ");
	}

	/** The game's chat as it adds a line and shows what its filter lets through, with the mod's hooks in it. */
	private static final class Chat {
		private final List<GuiMessage> stored = new ArrayList<>();
		private final Predicate<GuiMessage> filter;

		private Chat(Predicate<GuiMessage> otherMod) {
			filter = ModFeatures.CHAT.over(otherMod);
		}

		private void add(String text) {
			Component content = Component.literal(text);
			ChatFeature.Processed processed = ModFeatures.CHAT.process(content);
			if (processed != null) {
				stored.removeIf(message -> message.content() == processed.remove());
				content = processed.shown();
			}
			GuiMessage message = new GuiMessage(0, content, null, GuiMessageSource.SYSTEM_SERVER, null);
			if (filter.test(message) || ModFeatures.CHAT.storesHidden(filter, message)) {
				stored.addFirst(message);
				ModFeatures.CHAT.trim(stored);
			}
		}

		/** @return what a tab shows when it is opened, the oldest first */
		private List<String> open(String tab) {
			ModFeatures.CHAT.view(tab);
			return stored.reversed().stream().filter(filter).map(message -> message.content().getString()).toList();
		}
	}

	private static Object addonTabs;

	@BeforeAll
	static void bootstrap() throws ReflectiveOperationException {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
		Field tabs = Addons.class.getDeclaredField("chatTabs");
		tabs.setAccessible(true);
		addonTabs = tabs.get(null);
		tabs.set(null, new ChatTabProvider[] {new ChatTabProvider() {
			@Override
			public String tabId() {
				return "test_tab";
			}

			@Override
			public String title() {
				return "Events";
			}

			@Override
			public boolean matches(String plainText) {
				return plainText.startsWith("[Event]");
			}
		}});
		ModFeatures.CHAT.addonsLoaded();
		ModFeatures.CHAT.setEnabled(true);
		((OrderedListSetting) ModFeatures.CHAT.settingOf("tab_order")).setOn("officer", true);
		text("own1_name", "Swaps");
		text("own1_text", "wants to swap");
		text("own2_name", "Trades");
		text("own2_text", "trade:");
	}

	@AfterAll
	static void asBefore() throws ReflectiveOperationException {
		Field tabs = Addons.class.getDeclaredField("chatTabs");
		tabs.setAccessible(true);
		tabs.set(null, addonTabs);
		// the features are shared by the tests of a run
		ModFeatures.CHAT.view("all");
		for (String key : new String[] {"tab_order", "own1_name", "own1_text", "own2_name", "own2_text", "history"}) {
			ModFeatures.CHAT.settingOf(key).reset();
		}
		ModFeatures.CHAT.setEnabled(false);
	}

	private static void text(String key, String value) {
		((StringSetting) ModFeatures.CHAT.settingOf(key)).set(value);
	}

	@BeforeEach
	void cleared() {
		ModFeatures.CHAT.chatCleared();
		ModFeatures.CHAT.view("all");
		((FloatSetting) ModFeatures.CHAT.settingOf("history")).set(1500f);
	}

	@Test
	void aLineForATabThatIsNotOpenIsThereWhenItIsOpened() {
		for (String open : LINES.keySet()) {
			for (String target : LINES.keySet()) {
				if (open.equals(target)) {
					continue;
				}
				ModFeatures.CHAT.chatCleared();
				Chat chat = new Chat(null);
				ModFeatures.CHAT.view(open);
				chat.add(LINES.get(target) + "one");
				chat.add(LINES.get(open) + "between");
				chat.add(LINES.get(target) + "two");
				assertEquals(3, chat.stored.size(), "each once, with " + open + " open");
				List<String> shown = chat.open(target);
				List<String> wanted = target.equals("all") ? List.of(LINES.get(target) + "one", LINES.get(open) + "between", LINES.get(target) + "two")
					: List.of(LINES.get(target) + "one", LINES.get(target) + "two");
				assertEquals(wanted, shown, "with " + open + " open, a line for " + target);
				for (GuiMessage message : chat.stored) {
					assertNotNull(ModFeatures.CHAT.infoOf(message).time(), "with its time");
				}
			}
		}
	}

	@Test
	void aRepeatForATabThatIsNotOpenIsCountedAndShownOnce() {
		Chat chat = new Chat(null);
		ModFeatures.CHAT.view("guild");
		chat.add(LINES.get("party") + "gg");
		chat.add(LINES.get("party") + "gg");
		List<String> shown = chat.open("party");
		assertEquals(1, shown.size(), shown.toString());
		assertTrue(shown.getFirst().endsWith("gg (x2)"), shown.getFirst());
	}

	@Test
	void otherTabsLinesPushNothingOut() {
		((FloatSetting) ModFeatures.CHAT.settingOf("history")).set(100f);
		Chat chat = new Chat(null);
		chat.add(LINES.get("party") + "one");
		for (int i = 0; i < 1000; i++) {
			chat.add(LINES.get("all") + i);
		}
		assertEquals(1, chat.open("party").size(), "still in the Party tab");
		assertTrue(chat.stored.size() <= 151, "the others keep the history's length, looked through every 50 lines: " + chat.stored.size());
		for (int i = 0; i < 1000; i++) {
			chat.add(LINES.get("party") + "line " + i);
		}
		List<String> party = chat.open("party");
		assertTrue(party.size() >= 100 && party.size() <= 150, "each tab has a history of its own: " + party.size());
		assertEquals(LINES.get("party") + "line 999", party.getLast());
	}

	@Test
	void whatAnotherModsFilterRefusesStaysRefused() {
		Chat chat = new Chat(message -> !message.content().getString().contains("advert"));
		ModFeatures.CHAT.view("guild");
		chat.add(LINES.get("party") + "advert");
		chat.add(LINES.get("party") + "hello");
		assertEquals(List.of(LINES.get("party") + "hello"), chat.open("party"));
		assertEquals(1, chat.stored.size());
	}
}
