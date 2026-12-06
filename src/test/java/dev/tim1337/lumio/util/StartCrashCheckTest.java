package dev.tim1337.lumio.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StartCrashCheckTest {
	private static final List<String> PLAIN = List.of("-Xmx4G", "-XX:+UseZGC");

	@Test
	void showsOnWindowsWith263WithoutTheOption() {
		assertTrue(StartCrashCheck.applies("26.3", "Windows 11", PLAIN));
		assertTrue(StartCrashCheck.applies("26.3.1", "Windows 10", PLAIN));
	}

	@Test
	void hiddenWhenTheOptionIsSet() {
		assertFalse(StartCrashCheck.applies("26.3", "Windows 11", List.of("-Xmx4G", StartCrashCheck.OPTION)));
		assertFalse(StartCrashCheck.applies("26.3", "Windows 11", List.of("-XX:StackShadowPages=40")));
	}

	@Test
	void hiddenOnOtherVersionsAndSystems() {
		assertFalse(StartCrashCheck.applies("26.2", "Windows 11", PLAIN));
		assertFalse(StartCrashCheck.applies("26.3", "Mac OS X", PLAIN));
		assertFalse(StartCrashCheck.applies("26.3", "Linux", PLAIN));
	}

	@Test
	void hiddenWhenTheArgumentsCannotBeRead() {
		assertFalse(StartCrashCheck.applies("26.3", "Windows 11", null));
	}
}
