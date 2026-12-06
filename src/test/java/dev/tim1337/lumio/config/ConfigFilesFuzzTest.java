package dev.tim1337.lumio.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.util.FuzzText;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Random;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

/**
 * Settings files and configs from anyone: no text makes the import throw (a deep nesting no stack overflow), a text that unpacks to more than any
 * config is refused, a settings file far too large is moved aside unread, and no config name becomes a path out of the configs folder or a device.
 */
class ConfigFilesFuzzTest {
	@TempDir
	Path folder;

	@Test
	void anyTextIsAppliedOrRefusedWithoutAnError() {
		for (String text : FuzzText.cases(11L, 3000, 60)) {
			SharedConfig.isSettings(text);
			SharedConfig.partsIn(text);
			SharedConfig.comparable(text);
			SharedConfig.heldChanged(text, ConfigPart.all());
			SharedConfig.apply(text, Set.of(ConfigPart.FEATURES), feature -> false, false);
			SharedConfig.apply(SharedConfig.encode(text), Set.of(ConfigPart.FEATURES), feature -> false, false);
		}
	}

	@Test
	void textThatUnpacksToTooMuchIsRefused() throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
			byte[] zeros = new byte[1 << 20];
			for (int i = 0; i < 64; i++) {
				zip.write(zeros);
			}
		}
		String packed = "LUMIO1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		assertEquals("", SharedConfig.decode(packed));
		assertEquals("", SharedConfig.decode("LUMIO1:not base64 !!"));
	}

	@Test
	void aSettingsFileFarTooLargeIsMovedAsideUnread() throws IOException {
		Path file = folder.resolve("config.json");
		try (RandomAccessFile out = new RandomAccessFile(file.toFile(), "rw")) {
			out.setLength(dev.tim1337.lumio.util.DataFiles.MOST_FILE_BYTES + 1);
		}
		assertNull(ConfigFiles.read(file));
		assertFalse(Files.exists(file));
		assertTrue(Files.exists(folder.resolve("config.unreadable.bak")));
	}

	@Test
	void anyConfigNameStaysAFileOfTheConfigsFolder() {
		Path configs = Path.of("configs").toAbsolutePath();
		Random random = new Random(5);
		String alphabet = "aZ09./\\:*?\"<>| -_.\u0000\t\n\u202E¹com";
		for (int i = 0; i < 5000; i++) {
			StringBuilder name = new StringBuilder();
			for (int c = random.nextInt(80); c > 0; c--) {
				name.append(alphabet.charAt(random.nextInt(alphabet.length())));
			}
			checkName(configs, name.toString());
		}
		for (String name : new String[]{"con.txt", "CON .x", "nul.", "com¹", "LPT2.backup", "conin$", "aux.lumioconfig"}) {
			checkName(configs, name);
			assertTrue(ConfigStore.fileName(name).startsWith("_"), name);
		}
	}

	private static void checkName(Path configs, String name) {
		String file = ConfigStore.fileName(name);
		if (file.isEmpty()) {
			return;
		}
		assertTrue(file.length() <= 41, file);
		assertFalse(file.contains("/") || file.contains("\\") || file.contains(":"), file);
		assertTrue(configs.resolve(file + ".lumioconfig").normalize().getParent().equals(configs), name + " -> " + file);
		assertFalse(file.matches("(?i)(con|prn|aux|nul|conin\\$|conout\\$|com[0-9¹²³]|lpt[0-9¹²³])\\s*(\\..*)?"), name + " -> " + file);
	}
}
