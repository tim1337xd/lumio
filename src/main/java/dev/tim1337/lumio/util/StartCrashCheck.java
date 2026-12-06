package dev.tim1337.lumio.util;

import net.minecraft.SharedConstants;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Locale;

/**
 * Whether this game runs where Minecraft 26.3 is known to crash while starting: on Windows, without {@value #OPTION} among the JVM arguments
 * (an access violation during the first resource reload, also without Lumio; measured 2026-11-25 and 2026-11-27). Only reads the arguments
 * the runtime itself lists; nothing is sent anywhere. The answer is worked out once, as the arguments never change while the game runs.
 */
public final class StartCrashCheck {
	/** The JVM argument that avoids the crash, as the player adds it in the launcher. */
	public static final String OPTION = "-XX:StackShadowPages=32";
	/** What an argument that sets the option starts with, whatever value it gives. */
	private static final String OPTION_NAME = "-XX:StackShadowPages=";
	private static final String AFFECTED_VERSION = "26.3";
	private static final String AFFECTED_OS = "windows";

	private static Boolean applies;

	private StartCrashCheck() {
	}

	/** @return whether this game is one the start crash is known for and runs without the option */
	public static boolean applies() {
		if (applies == null) {
			applies = applies(SharedConstants.getCurrentVersion().name(), System.getProperty("os.name", ""), jvmArguments());
		}
		return applies;
	}

	/**
	 * @param jvmArguments the runtime's JVM arguments, or null when they cannot be read (then nothing is claimed)
	 * @return whether the start crash is known for this Minecraft version and system, and the arguments do not set the option
	 */
	static boolean applies(String minecraftVersion, String osName, List<String> jvmArguments) {
		if (jvmArguments == null || minecraftVersion == null || !minecraftVersion.startsWith(AFFECTED_VERSION)
			|| !osName.toLowerCase(Locale.ROOT).startsWith(AFFECTED_OS)) {
			return false;
		}
		for (String argument : jvmArguments) {
			if (argument != null && argument.startsWith(OPTION_NAME)) {
				return false;
			}
		}
		return true;
	}

	/** @return the JVM arguments the runtime lists (also those of JAVA_TOOL_OPTIONS), or null when they cannot be read */
	private static List<String> jvmArguments() {
		try {
			return ManagementFactory.getRuntimeMXBean().getInputArguments();
		} catch (RuntimeException | LinkageError e) {
			return null;
		}
	}
}
