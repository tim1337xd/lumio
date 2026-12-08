package dev.tim1337.lumio.render;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * The three public members of Gnetum's main class that {@link HudCaches} uses, found by name while the game starts: "an element is being drawn into its
 * picture now", "that element is drawn every frame anyway", and the call that hands an element back to be drawn every frame. Nothing of Gnetum is compiled
 * against or shipped; when the class or one of them is missing (Gnetum not installed, or renamed or removed in a later version), there are no hooks and
 * Lumio goes on without them.
 */
record GnetumHooks(MethodHandle rendering, MethodHandle uncached, MethodHandle handBack) {
	static final String CLASS = "me.decce.gnetum.Gnetum";

	/** @return the hooks of the class of this name, or null when it or one of its members is missing or has another form */
	static GnetumHooks bind(String className) {
		try {
			Class<?> gnetum = Class.forName(className, false, GnetumHooks.class.getClassLoader());
			MethodHandles.Lookup lookup = MethodHandles.publicLookup();
			return new GnetumHooks(lookup.findStaticGetter(gnetum, "rendering", boolean.class),
				lookup.findStatic(gnetum, "isCurrentElementUncached", MethodType.methodType(boolean.class)),
				lookup.findStatic(gnetum, "disableCachingForCurrentElement", MethodType.methodType(void.class, String.class)));
		} catch (ReflectiveOperationException | LinkageError missing) {
			return null;
		}
	}

	/** Hands the element being drawn back to be drawn every frame, when Gnetum is keeping it as a picture now. */
	void drawnLive(String reason) throws Throwable {
		if ((boolean) rendering.invokeExact() && !(boolean) uncached.invokeExact()) {
			handBack.invokeExact(reason);
		}
	}
}
