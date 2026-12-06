package dev.tim1337.lumio.features.misc.keybinds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Key combinations that cannot be read are kept beside the new file. */
class BrokenKeyCombosFileTest {
	private static final String CUT_OFF = "{\"key.lumio.menu\": [\"key.keyboard.tab\", \"key.keyb";

	@TempDir
	Path folder;

	@AfterEach
	void none() {
		KeyCombos.read(new JsonObject());
	}

	@Test
	void aBrokenFileIsKeptWhenAKeyIsBound() throws IOException {
		Path file = folder.resolve("key-combos.json");
		Files.writeString(file, CUT_OFF);
		KeyCombos.load(file);
		assertFalse(KeyCombos.any());
		KeyCombos.remember("key.lumio.zoom", new KeyCombo(List.of("key.keyboard.tab"), "key.keyboard.r"));
		KeyCombos.write(file, KeyCombos.write().toString());
		assertTrue(Files.readString(file).contains("key.lumio.zoom"));
		assertEquals(CUT_OFF, Files.readString(folder.resolve("key-combos.unreadable.bak")));
	}
}
