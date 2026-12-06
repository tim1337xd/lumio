package dev.tim1337.lumio.util;

import dev.tim1337.lumio.api.experimental.util.ModFiles;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A save while another program reads the file (2026-12-04): Windows refuses to replace it then, and the save was lost. It is tried again, and leaves nothing beside. */
class HeldFileWriteTest {
	private static final long HELD_MILLIS = 80L;

	@TempDir
	Path folder;

	@Test
	void aFileBeingReadIsWrittenOnceItIsFree() throws Exception {
		Path file = folder.resolve("settings.json");
		ModFiles.writeAtomically(file, "old");
		InputStream reader = Files.newInputStream(file);
		Thread program = new Thread(() -> {
			try {
				Thread.sleep(HELD_MILLIS);
				reader.close();
			} catch (IOException | InterruptedException e) {
				throw new IllegalStateException(e);
			}
		});
		program.start();
		ModFiles.writeAtomically(file, "new");
		program.join();
		assertEquals("new", Files.readString(file));
		try (Stream<Path> left = Files.list(folder)) {
			assertEquals(List.of(file), left.toList(), "no temporary file stays");
		}
	}
}
