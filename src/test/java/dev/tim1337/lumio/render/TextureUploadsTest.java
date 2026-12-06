package dev.tim1337.lumio.render;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every texture Lumio fills goes through {@link TextureUploads}: the game's own way can send it from a place the graphics card must not copy from, so it
 * arrives shifted (2026-12-02, the outlines' colors). No class but the ones made for it uses the game's textures or its upload.
 */
class TextureUploadsTest {
	private static final List<String> ROOTS = List.of("src/main/java", "api/src/main/java", "mc/26.3/java");
	private static final Pattern GAMES_WAY = Pattern.compile("\\.writeToTexture\\(|new DynamicTexture\\(|extends DynamicTexture\\b|new SimpleTexture\\(|extends SimpleTexture\\b");
	private static final Pattern OWN_FILE = Pattern.compile("Lumio\\.id\\(\"textures/");
	private static final Set<String> MADE_FOR_IT = Set.of("PictureTexture.java", "FileTexture.java");

	@Test
	void everyTextureIsSentAligned() throws IOException {
		List<String> found = new ArrayList<>();
		for (String root : ROOTS) {
			if (!Files.isDirectory(Path.of(root))) {
				continue;
			}
			try (Stream<Path> files = Files.walk(Path.of(root))) {
				for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
					String name = file.getFileName().toString();
					String text = Files.readString(file);
					if (!MADE_FOR_IT.contains(name) && GAMES_WAY.matcher(text).find()) {
						found.add(name + ": the game's way to fill a texture");
					}
					// a file loaded by FileTexture.load in the same class is fine
					if (!MADE_FOR_IT.contains(name) && OWN_FILE.matcher(text).find() && !text.contains("FileTexture.load(")) {
						found.add(name + ": a picture file the game would load when it is first drawn");
					}
				}
			}
		}
		assertEquals(List.of(), found);
	}
}
