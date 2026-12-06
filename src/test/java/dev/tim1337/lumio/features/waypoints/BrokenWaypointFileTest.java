package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** A waypoint file that cannot be read is kept beside the new one: its groups are the player's own work. */
class BrokenWaypointFileTest {
	private static final String CUT_OFF = "{\"groups\": [{\"id\": \"a\", \"name\": \"My route\", \"points\": [{\"x\": 1, \"y\"";

	@TempDir
	Path folder;

	private void breakAddOneAndSave(String name, boolean everywhere) throws IOException {
		Files.writeString(folder.resolve(name + ".json"), CUT_OFF);
		WaypointStore store = new WaypointStore(() -> folder);
		store.loadGlobal(Runnable::run);
		store.enter("one", Runnable::run);
		store.flush();
		assertTrue(store.ready());
		assertTrue(store.groups().isEmpty());
		store.add(new WaypointGroup(store.newId(), "New", 0), everywhere);
		store.saveNow();
		store.flush();
		assertTrue(Files.readString(folder.resolve(name + ".json")).contains("New"));
		assertEquals(CUT_OFF, Files.readString(folder.resolve(name + ".unreadable.bak")));
	}

	@Test
	void theGroupsEverywhere() throws IOException {
		breakAddOneAndSave("global", true);
	}

	@Test
	void theGroupsOfAScope() throws IOException {
		breakAddOneAndSave("one", false);
	}
}
