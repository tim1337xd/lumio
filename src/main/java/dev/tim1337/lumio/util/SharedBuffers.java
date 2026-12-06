package dev.tim1337.lumio.util;

import java.io.IOException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Buffers shared by everything that reads the same file in one load: the first reader reads the file, the others take a reference to that
 * buffer, and it is freed exactly once, when the last reference is given back. A new load (a resource reload) starts a new generation: its readers
 * get fresh buffers, so a changed file (another resource pack) is read again, while buffers still held from the load before stay until their last
 * holder lets go. Thread safe; the reading and freeing themselves are given, so it is tested without native memory.
 *
 * @param <B> the buffer
 */
public final class SharedBuffers<B> {
	/** Reads a file into a new buffer. */
	@FunctionalInterface
	public interface Reader<B> {
		B read() throws IOException;
	}

	private record Key(long generation, String file) {
	}

	private static final class Entry<B> {
		final Key key;
		final B buffer;
		int references;

		Entry(Key key, B buffer) {
			this.key = key;
			this.buffer = buffer;
		}
	}

	private final Consumer<B> free;
	private final Map<Key, Entry<B>> byFile = new HashMap<>();
	/** By the buffer itself, not by its contents: two files may hold the same bytes and are still two buffers. */
	private final Map<B, Entry<B>> byBuffer = new IdentityHashMap<>();
	private long generation;
	private long reads;
	private long frees;

	/** @param free frees a buffer; called once per buffer, when its last reference is given back */
	public SharedBuffers(Consumer<B> free) {
		this.free = free;
	}

	/** A new load starts: its readers get buffers of their own, read anew. */
	public synchronized void newGeneration() {
		generation++;
	}

	/**
	 * @param file   which file, the same name for every reader of the same file
	 * @param reader reads the file, only when no reader of this load read it yet
	 * @return the buffer of the file in this load, with one more reference on it; give it back with {@link #release}
	 */
	public synchronized B acquire(String file, Reader<B> reader) throws IOException {
		Key key = new Key(generation, file);
		Entry<B> entry = byFile.get(key);
		if (entry == null) {
			B buffer = reader.read();
			reads++;
			entry = new Entry<>(key, buffer);
			byFile.put(key, entry);
			byBuffer.put(buffer, entry);
		}
		entry.references++;
		return entry.buffer;
	}

	/**
	 * Gives back one reference; the last one frees the buffer.
	 *
	 * @return whether the buffer is one of these (also null, which holds nothing): the caller must then not free it itself
	 */
	public synchronized boolean release(B buffer) {
		if (buffer == null) {
			return true;
		}
		Entry<B> entry = byBuffer.get(buffer);
		if (entry == null) {
			return false;
		}
		if (--entry.references == 0) {
			byBuffer.remove(buffer);
			byFile.remove(entry.key);
			frees++;
			free.accept(buffer);
		}
		return true;
	}

	/** @return how many buffers are held now */
	public synchronized int held() {
		return byBuffer.size();
	}

	/** @return how many files were read into buffers so far, and how many buffers were freed: equal once nothing is held */
	public synchronized long reads() {
		return reads;
	}

	public synchronized long frees() {
		return frees;
	}
}
