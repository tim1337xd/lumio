package dev.tim1337.lumio;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every address Lumio opens goes through the game's own question with the exact address (ConfirmLinkScreen), never straight to the browser:
 * read from the sources. The only thing opened without a question is a world's own folder (openPath), which is no address.
 */
class LinkOpenersTest {
	private static final List<Path> ROOTS = List.of(Path.of("src/main/java"), Path.of("api/src/main/java"));
	private static final Pattern STRAIGHT = Pattern.compile("\\.openUri\\(|\\.browse\\(|Desktop\\.getDesktop");
	private static final Pattern ASKED = Pattern.compile("ConfirmLinkScreen\\.confirmLinkNow\\(");

	@Test
	void noAddressOpensWithoutTheQuestion() throws IOException {
		List<String> straight = new ArrayList<>();
		int asked = 0;
		for (Path root : ROOTS) {
			try (Stream<Path> files = Files.walk(root)) {
				for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
					String text = Files.readString(file);
					Matcher matcher = STRAIGHT.matcher(text);
					while (matcher.find()) {
						int start = text.lastIndexOf('\n', matcher.start()) + 1;
						straight.add(file.getFileName() + ": " + text.substring(start, text.indexOf('\n', matcher.end())).strip());
					}
					Matcher ask = ASKED.matcher(text);
					while (ask.find()) {
						asked++;
					}
				}
			}
		}
		assertEquals(List.of(), straight);
		assertTrue(asked >= 6, "the search still finds the questions: " + asked);
	}
}
