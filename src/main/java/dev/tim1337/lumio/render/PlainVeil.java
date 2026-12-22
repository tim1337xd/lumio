package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.ui.PanelStyle;

import org.joml.Matrix3x2f;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Mth;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The soft dark veil behind the text of a Plain HUD panel (asked for on 2026-11-29; off by default since the same day, the outline alone carries the
 * text), how dark it is, and how bright the scene behind a panel is, which the outline of its text and shapes grows with. With "Plain text backing" on Auto it
 * follows what lies behind the panel: almost nothing over a dark scene, more over a bright one (sky, snow, sand, lava light). That is measured
 * cheaply: a few times a second three one-pixel rows of the finished world picture under each Plain panel are copied to a buffer the CPU reads
 * when the copy is done, without waiting, and averaged; the panel's veil eases toward it over about half a second. If the graphics card cannot
 * give the rows back, or the measuring costs more than {@link #BUDGET_MILLIS} per frame on the CPU, the veil is a fixed medium one.
 */
public final class PlainVeil {
	/** How dark the veil gets in the middle: over a dark scene, over a bright one, always with Strong, and when nothing is measured. */
	private static final float DARK_SCENE = 0.05f;
	private static final float BRIGHT_SCENE = 0.38f;
	private static final float STRONG = 0.45f;
	private static final float MEDIUM = 0.24f;
	/** The brightness (0 to 1) from which the veil grows, and at which it is full. */
	private static final float FROM_BRIGHTNESS = 0.15f;
	private static final float FULL_BRIGHTNESS = 0.75f;
	/** The outline's brightness factor while nothing is measured behind a panel. */
	/** The brightness from which the outline grows toward its strong version, and at which it is strong: a day sky measures about 0.7, snow about 1. */
	private static final float STRONG_OUTLINE_FROM = 0.82f;
	private static final float STRONG_OUTLINE_FULL = 0.95f;
	private static final float UNKNOWN_BRIGHT = 0.5f;
	private static final long EVERY_NANOS = 250_000_000L;
	private static final float EASE_SECONDS = 0.5f;
	/** A panel not drawn for this long is not measured any more. */
	private static final long FORGET_NANOS = 2_000_000_000L;
	/** Rows per panel, the longest row read, and the room in the buffer per row (aligned, as the graphics APIs like copies to be). */
	private static final int ROWS = 3;
	private static final int MOST_ROW_PIXELS = 1024;
	private static final int ROW_BYTES = MOST_ROW_PIXELS * 4;
	private static final int MOST_PANELS = 24;
	/** Every row read is sampled at this many places. */
	private static final int SAMPLES_PER_ROW = 12;
	/**
	 * How far a line's band reaches past its text, across and up and down, in heights of the line, and how far in from its top and bottom it fades
	 * (2026-11-29: one even band per line, as dark behind the gap between a name and its number as behind the words, so it never reads as a smudge
	 * behind each word).
	 */
	private static final float REACH_ACROSS = 0.6f;
	private static final float REACH_DOWN = 0.4f;
	private static final float FADE_DOWN = 0.4f;
	/** The most of a band's height that its top and bottom fade over each. */
	private static final float FADE_SHARE = 0.3f;
	/** Texts whose heights overlap by this share of the smaller are one line, however far apart they stand. */
	private static final float SAME_LINE = 0.5f;
	/** At most this many lines are kept per panel. */
	private static final int MOST_LINES = 48;
	/** The measuring's CPU time per frame for all panels together, above which the veil stays fixed. */
	public static final double BUDGET_MILLIS = 0.05;
	private static final int COST_FRAMES = 240;

	private static final RenderPipeline PIPELINE = ModPipelines.registerForStartup(
		RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
			.withLocation(Lumio.id("pipeline/gui_plain_veil"))
			.withVertexShader(Lumio.id("core/gui_plain_veil"))
			.withFragmentShader(Lumio.id("core/gui_plain_veil"))
			.withVertexBinding(0, DefaultVertexFormat.ENTITY)
			.build()
	);

	/** A Plain panel: where it was last drawn in framebuffer pixels, and the brightness measured and shown under it. */
	private static final class Slot {
		final int[] rect = new int[4];
		/** The panel's bounds on the screen in GUI pixels (left, top, right, bottom): no band reaches outside. */
		final float[] panel = new float[4];
		/** The panel's lines of text on the screen in GUI pixels (left, top, right, bottom each), as drawn the frame before, and as being drawn. */
		float[] lines = new float[MOST_LINES * 4];
		int lineCount;
		float[] drawing = new float[MOST_LINES * 4];
		int drawingCount;
		long seenAt;
		float measured = -1f;
		float shown = -1f;
		long easedAt;
	}

	private static final Map<Object, Slot> SLOTS = new IdentityHashMap<>();
	private static GpuBuffer buffer;
	private static boolean pending;
	private static int pendingCopies;
	private static final Slot[] READ_SLOTS = new Slot[MOST_PANELS];
	private static final int[] READ_WIDTH = new int[MOST_PANELS * ROWS];
	private static int readCount;
	private static long lastRequest;
	private static boolean failed;
	private static boolean overBudget;
	private static int state;
	/** The CPU time of the measuring, in this frame and averaged over many. */
	private static long frameNanos;
	private static double averageNanos;
	private static int costFrames;

	private PlainVeil() {
	}

	/**
	 * @param owner  the panel, the same object every frame
	 * @param bounds its bounds on the screen in GUI pixels
	 * @return how dark the panel's veil is now, from 0 to 1, as the setting says and, on Auto, as bright as the scene behind it is
	 */
	public static float strength(Object owner, int[] bounds, PanelStyle.Backing backing) {
		long start = System.nanoTime();
		try {
			// measured also without a veil (2026-11-29): the outline of the text grows with the brightness behind it
			Slot slot = SLOTS.get(owner);
			if (slot == null) {
				if (SLOTS.size() >= MOST_PANELS) {
					return backing == PanelStyle.Backing.OFF ? 0f : MEDIUM;
				}
				slot = new Slot();
				SLOTS.put(owner, slot);
			}
			slot.panel[0] = bounds[0];
			slot.panel[1] = bounds[1];
			slot.panel[2] = bounds[0] + bounds[2];
			slot.panel[3] = bounds[1] + bounds[3];
			measure(slot, bounds, start);
			if (backing == PanelStyle.Backing.OFF) {
				return 0f;
			}
			if (backing == PanelStyle.Backing.STRONG) {
				return STRONG;
			}
			if (failed || overBudget || slot.shown < 0f) {
				return MEDIUM;
			}
			return forBrightness(slot.shown);
		} finally {
			frameNanos += System.nanoTime() - start;
		}
	}

	/** Notes where the panel lies for the next measuring, and eases the brightness shown toward the one measured. */
	private static void measure(Slot slot, int[] bounds, long start) {
		double scale = Minecraft.getInstance().getWindow().getGuiScale();
		slot.rect[0] = (int) Math.floor(bounds[0] * scale);
		slot.rect[1] = (int) Math.floor(bounds[1] * scale);
		slot.rect[2] = (int) Math.ceil((bounds[0] + bounds[2]) * scale);
		slot.rect[3] = (int) Math.ceil((bounds[1] + bounds[3]) * scale);
		slot.seenAt = start;
		if (failed || overBudget || slot.measured < 0f) {
			return;
		}
		if (slot.shown < 0f) {
			slot.shown = slot.measured;
		} else {
			float seconds = Math.min(0.1f, (start - slot.easedAt) / 1_000_000_000f);
			slot.shown += (slot.measured - slot.shown) * (1f - (float) Math.exp(-seconds / EASE_SECONDS));
		}
		slot.easedAt = start;
	}

	/**
	 * @return how bright the scene behind the panel being drawn is, from 0 (dark) to 1 (bright), for the outline of its text; in between when
	 *     nothing is measured
	 */
	public static float bright() {
		return bright;
	}

	/** How bright the scene behind the panel being drawn is, as {@link #bright()} gives it. */
	private static float bright = UNKNOWN_BRIGHT;

	/**
	 * @return the outline's strength for a measured brightness: 0 up to a normal day sky (a thin crisp outline), 1 only over a very bright scene such as
	 *     snow, clouds or the sun (2026-11-29: the strong outline by day was too heavy)
	 */
	static float brightFor(float brightness) {
		float t = Mth.clamp((brightness - STRONG_OUTLINE_FROM) / (STRONG_OUTLINE_FULL - STRONG_OUTLINE_FROM), 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** @return the veil's darkness for a brightness of the scene behind: almost none over a dark scene, more over a bright one */
	static float forBrightness(float brightness) {
		float t = Mth.clamp((brightness - FROM_BRIGHTNESS) / (FULL_BRIGHTNESS - FROM_BRIGHTNESS), 0f, 1f);
		return Mth.lerp(t * t * (3f - 2f * t), DARK_SCENE, BRIGHT_SCENE);
	}

	/** The panel whose lines of text are being noted, while it draws. */
	private static Slot noting;

	/**
	 * Before a Plain panel draws: a soft veil behind each of its lines of text as they were the frame before (the text itself only comes after, and must
	 * lie over its veil), and from now on the lines it draws are noted for the next frame.
	 */
	public static void begin(GuiGraphicsExtractor graphics, Object owner, float darkness, float opacity) {
		Slot slot = SLOTS.get(owner);
		noting = slot;
		bright = slot == null || slot.shown < 0f || failed || overBudget ? UNKNOWN_BRIGHT : brightFor(slot.shown);
		if (slot == null) {
			return;
		}
		slot.drawingCount = 0;
		int alpha = Mth.clamp(Math.round(darkness * opacity * 255f), 0, 255);
		if (alpha == 0 || !available() || slot.lineCount == 0) {
			return;
		}
		// every band of a panel has the same left and right edge, and none reaches outside the panel (2026-11-29: a band per line's own length
		// made a ragged edge, and the large total of a profit tracker reached past the panel)
		float bandLeft = Float.MAX_VALUE;
		float bandRight = -Float.MAX_VALUE;
		float fadeAcross = Float.MAX_VALUE;
		for (int i = 0; i < slot.lineCount; i++) {
			float height = slot.lines[i * 4 + 3] - slot.lines[i * 4 + 1];
			bandLeft = Math.min(bandLeft, slot.lines[i * 4] - height * REACH_ACROSS);
			bandRight = Math.max(bandRight, slot.lines[i * 4 + 2] + height * REACH_ACROSS);
			fadeAcross = Math.min(fadeAcross, height * REACH_ACROSS);
		}
		bandLeft = Math.max(bandLeft, slot.panel[0]);
		bandRight = Math.min(bandRight, slot.panel[2]);
		ScreenRectangle scissor = graphics.scissorStack.peek();
		for (int i = 0; i < slot.lineCount; i++) {
			float left = slot.lines[i * 4];
			float top = slot.lines[i * 4 + 1];
			float right = slot.lines[i * 4 + 2];
			float bottom = slot.lines[i * 4 + 3];
			float height = bottom - top;
			float x0 = bandLeft;
			float y0 = Math.max(top - height * REACH_DOWN, slot.panel[1]);
			float x1 = bandRight;
			float y1 = Math.min(bottom + height * REACH_DOWN, slot.panel[3]);
			// a line's band ends halfway to the lines above and below it: stacked bands darkened the room between two lines into stripes
			float middle = (top + bottom) / 2f;
			for (int j = 0; j < slot.lineCount; j++) {
				if (j == i || slot.lines[j * 4] > right || slot.lines[j * 4 + 2] < left) {
					continue;
				}
				float other = (slot.lines[j * 4 + 1] + slot.lines[j * 4 + 3]) / 2f;
				if (other > middle) {
					y1 = Math.min(y1, (middle + other) / 2f);
				} else if (other < middle) {
					y0 = Math.max(y0, (middle + other) / 2f);
				}
			}
			if (y1 - y0 < 1f || x1 - x0 < 1f) {
				continue;
			}
			// even along the line, fading over the same reach at both ends for every line, and over part of its height above and below
			float fadeDown = Math.min(height * FADE_DOWN, (y1 - y0) * FADE_SHARE);
			ScreenRectangle own = new ScreenRectangle(Mth.floor(x0), Mth.floor(y0), Mth.ceil(x1 - x0), Mth.ceil(y1 - y0));
			ScreenRectangle bounds = scissor != null ? scissor.intersection(own) : own;
			if (bounds != null) {
				graphics.guiRenderState.addGuiElement(new Veil(x0, y0, x1, y1, fadeAcross, fadeDown, alpha << 24 | 0x05060A, IDENTITY, scissor, bounds));
			}
		}
	}

	/** The panel is drawn: its lines are kept for its veil in the next frame. */
	public static void end() {
		Slot slot = noting;
		noting = null;
		bright = UNKNOWN_BRIGHT;
		if (slot != null) {
			float[] kept = slot.lines;
			slot.lines = slot.drawing;
			slot.lineCount = slot.drawingCount;
			slot.drawing = kept;
		}
	}

	/** A text of the panel being drawn, on the screen in GUI pixels: joined to the line it is part of, or a line of its own. */
	public static void note(float left, float top, float right, float bottom) {
		Slot slot = noting;
		if (slot == null || bottom <= top) {
			return;
		}
		float[] lines = slot.drawing;
		for (int i = 0; i < slot.drawingCount; i++) {
			float lineTop = lines[i * 4 + 1];
			float lineBottom = lines[i * 4 + 3];
			float shared = Math.min(bottom, lineBottom) - Math.max(top, lineTop);
			float height = Math.min(bottom - top, lineBottom - lineTop);
			if (shared >= height * SAME_LINE) {
				lines[i * 4] = Math.min(lines[i * 4], left);
				lines[i * 4 + 1] = Math.min(lineTop, top);
				lines[i * 4 + 2] = Math.max(lines[i * 4 + 2], right);
				lines[i * 4 + 3] = Math.max(lineBottom, bottom);
				return;
			}
		}
		if (slot.drawingCount < MOST_LINES) {
			int at = slot.drawingCount++ * 4;
			lines[at] = left;
			lines[at + 1] = top;
			lines[at + 2] = right;
			lines[at + 3] = bottom;
		}
	}

	private static final Matrix3x2f IDENTITY = new Matrix3x2f();

	private static boolean available() {
		if (state == 0 && ModPipelines.shadersLoaded()) {
			try {
				state = ModPipelines.compiles(PIPELINE) ? 1 : -1;
			} catch (RuntimeException | Error e) {
				state = -1;
			}
			if (state < 0) {
				Logs.warn("The veil behind Plain panels could not be made by the graphics card; their text has its outline only");
			}
		}
		return state > 0;
	}

	/**
	 * After the world is drawn and before the HUD: a few times a second, copies three rows of the picture under every Plain panel drawn lately to
	 * a buffer, read when the copy is done. Called while no render pass is open.
	 */
	public static void sample() {
		long start = System.nanoTime();
		try {
			if (SLOTS.isEmpty() || failed || overBudget || pending || start - lastRequest < EVERY_NANOS || RenderPasses.blocks("the veil behind Plain panels")) {
				return;
			}
			lastRequest = start;
			request(start);
		} finally {
			frameNanos += System.nanoTime() - start;
			endFrame();
		}
	}

	private static void request(long now) {
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		try {
			if (buffer == null) {
				buffer = RenderSystem.getDevice().createBuffer(() -> "Lumio plain veil brightness", GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ,
					(long) MOST_PANELS * ROWS * ROW_BYTES);
			}
			CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
			readCount = 0;
			int copies = 0;
			SLOTS.values().removeIf(slot -> now - slot.seenAt > FORGET_NANOS);
			for (Slot slot : SLOTS.values()) {
				int x0 = Mth.clamp(slot.rect[0], 0, main.width - 1);
				int x1 = Mth.clamp(slot.rect[2], x0 + 1, Math.min(main.width, x0 + MOST_ROW_PIXELS));
				int top = Mth.clamp(slot.rect[1], 0, main.height - 1);
				int bottom = Mth.clamp(slot.rect[3], top + 1, main.height);
				int index = readCount++;
				READ_SLOTS[index] = slot;
				for (int row = 0; row < ROWS; row++) {
					int y = top + (bottom - top) * (row + 1) / (ROWS + 1);
					// the texture's rows start at the bottom of the screen, as the glass reads them
					int textureY = Mth.clamp(main.height - 1 - y, 0, main.height - 1);
					READ_WIDTH[index * ROWS + row] = x1 - x0;
					copies++;
					encoder.copyTextureToBuffer(main.getColorTexture(), buffer, (long) (index * ROWS + row) * ROW_BYTES, PlainVeil::copied, 0, x0, textureY,
						x1 - x0, 1);
				}
				if (readCount >= MOST_PANELS) {
					break;
				}
			}
			pendingCopies = copies;
			pending = copies > 0;
		} catch (RuntimeException | Error error) {
			failed = true;
			pending = false;
			Logs.info("The veil behind Plain panels cannot read the brightness back from the graphics card; it is a fixed medium one", error);
		}
	}

	/** One row was copied; with the last one, every panel's brightness is averaged from a few samples of its rows. */
	private static void copied() {
		if (--pendingCopies > 0) {
			return;
		}
		long start = System.nanoTime();
		pending = false;
		if (buffer == null || buffer.isClosed()) {
			return;
		}
		try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
			ByteBuffer data = view.data();
			for (int i = 0; i < readCount; i++) {
				float sum = 0f;
				int samples = 0;
				for (int row = 0; row < ROWS; row++) {
					int width = READ_WIDTH[i * ROWS + row];
					int step = Math.max(1, width / SAMPLES_PER_ROW);
					int base = (i * ROWS + row) * ROW_BYTES;
					for (int x = step / 2; x < width; x += step) {
						int at = base + x * 4;
						sum += (0.2126f * (data.get(at) & 0xFF) + 0.7152f * (data.get(at + 1) & 0xFF) + 0.0722f * (data.get(at + 2) & 0xFF)) / 255f;
						samples++;
					}
				}
				if (samples > 0) {
					READ_SLOTS[i].measured = sum / samples;
				}
				READ_SLOTS[i] = null;
			}
		} catch (RuntimeException | Error error) {
			failed = true;
			Logs.info("The veil behind Plain panels cannot read the brightness back from the graphics card; it is a fixed medium one", error);
		} finally {
			frameNanos += System.nanoTime() - start;
		}
	}

	/** Adds the frame's cost to the average; over the budget, the measuring stops for good and the veil is a fixed medium one. */
	private static void endFrame() {
		averageNanos += (frameNanos - averageNanos) / Math.min(++costFrames, COST_FRAMES);
		frameNanos = 0L;
		if (!overBudget && costFrames >= COST_FRAMES && averageNanos / 1_000_000.0 > BUDGET_MILLIS) {
			overBudget = true;
			Logs.info("Measuring the scene behind Plain panels took {} ms per frame; their veil is a fixed medium one", String.format(java.util.Locale.ROOT,
				"%.3f", averageNanos / 1_000_000.0));
		}
	}

	/** @return the measuring's average CPU time per frame in milliseconds, for the tests and debug tools */
	public static double costMillis() {
		return averageNanos / 1_000_000.0;
	}

	/** @return whether the veil follows the measured scene: false while it is a fixed medium one */
	public static boolean measures() {
		return !failed && !overBudget;
	}

	/** @return the brightness last measured behind a panel, or -1 when none is */
	public static float measured(Object owner) {
		Slot slot = SLOTS.get(owner);
		return slot == null ? -1f : slot.measured;
	}

	private record Veil(float x0, float y0, float x1, float y1, float fadeAcross, float fadeDown, int color, Matrix3x2f pose, ScreenRectangle scissorArea,
		ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			float centreX = (x0 + x1) / 2f;
			float centreY = (y0 + y1) / 2f;
			int halfWidth = Math.round((x1 - x0) / 2f * 16f);
			int halfHeight = Math.round((y1 - y0) / 2f * 16f);
			int featherAcross = Math.round(fadeAcross * 16f);
			int featherDown = Math.min(halfHeight, Math.round(fadeDown * 16f));
			corner(consumer, x0, y0, centreX, centreY, halfWidth, halfHeight, featherAcross, featherDown);
			corner(consumer, x0, y1, centreX, centreY, halfWidth, halfHeight, featherAcross, featherDown);
			corner(consumer, x1, y1, centreX, centreY, halfWidth, halfHeight, featherAcross, featherDown);
			corner(consumer, x1, y0, centreX, centreY, halfWidth, halfHeight, featherAcross, featherDown);
		}

		private void corner(VertexConsumer consumer, float x, float y, float centreX, float centreY, int halfWidth, int halfHeight, int featherAcross,
			int featherDown) {
			consumer.addVertexWith2DPose(pose, x, y).setColor(color).setUv(x - centreX, y - centreY).setUv1(halfWidth, halfHeight)
				.setUv2(featherAcross, featherDown).setNormal(0f, 0f, 1f);
		}

		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}
	}
}
