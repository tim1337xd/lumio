package dev.tim1337.lumio.addon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Which add-ons are off is kept beside the new file when it cannot be read. */
class BrokenAddonSwitchesFileTest {
	@TempDir
	Path folder;

	@Test
	void aBrokenFileIsKeptWhenAnAddonIsSwitched() throws IOException {
		String cutOff = "{\"disabled\": [\"one\", \"tw";
		Path file = folder.resolve("state.json");
		Files.writeString(file, cutOff);
		assertTrue(AddonSwitches.read(file).isEmpty());
		AddonSwitches.write(file, "{\"disabled\":[\"three\"]}");
		assertTrue(AddonSwitches.read(file).contains("three"));
		assertEquals(cutOff, Files.readString(folder.resolve("state.unreadable.bak")));
	}
}
