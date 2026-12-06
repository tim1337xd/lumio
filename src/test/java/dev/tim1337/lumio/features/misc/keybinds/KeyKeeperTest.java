package dev.tim1337.lumio.features.misc.keybinds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * A key of Lumio or an add-on survives a game start that wrote options.txt without it (a start without Lumio, an add-on switched off) and a rename of its
 * mapping: options.txt's line wins, else the old name's line, else Lumio's copy (2026-12-05: the warp key on Mouse 5 was lost by such a start).
 */
class KeyKeeperTest {
	private static final String WARP = "key.lumio-skyblock.diana_warp";
	private static final String SLOT_BIND = "key.lumio-skyblock.slot_bind";
	private static final String FAVORITE = "key.lumio-skyblock.item_list_favorite";
	private static final String WAYPOINT = "key.lumio.waypoint_place";
	private static final String GAME_KEY = "key.attack";
	private static final String MOUSE_5 = "key.mouse.5";
	private static final String MIDDLE = "key.mouse.middle";
	private static final String UNBOUND = "key.keyboard.unknown";
	private static final List<String> REGISTERED = List.of(GAME_KEY, WARP, SLOT_BIND, FAVORITE, WAYPOINT);

	@TempDir
	Path folder;

	@AfterEach
	void none() {
		KeyKeeper.clear();
	}

	@Test
	void keysWithoutALineComeBackFromTheCopy() {
		// options.txt as a start without Lumio left it: the game's keys only
		Map<String, String> found = KeyKeeper.lost(REGISTERED, Map.of(GAME_KEY, "key.mouse.left"),
			Map.of(WARP, MOUSE_5, SLOT_BIND, "key.keyboard.l", FAVORITE, "key.keyboard.v", WAYPOINT, UNBOUND), Map.of());
		assertEquals(Map.of(WARP, MOUSE_5, SLOT_BIND, "key.keyboard.l", FAVORITE, "key.keyboard.v"), found);
	}

	@Test
	void aLineInOptionsAlwaysWinsAlsoUnbound() {
		Map<String, String> found = KeyKeeper.lost(REGISTERED, Map.of(WARP, UNBOUND, SLOT_BIND, "key.keyboard.k"),
			Map.of(WARP, MOUSE_5, SLOT_BIND, "key.keyboard.l"), Map.of());
		assertTrue(found.isEmpty(), "the player unbound or changed them in options.txt: " + found);
	}

	@Test
	void theGamesOwnKeysAreNeverTouched() {
		assertTrue(KeyKeeper.lost(List.of(GAME_KEY), Map.of(), Map.of(GAME_KEY, MOUSE_5), Map.of()).isEmpty());
		assertFalse(KeyKeeper.own(GAME_KEY));
		assertFalse(KeyKeeper.own("key.lumiox.zoom"));
		assertTrue(KeyKeeper.own(WAYPOINT));
		assertTrue(KeyKeeper.own(WARP));
	}

	@Test
	void aRenamedKeyKeepsItsKeyFromTheOldLine() {
		String oldName = "key.lumio-skyblock.warp";
		Map<String, String> renames = Map.of(oldName, WARP);
		assertEquals(Map.of(WARP, MOUSE_5), KeyKeeper.lost(REGISTERED, Map.of(oldName, MOUSE_5), Map.of(), renames));
		// the old line wins over an older copy under the old name
		assertEquals(Map.of(WARP, MOUSE_5), KeyKeeper.lost(REGISTERED, Map.of(oldName, MOUSE_5), Map.of(oldName, MIDDLE), renames));
		// without any line: the copy under the old name
		assertEquals(Map.of(WARP, MIDDLE), KeyKeeper.lost(REGISTERED, Map.of(), Map.of(oldName, MIDDLE), renames));
		// once the new name has its line, the old one is history
		assertTrue(KeyKeeper.lost(REGISTERED, Map.of(oldName, MOUSE_5, WARP, UNBOUND), Map.of(), renames).isEmpty());
	}

	@Test
	void anAddonSwitchedOffKeepsItsKeysInTheCopy() {
		KeyKeeper.clear();
		KeyKeeper.remember(WARP, MOUSE_5);
		KeyKeeper.remember(WAYPOINT, "key.keyboard.p");
		// a start without the add-on keeps Lumio's own keys only: the add-on's entry stays
		KeyKeeper.remember(WAYPOINT, "key.keyboard.o");
		assertEquals(Map.of(WARP, MOUSE_5, WAYPOINT, "key.keyboard.o"), KeyKeeper.kept());
	}

	@Test
	void theFileKeepsMouseButtonsAndLeavesOutWhatIsNotLumios() throws IOException {
		KeyKeeper.clear();
		KeyKeeper.remember(WARP, MOUSE_5);
		KeyKeeper.remember(SLOT_BIND, MIDDLE);
		Path file = folder.resolve("keys.json");
		KeyKeeper.write(file, KeyKeeper.write().toString());
		JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		json.addProperty(GAME_KEY, "key.keyboard.x");
		json.add("key.lumio.list", new JsonObject());
		Files.writeString(file, json.toString());
		KeyKeeper.clear();
		KeyKeeper.load(file);
		assertEquals(Map.of(WARP, MOUSE_5, SLOT_BIND, MIDDLE), KeyKeeper.kept());
	}

	@Test
	void aBrokenFileIsKeptBesideTheNewOne() throws IOException {
		Path file = folder.resolve("keys.json");
		String cutOff = "{\"" + WARP + "\": \"key.mou";
		Files.writeString(file, cutOff);
		KeyKeeper.clear();
		KeyKeeper.load(file);
		assertTrue(KeyKeeper.kept().isEmpty());
		KeyKeeper.remember(WARP, MOUSE_5);
		KeyKeeper.write(file, KeyKeeper.write().toString());
		assertEquals(cutOff, Files.readString(folder.resolve("keys.unreadable.bak")));
	}

	/** The names are the game's own on both versions (26.3 counts mouse buttons from 1 in SDL, 26.2 from 0 in GLFW): the same text, the same button. */
	@Test
	void mouseButtonNamesReadBackOnThisVersion() {
		for (String name : List.of(MOUSE_5, "key.mouse.4", MIDDLE, "key.mouse.8", "key.keyboard.v", "key.keyboard.left.shift")) {
			InputConstants.Key key = InputConstants.getKey(name);
			assertEquals(name, key.getName());
			assertEquals(name.startsWith("key.mouse.") ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM, key.getType(), name);
		}
		assertEquals(InputConstants.getKey("key.mouse.5"), InputConstants.Type.MOUSE.getOrCreate(InputConstants.getKey("key.mouse.5").getValue()));
	}
}
