package dev.tim1337.lumio.render;

import dev.tim1337.lumio.api.experimental.util.Logs;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.systems.RenderSystem;

/**
 * Whether a render pass is open now. While one is, the graphics card takes nothing but draws: a texture sent or a pass of Lumio's own begun then ends the
 * game with an error. In the game itself none is open where Lumio draws, but another mod can move a part of the frame into one (Polydium draws the sky
 * inside the pass of the terrain). Everything that sends a texture or begins a pass asks here first and leaves it out for that frame.
 */
public final class RenderPasses {
	/** What was left out before, so each is told once. */
	private static final Set<String> TOLD = ConcurrentHashMap.newKeySet();
	/** 26.2 does not tell whether a pass is open, so it is counted; see {@code OpenPassMixin}. */
	private static int counted;

	private RenderPasses() {
	}

	/** @return whether a render pass is open; on the render thread */
	public static boolean open() {
		//#if 26.3
		//$ return RenderSystem.getDevice().createCommandEncoder() instanceof com.mojang.renderpearl.frontend.FrontendCommandEncoder encoder && encoder.isInRenderPass();
		//#else
		return counted > 0;
		//#endif
	}

	/** @return whether a render pass is open, so this has to be left out now; the log tells it once */
	public static boolean blocks(String what) {
		if (!open()) {
			return false;
		}
		if (TOLD.add(what)) {
			Logs.warn("Another mod draws this inside an open render pass, so it is left out for as long as that is so: {}", what);
		}
		return true;
	}

	public static void opened() {
		counted++;
	}

	public static void closed() {
		counted = Math.max(0, counted - 1);
	}

	/** A new frame, in which no pass can be open yet: a pass that ended in an error is not counted for ever. */
	public static void newFrame() {
		counted = 0;
	}
}
