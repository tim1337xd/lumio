package dev.tim1337.lumio.menu;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The main mod's part of the presets never changes the window mode: a preset sets the look and features, not how the game's window is shown. */
class PresetFileTest {
	private static final String MAIN_PART = "/assets/lumio/presets/lumio.json";

	@Test
	void aPresetNeverChangesTheWindowMode() throws IOException {
		try (InputStream in = PresetFileTest.class.getResourceAsStream(MAIN_PART)) {
			assertNotNull(in, MAIN_PART + " is in the jar");
			JsonObject preset = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
			assertFalse(preset.has("borderless"), "the preset leaves Borderless as the player has it");
		}
	}
}
