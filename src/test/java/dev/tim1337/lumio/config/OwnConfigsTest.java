package dev.tim1337.lumio.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * A config file counts as the player's only when this game wrote its text: one copied into the folder by hand (or changed since) is someone
 * else's whatever its note says, while the player's own saved configs and backups, and those of an earlier version, stay the player's.
 */
class OwnConfigsTest {
	private String kept = "";
	private final OwnConfigs own = new OwnConfigs(() -> kept, text -> kept = text);

	@Test
	void whatThisGameWroteIsTheirsAndNothingElse() {
		own.takeOnce(List.of());
		own.wrote("LUMIO1:mine");
		assertTrue(own.knows("LUMIO1:mine\n"), "the white space around it does not matter");
		assertEquals(ConfigStore.Source.SAVED, OwnConfigs.sourceOf(ConfigStore.Source.SAVED, own.knows("LUMIO1:mine")));
		assertEquals(ConfigStore.Source.AUTOMATIC, OwnConfigs.sourceOf(ConfigStore.Source.AUTOMATIC, true), "a backup this game made stays one");
		assertFalse(own.knows("LUMIO1:copied in by hand"));
		assertEquals(ConfigStore.Source.IMPORTED, OwnConfigs.sourceOf(ConfigStore.Source.SAVED, own.knows("LUMIO1:copied in by hand")),
			"its own note claims saved; it counts as someone else's");
	}

	@Test
	void theFilesOfAnEarlierVersionAreTakenOnce() {
		assertFalse(own.taken());
		own.takeOnce(List.of("LUMIO1:from before"));
		assertTrue(own.taken() && own.knows("LUMIO1:from before"));
		own.takeOnce(List.of("LUMIO1:dropped in later"));
		assertFalse(own.knows("LUMIO1:dropped in later"), "only at the first start");
	}

	@Test
	void theKeptPrintsAreBounded() {
		own.takeOnce(List.of());
		for (int i = 0; i < OwnConfigs.MOST_PRINTS + 10; i++) {
			own.wrote("LUMIO1:" + i);
		}
		assertFalse(own.knows("LUMIO1:0"), "the oldest go");
		assertTrue(own.knows("LUMIO1:" + (OwnConfigs.MOST_PRINTS + 9)));
		assertTrue(kept.split("\n").length <= OwnConfigs.MOST_PRINTS + 1);
	}
}
