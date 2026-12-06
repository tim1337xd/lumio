package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;
import dev.tim1337.lumio.util.SharedBuffers;

import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Lumio's TrueType fonts in native memory, one buffer per font file. Lumio has a font per text size (about 180 of them, from 4 files), and the game
 * reads the whole file into a buffer of its own for each one: some 100 MB, read during the first resource load. Here every size of one file in one
 * load shares that file's buffer, which is freed exactly once, when the last font holding it closes (a later reload, a resource pack change, the
 * game's end). FreeType only reads the buffer, so sharing it changes nothing about the fonts. Other mods' and the game's fonts are left as they are.
 */
public final class SharedFontMemory {
	static final SharedBuffers<ByteBuffer> BUFFERS = new SharedBuffers<>(MemoryUtil::memFree);

	private SharedFontMemory() {
	}

	/** @return whether a font file is one of Lumio's, whose buffer is shared */
	public static boolean shares(Identifier file) {
		return Lumio.MOD_ID.equals(file.getNamespace());
	}

	/** A resource load starts: its fonts read their files anew. */
	public static void newLoad() {
		BUFFERS.newGeneration();
	}

	/** @return the shared buffer of one of Lumio's font files in this load, read only by its first font */
	public static ByteBuffer acquire(Identifier file, SharedBuffers.Reader<ByteBuffer> reader) throws java.io.IOException {
		return BUFFERS.acquire(file.toString(), reader);
	}

	/** Gives a font's buffer back where the game would free it: a shared one only by its last holder, any other one at once. */
	public static void free(ByteBuffer buffer) {
		if (!BUFFERS.release(buffer)) {
			MemoryUtil.memFree(buffer);
		}
	}

	/** @return how many of Lumio's font buffers are held now (one per file while its fonts are loaded) */
	public static int held() {
		return BUFFERS.held();
	}

	/** @return how many times one of Lumio's font files was read into a buffer, and how many of those buffers were freed */
	public static long reads() {
		return BUFFERS.reads();
	}

	public static long frees() {
		return BUFFERS.frees();
	}

	/** @return "3 buffers held, 8 read, 5 freed", for the debug view */
	public static String describe() {
		return BUFFERS.held() + " buffers held, " + BUFFERS.reads() + " read, " + BUFFERS.frees() + " freed";
	}
}
