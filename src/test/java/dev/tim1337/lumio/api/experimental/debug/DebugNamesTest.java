package dev.tim1337.lumio.api.experimental.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

/**
 * Player names never reach what the debug tools write unless "Include names" is on: the names a source knows, as whole words in any case, and the
 * names where chat puts them, while the game's own words and the lines' numbers stay.
 */
class DebugNamesTest {
	@Test
	void knownNamesBecomeThePlaceholder() {
		assertEquals("Leap overlay: click on quadrant 2 (<player>, head slot 13)", DebugNames.replace("Leap overlay: click on quadrant 2 (SomeOne, head slot 13)",
			List.of("Someone")));
		assertEquals("<player> and <player>", DebugNames.replace("Somebody and Somebody_x", List.of("Somebody", "Somebody_x")), "a name inside a longer one: the longer whole");
		assertEquals("Sombody is no name we know", DebugNames.replace("Sombody is no name we know", List.of("Somebody")));
		assertEquals("ab stays", DebugNames.replace("ab stays", List.of("ab")), "too short to be told from a word");
	}

	@Test
	void namesWhereChatPutsThemAreLeftOutAlsoWithoutASource() {
		assertEquals("line: Party > [MVP+] <player>: !warp", DebugNames.replace("line: Party > [MVP+] Player_One: !warp", List.of()));
		assertEquals("Guild > <player>: hi", DebugNames.replace("Guild > PlayerTwo: hi", List.of()));
		assertEquals("From [VIP] <player>: hey", DebugNames.replace("From [VIP] PlayerThree: hey", List.of()));
		assertEquals("[372] ♲ <player>: text", DebugNames.replace("[372] ♲ PlayerFour: text", List.of()));
		assertEquals("[MVP++] <player> joined the party.", DebugNames.replace("[MVP++] PlayerFive joined the party.", List.of()));
		assertEquals("Text above the hotbar: 395/4,578 Dungeon Hub", DebugNames.replace("Text above the hotbar: 395/4,578 Dungeon Hub", List.of()));
		assertEquals("§9Party §9> §b[MVP§c+§b] <player>§f: hi", DebugNames.replace("§9Party §9> §b[MVP§c+§b] PlayerSix§f: hi", List.of()), "colors and all");
		assertEquals("To unlock this, talk to the NPC", DebugNames.replace("To unlock this, talk to the NPC", List.of()), "a sentence, no message");
		assertEquals("Splits: Blood open has 2 ticks [100 ms]", DebugNames.replace("Splits: Blood open has 2 ticks [100 ms]", List.of()));
	}

	@Test
	void shownNamesStayAndHiddenOnesGo() {
		DebugNames.source("test", () -> List.of("TestPlayerName"));
		DebugNames.refreshIfDue(Long.MAX_VALUE / 2);
		try {
			DebugNames.show(true);
			assertEquals("TestPlayerName here", DebugNames.redact("TestPlayerName here"));
			DebugNames.show(false);
			assertEquals("<player> here", DebugNames.redact("TestPlayerName here"));
		} finally {
			DebugNames.show(false);
		}
	}

	@Test
	void anyLineIsQuick() {
		String line = "Party > [MVP+] ".repeat(20_000) + "[1] ".repeat(20_000) + "x".repeat(100_000);
		assertTimeoutPreemptively(Duration.ofSeconds(2), () -> DebugNames.replace(line, List.of("abc", "abcd")));
	}
}
