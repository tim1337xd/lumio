package dev.tim1337.lumio.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

/** A data file far larger than any the mod writes is never read into memory: it is moved aside whole, and the next save writes a new one. */
class DataFilesSizeTest {
	@TempDir
	Path folder;

	@Test
	void aHugeFileIsMovedAsideUnread() throws IOException {
		Path file = folder.resolve("global.json");
		try (RandomAccessFile out = new RandomAccessFile(file.toFile(), "rw")) {
			out.setLength(DataFiles.MOST_FILE_BYTES + 1);
		}
		assertNull(DataFiles.read(file, text -> {
			throw new AssertionError("a file this large must not be read");
		}));
		assertFalse(Files.exists(file));
		assertEquals(DataFiles.MOST_FILE_BYTES + 1, Files.size(folder.resolve("global.unreadable.bak")), "kept whole");
		assertTrue(DataFiles.write(file, "{}"));
		assertEquals("{}", Files.readString(file));
	}
}
