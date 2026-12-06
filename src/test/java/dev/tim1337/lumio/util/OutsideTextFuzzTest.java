package dev.tim1337.lumio.util;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The chat's and the scoreboard's readers of the mod and its API get text the server and other players choose: fed with random lines (pieces of real
 * lines, color signs, control characters, other scripts, long runs, empty ones), none of them throws, and none takes long.
 */
class OutsideTextFuzzTest {
	private static final long SEED = 20261205L;
	private static final int ROUNDS = 3_000;
	private static final long BUDGET_NANOS = 50_000_000L;
	/** Pieces the lines are made of: the shapes the readers look for, and what breaks careless ones. */
	private static final String[] PIECES = {"Party > ", "Guild > ", "From ", "[MVP+] ", "[301] ", "✿ ", "Steve123", ": ", "!", "warp", "RARE DROP! ",
		"(+100% ✯ Magic Find)", "x", "1", "-", ",", ".", "1,234", "§", "§c", "§k", "\n", "\r", "\u0000", "\t", " ", "(", ")", "[", "]", "|", "/",
		"⏣ ", "Area: ", "Hub", "Purse: ", "Server: ", "m12AB", "Lvl ", "✦", "x: 87, y: 118, z: -132", "日本", "😀", "\uD800", "a".repeat(200),
		"9".repeat(40), " ".repeat(100), "NaN", "Infinity", "-2147483648", "99999999999999999999"};

	/** One reader: a method of the mod that takes one text. */
	private record Reader(String className, String method, Class<?> parameter) {
	}

	private static final List<Reader> READERS = List.of(
		new Reader("dev.tim1337.lumio.features.visual.screen.chat.ChatRules", "sender", String.class),
		new Reader("dev.tim1337.lumio.features.visual.screen.chat.ChatRules", "playerMessage", String.class),
		new Reader("dev.tim1337.lumio.features.visual.screen.chat.ChatRules", "link", String.class),
		new Reader("dev.tim1337.lumio.features.waypoints.CoordParser", "first", String.class),
		new Reader("dev.tim1337.lumio.features.waypoints.CoordParser", "inChat", String.class),
		new Reader("dev.tim1337.lumio.features.waypoints.CoordParser", "nameBefore", String.class),
		new Reader("dev.tim1337.lumio.api.experimental.util.ChatCoords", "inChat", String.class),
		new Reader("dev.tim1337.lumio.api.experimental.util.ChatCoords", "nameBefore", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "gainOf", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "filler", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "shortAmount", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "shortened", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "iconStart", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "valueStart", String.class),
		new Reader("dev.tim1337.lumio.features.visual.hud.ScoreboardLines", "lastColor", String.class));

	private static String line(Random random) {
		StringBuilder line = new StringBuilder();
		for (int pieces = random.nextInt(12); pieces > 0; pieces--) {
			line.append(PIECES[random.nextInt(PIECES.length)]);
		}
		return line.toString();
	}

	@Test
	void noReaderThrowsOrTakesLongOnAnyLine() throws Exception {
		Random random = new Random(SEED);
		List<String> problems = new ArrayList<>();
		for (Reader reader : READERS) {
			Method method = Class.forName(reader.className()).getDeclaredMethod(reader.method(), reader.parameter());
			method.setAccessible(true);
			for (int round = 0; round < ROUNDS && problems.size() < 10; round++) {
				Object argument;
				if (reader.parameter() == String.class) {
					argument = line(random);
				} else {
					List<Object> lines = new ArrayList<>();
					for (int i = random.nextInt(25); i > 0; i--) {
						lines.add(line(random));
					}
					argument = lines;
				}
				long start = System.nanoTime();
				try {
					method.invoke(null, argument);
				} catch (InvocationTargetException e) {
					problems.add(reader.method() + " of " + reader.className() + " threw " + e.getCause());
				}
				long took = System.nanoTime() - start;
				if (took > BUDGET_NANOS && round > 0) {
					problems.add(reader.method() + " of " + reader.className() + " took " + took / 1_000_000 + " ms");
				}
			}
		}
		assertTrue(problems.isEmpty(), String.join("\n", problems));
	}
}
