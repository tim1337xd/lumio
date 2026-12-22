package dev.tim1337.lumio.render;

import dev.tim1337.lumio.api.experimental.util.Logs;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Mods that draw the sky after the terrain, to save what the terrain hides (Polydium). Lumio's sky first draws into textures of its own, which cannot
 * happen inside the terrain's open pass, and it does not look at what is in front of it, so it has to be drawn in the game's own place, before the world.
 * Polydium has a call for skies like that ({@code SkyFarPlane.blockNextDefer}): made in a frame, that frame's sky stays in its place. It is made only in
 * frames with something of Lumio's sky, so without it Polydium does as always. When a Polydium no longer has the call, or another mod draws the sky inside
 * an open pass, Lumio's sky is off by itself and its page says why.
 */
public final class LateSky {
	private static final String POLYDIUM = "polydium";
	static final String CLASS = "org.polyfrost.polydium.client.perf.SkyFarPlane";
	private static final String CALL = "blockNextDefer";
	/** So many frames of Lumio's sky inside an open pass, and it is off by itself. */
	private static final int FRAMES_UNTIL_OFF = 20;
	private static MethodHandle keepPlace;
	private static int framesInsidePass;
	/** Who draws the sky, when Lumio's cannot be drawn; null while it can. */
	private static volatile String drawnBy;

	static {
		if (FabricLoader.getInstance().isModLoaded(POLYDIUM) && present(CLASS)) {
			keepPlace = bind(CLASS);
			if (keepPlace == null) {
				drawnBy = "Polydium";
				Logs.warn("Polydium draws the sky after the terrain and not in a form Lumio knows: Lumio's sky is off");
			} else {
				Logs.info("Polydium is installed: the sky keeps its place before the terrain while Lumio's sky is on");
			}
		}
	}

	private LateSky() {
	}

	private static boolean present(String className) {
		try {
			Class.forName(className, false, LateSky.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError missing) {
			return false;
		}
	}

	/** @return the call that keeps the next sky in its place, or null when the class or the call is missing or has another form */
	static MethodHandle bind(String className) {
		try {
			Class<?> owner = Class.forName(className, false, LateSky.class.getClassLoader());
			return MethodHandles.publicLookup().findStatic(owner, CALL, MethodType.methodType(void.class));
		} catch (ReflectiveOperationException | LinkageError missing) {
			return null;
		}
	}

	/** This frame has something of Lumio's sky: it is drawn in the game's own place. Called when the frame's sky is worked out, before any of it is drawn. */
	public static void keepPlace() {
		if (keepPlace == null) {
			return;
		}
		try {
			keepPlace.invokeExact();
		} catch (Throwable error) {
			keepPlace = null;
			drawnBy = "Polydium";
			Logs.warn("Polydium could not be told to leave the sky in its place: Lumio's sky is off", error);
		}
	}

	/** Lumio's sky was about to be drawn inside an open pass all the same: left out in this frame, and off from now on when it keeps happening. */
	static void foundInsidePass() {
		if (drawnBy == null && ++framesInsidePass >= FRAMES_UNTIL_OFF) {
			drawnBy = FabricLoader.getInstance().isModLoaded(POLYDIUM) ? "Polydium" : "Another mod";
		}
	}

	/** @return the name of the mod that draws the sky so that Lumio's cannot be, or null */
	public static String drawnBy() {
		return drawnBy;
	}
}
