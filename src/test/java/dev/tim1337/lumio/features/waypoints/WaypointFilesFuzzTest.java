package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.util.FuzzText;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * Waypoint files and pasted lists from anyone: no text makes a parser throw or fail with an error, every point read is a block of a world, the
 * counts stay bounded, and no scope becomes a file outside the waypoints folder or a name Windows takes for a device.
 */
class WaypointFilesFuzzTest {
	private static void checkPoints(List<WaypointGroup> groups) {
		for (WaypointGroup group : groups) {
			assertTrue(group.points().size() <= WaypointGroup.MAX_POINTS);
			for (Waypoint point : group.points()) {
				assertTrue(WaypointJson.inWorld(point.x(), point.y(), point.z()), point.x() + " " + point.y() + " " + point.z());
			}
		}
	}

	@Test
	void anyTextIsReadOrRefusedWithoutAnError() {
		for (String text : FuzzText.cases(20261205L, 3000, 60)) {
			WaypointImport.Result result = WaypointImport.read(text);
			if (result != null) {
				checkPoints(result.groups().stream().map(WaypointImport.Read::group).toList());
			}
			CoordParser.all(text, WaypointGroup.MAX_POINTS);
			CoordParser.first(text);
			CoordParser.inChat(text);
		}
	}

	@Test
	void aSavedFileOfAnyShapeKeepsOnlyWorldBlocks() {
		for (String text : FuzzText.cases(7L, 2000, 40)) {
			JsonObject root;
			try {
				root = com.google.gson.JsonParser.parseString(text).getAsJsonObject();
			} catch (RuntimeException e) {
				continue;
			}
			checkPoints(WaypointJson.read(root, saved -> "g"));
		}
		String nonsense = "{\"lumio_waypoints\":1,\"groups\":[{\"points\":[{\"x\":1e999,\"y\":1,\"z\":1},{\"x\":\"NaN\",\"y\":1,\"z\":1},{\"x\":2,\"y\":9999,\"z\":1},"
			+ "{\"x\":3,\"y\":64,\"z\":-3}]}]}";
		List<WaypointGroup> groups = WaypointImport.read(nonsense).groups().stream().map(WaypointImport.Read::group).toList();
		assertTrue(groups.getFirst().points().size() == 1, "only the block in the world");
	}

	@Test
	void scopeNamesStayInTheFolderAndAreNoDevices() {
		Path folder = Path.of("waypoints").toAbsolutePath();
		Random random = new Random(3);
		String alphabet = "aZ09./\\:*?\"<>| -_.\u0000\u202E§con";
		for (int i = 0; i < 5000; i++) {
			StringBuilder scope = new StringBuilder();
			for (int c = random.nextInt(120); c > 0; c--) {
				scope.append(alphabet.charAt(random.nextInt(alphabet.length())));
			}
			checkScope(folder, scope.toString());
		}
		for (String scope : new String[]{"", ".", "..", "../x", "/etc", "C:\\x", "con", "CON", "nul.txt", "com1", "lpt9.x", "aux", "global", "GLOBAL", "prn"}) {
			checkScope(folder, scope);
		}
	}

	private static void checkScope(Path folder, String scope) {
		String name = WaypointStore.scopeName(scope);
		Path file = folder.resolve(name + ".json").normalize();
		assertTrue(file.getParent().equals(folder), scope + " -> " + name);
		assertFalse(name.isEmpty() || name.startsWith(".") || name.equals(WaypointStore.GLOBAL), name);
		assertTrue(name.matches("[a-z0-9._-]{1,81}"), name);
		assertFalse(name.matches("(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?"), scope + " -> " + name);
	}
}
