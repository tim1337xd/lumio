package dev.tim1337.lumio.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lumio's font buffers, shared per font file: each buffer is read once and freed exactly once, whatever order the fonts close in, across reloads,
 * a reload while the fonts of the load before still hold theirs, and the game's end. A buffer here is a plain object standing for native memory.
 */
class SharedBuffersTest {
	/** A stand-in for a native buffer: which file it holds. */
	private static final class Buffer {
		final String file;

		Buffer(String file) {
			this.file = file;
		}
	}

	/** Counts what the "native memory" did: every buffer made, and how often each was freed. */
	private static final class Memory {
		final List<Buffer> made = new ArrayList<>();
		final Map<Buffer, Integer> freed = new IdentityHashMap<>();

		Buffer read(String file) {
			Buffer buffer = new Buffer(file);
			made.add(buffer);
			return buffer;
		}

		void free(Buffer buffer) {
			freed.merge(buffer, 1, Integer::sum);
		}

		/** Every buffer made was freed exactly once. */
		void allFreedOnce() {
			for (Buffer buffer : made) {
				assertEquals(1, freed.getOrDefault(buffer, 0), buffer.file + " freed once");
			}
			assertEquals(made.size(), freed.size());
		}
	}

	private static final List<String> FILES = List.of("lumio:inter.ttf", "lumio:inter_bold.ttf", "lumio:inter_semibold.ttf", "lumio:lyric.ttf");
	/** Fonts per file, as Lumio has about: 59, 93, 29 and 30 sizes. */
	private static final int[] SIZES = {59, 93, 29, 30};

	private final Memory memory = new Memory();
	private final SharedBuffers<Buffer> shared = new SharedBuffers<>(memory::free);

	/** One load: every size of every file takes its buffer. @return the buffers the fonts hold, one per font */
	private List<Buffer> load() throws IOException {
		shared.newGeneration();
		List<Buffer> fonts = new ArrayList<>();
		for (int f = 0; f < FILES.size(); f++) {
			String file = FILES.get(f);
			for (int i = 0; i < SIZES[f]; i++) {
				fonts.add(shared.acquire(file, () -> memory.read(file)));
			}
		}
		return fonts;
	}

	private void close(List<Buffer> fonts) {
		for (Buffer buffer : fonts) {
			assertTrue(shared.release(buffer));
		}
	}

	@Test
	void oneLoadReadsEachFileOnceAndFreesItOnceAtTheEnd() throws IOException {
		List<Buffer> fonts = load();
		assertEquals(211, fonts.size());
		assertEquals(4, memory.made.size());
		assertEquals(4, shared.held());
		// all sizes of one file hold the same buffer
		assertSame(fonts.get(0), fonts.get(58));
		// the game's end: every font closes, and every buffer goes exactly once
		close(fonts);
		assertEquals(0, shared.held());
		memory.allFreedOnce();
	}

	@Test
	void severalReloadsNeitherLeakNorFreeTwice() throws IOException {
		List<Buffer> fonts = load();
		for (int reload = 0; reload < 5; reload++) {
			List<Buffer> next = load();
			// the new load reads afresh: a resource pack may have changed a file
			assertNotSame(fonts.get(0), next.get(0));
			// the game closes the fonts of the load before once the new ones are in
			close(fonts);
			assertEquals(4, shared.held());
			fonts = next;
		}
		close(fonts);
		assertEquals(24, memory.made.size());
		assertEquals(memory.made.size(), shared.reads());
		assertEquals(shared.reads(), shared.frees());
		memory.allFreedOnce();
	}

	@Test
	void aReloadWhileAnotherStillHoldsItsBuffer() throws IOException {
		List<Buffer> old = load();
		// one font of the old load still holds on (it closes last, after the new load is in)
		Buffer straggler = old.removeLast();
		close(old);
		assertEquals(1, shared.held());
		assertFalse(memory.freed.containsKey(straggler));
		List<Buffer> fresh = load();
		assertNotSame(straggler, fresh.getLast());
		assertEquals(5, shared.held());
		assertTrue(shared.release(straggler));
		assertEquals(1, memory.freed.get(straggler));
		close(fresh);
		memory.allFreedOnce();
	}

	@Test
	void aSecondCloseAndForeignBuffersAreLeftAlone() throws IOException {
		List<Buffer> fonts = load();
		close(fonts);
		// the game's close sets its buffer to null, so a second close gives back null: it holds nothing
		assertTrue(shared.release(null));
		// a buffer that is not one of these (another mod's font) is not taken: the caller frees it as the game does
		assertFalse(shared.release(new Buffer("other:font.ttf")));
		memory.allFreedOnce();
	}

	@Test
	void aFailedReadHoldsNothing() throws IOException {
		shared.newGeneration();
		assertThrows(IOException.class, () -> shared.acquire("lumio:broken.ttf", () -> {
			throw new IOException("missing");
		}));
		assertEquals(0, shared.held());
		// the next reader of the file tries again
		Buffer buffer = shared.acquire("lumio:broken.ttf", () -> memory.read("lumio:broken.ttf"));
		assertTrue(shared.release(buffer));
		memory.allFreedOnce();
	}
}
