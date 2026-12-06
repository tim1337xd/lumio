package dev.tim1337.lumio.api.experimental.util;

import dev.tim1337.lumio.api.experimental.ui.SlotLayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps one failing feature from ending the game: its tick and draw listeners are registered through its guard. Where {@link Guard} skips one call
 * of a reader, a listener that runs every tick or frame would fail every time: it is logged once and switched off until the game is started again.
 * That is never saved, so the player's setting stays as it is and the next start runs the feature again.
 *
 * <p>When a tick fails, all of the feature's listeners are off, since what they draw would stand still. When a draw fails, only that one is off: the
 * tick goes on counting and telling, unless {@link #wholly()} says otherwise. Errors, such as a lack of memory or a failed assertion, are not caught.
 *
 * <p>The listeners are made once, while the game starts; running them makes nothing. All on the game's thread.
 */
public final class FeatureGuard {
	private static final Map<String, FeatureGuard> GUARDS = new HashMap<>();

	private final String name;
	/** Whether a failure only skips the call, as for what many features read. */
	private final boolean skips;
	private boolean reported;
	private boolean wholly;
	private Runnable letGo;
	private boolean off;

	private FeatureGuard(String name, boolean skips) {
		this.name = name;
		this.skips = skips;
	}

	/** @return the guard of a feature, by its id: the same one wherever it is asked for */
	public static FeatureGuard of(String feature) {
		return GUARDS.computeIfAbsent(feature, id -> new FeatureGuard(id, false));
	}

	/**
	 * @return a guard for what many features need, such as a reader of the tab list: a failure is logged once and only that call is skipped, so one bad
	 *         line from the server does not take every feature that reads it
	 */
	public static FeatureGuard shared(String name) {
		return new FeatureGuard(name, true);
	}

	/** @return a guard of its own for a listener added without a name: it is called by the class it was written in */
	public static FeatureGuard unnamed(Object listener) {
		String type = listener.getClass().getName();
		int lambda = type.indexOf("$$");
		String written = lambda < 0 ? type : type.substring(0, lambda);
		return new FeatureGuard(written.substring(written.lastIndexOf('.') + 1), false);
	}

	/** A draw that fails takes the whole feature with it: for one that replaces what the game draws, or holds back clicks the player could not place then. */
	public FeatureGuard wholly() {
		wholly = true;
		return this;
	}

	/**
	 * What to undo when the feature is switched off: keys it holds down, a camera it turns, entities it hides. For a shared guard: what to do after each
	 * call that was skipped in the middle, such as forgetting what was half read.
	 */
	public FeatureGuard letGo(Runnable action) {
		letGo = action;
		return this;
	}

	/** @return whether the feature is off until the game is started again */
	public boolean off() {
		return off;
	}

	public ClientTickEvents.EndTick tick(ClientTickEvents.EndTick listener) {
		return new EndTick(this, listener);
	}

	public ClientTickEvents.StartTick startTick(ClientTickEvents.StartTick listener) {
		return new StartTick(this, listener);
	}

	public HudElement hud(HudElement listener) {
		return listener instanceof Hud ? listener : new Hud(this, listener);
	}

	public LevelRenderEvents.CollectSubmits world(LevelRenderEvents.CollectSubmits listener) {
		return new World(this, listener);
	}

	public SlotLayer.Painter slots(SlotLayer.Painter listener) {
		return listener instanceof Slots ? listener : new Slots(this, listener);
	}

	/** For a draw over a screen; one listener may be registered for every screen that opens, so it stays off on the next one too. */
	public ScreenEvents.AfterExtract screen(ScreenEvents.AfterExtract listener) {
		return new OverScreen(this, listener);
	}

	/** A tick failed. */
	private void tickFailed(RuntimeException e) {
		if (failed("tick", e)) {
			switchOff();
		} else {
			undo();
		}
	}

	/**
	 * A draw failed; what it left behind is put back by the caller ({@link DrawBalance}).
	 *
	 * @return whether the draw is off from now on
	 */
	public boolean drawFailed(RuntimeException e) {
		boolean stops = failed("drawing", e);
		if (stops && wholly) {
			switchOff();
		}
		return stops;
	}

	private void switchOff() {
		if (!off) {
			off = true;
			undo();
		}
	}

	private void undo() {
		if (letGo == null) {
			return;
		}
		try {
			letGo.run();
		} catch (RuntimeException e) {
			// it would fail the same way on the next skipped call
			letGo = null;
			Logs.warn("{} failed and could not undo what it had done", name, e);
		}
	}

	/** Every failure comes through here: the game tests make it fail the scene. */
	private boolean failed(String what, RuntimeException e) {
		if (!skips) {
			Logs.warn("The {} of {} failed and is off until the game is started again", what, name, e);
		} else if (!reported) {
			reported = true;
			Logs.warn("The {} of {} failed and is skipped where it fails again", what, name, e);
		}
		return !skips;
	}

	private record EndTick(FeatureGuard guard, ClientTickEvents.EndTick listener) implements ClientTickEvents.EndTick {
		@Override
		public void onEndTick(Minecraft client) {
			if (guard.off) {
				return;
			}
			try {
				listener.onEndTick(client);
			} catch (RuntimeException e) {
				guard.tickFailed(e);
			}
		}
	}

	private record StartTick(FeatureGuard guard, ClientTickEvents.StartTick listener) implements ClientTickEvents.StartTick {
		@Override
		public void onStartTick(Minecraft client) {
			if (guard.off) {
				return;
			}
			try {
				listener.onStartTick(client);
			} catch (RuntimeException e) {
				guard.tickFailed(e);
			}
		}
	}

	/** One draw listener, with the state of the drawing as it was before its last call. */
	private abstract static class Drawing {
		final FeatureGuard guard;
		final DrawBalance before = new DrawBalance();
		boolean stopped;

		Drawing(FeatureGuard guard) {
			this.guard = guard;
		}

		final boolean off() {
			return stopped || guard.off;
		}

		final void failed(GuiGraphicsExtractor graphics, RuntimeException e) {
			before.restore(graphics);
			stopped = guard.drawFailed(e);
		}
	}

	private static final class Hud extends Drawing implements HudElement {
		private final HudElement listener;

		Hud(FeatureGuard guard, HudElement listener) {
			super(guard);
			this.listener = listener;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker tracker) {
			if (off()) {
				return;
			}
			before.save(graphics);
			try {
				listener.extractRenderState(graphics, tracker);
			} catch (RuntimeException e) {
				failed(graphics, e);
			}
		}
	}

	private static final class World extends Drawing implements LevelRenderEvents.CollectSubmits {
		private final LevelRenderEvents.CollectSubmits listener;

		World(FeatureGuard guard, LevelRenderEvents.CollectSubmits listener) {
			super(guard);
			this.listener = listener;
		}

		@Override
		public void collectSubmits(LevelRenderContext context) {
			if (off()) {
				return;
			}
			before.save(context.poseStack());
			try {
				listener.collectSubmits(context);
			} catch (RuntimeException e) {
				before.restore(context.poseStack());
				stopped = guard.drawFailed(e);
			}
		}
	}

	private static final class Slots extends Drawing implements SlotLayer.Painter {
		private final SlotLayer.Painter listener;

		Slots(FeatureGuard guard, SlotLayer.Painter listener) {
			super(guard);
			this.listener = listener;
		}

		@Override
		public void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
			if (off()) {
				return;
			}
			before.save(graphics);
			try {
				listener.draw(screen, graphics, mouseX, mouseY);
			} catch (RuntimeException e) {
				failed(graphics, e);
			}
		}
	}

	private static final class OverScreen extends Drawing implements ScreenEvents.AfterExtract {
		private final ScreenEvents.AfterExtract listener;

		OverScreen(FeatureGuard guard, ScreenEvents.AfterExtract listener) {
			super(guard);
			this.listener = listener;
		}

		@Override
		public void afterExtract(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickProgress) {
			if (off()) {
				return;
			}
			before.save(graphics);
			try {
				listener.afterExtract(screen, graphics, mouseX, mouseY, tickProgress);
			} catch (RuntimeException e) {
				failed(graphics, e);
			}
		}
	}
}
