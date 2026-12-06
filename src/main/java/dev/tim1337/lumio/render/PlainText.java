package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;
import dev.tim1337.lumio.api.experimental.draw.TextMeasures;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.ui.PlainColors;

import org.joml.Matrix3x2f;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import it.unimi.dsi.fastutil.chars.Char2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The text of Plain HUD panels (asked for on 2026-11-29): Lumio's font from distance fields, so every glyph gets a thin dark outline and a soft
 * shadow in the same shader (gui_plain_text), sharp at every size. The fields of the three faces of the menu font (Inter, SemiBold, Bold) are
 * made once on a thread of their own. Each text is laid out exactly as the game lays out the same text in Lumio's font, with the game's own
 * advances, so widths, columns and cut names stay the same as with the bitmap text. Characters the fields lack (symbols, other fonts, the game's
 * font) are drawn by the game with a few dark copies around them as their outline. Until the fields are ready, or where the shader did not
 * compile, the text is drawn by the game with its shadow.
 */
public final class PlainText {
	/** The fields: glyphs of this many pixels per em, distances over this many pixels, in a square of this many pixels (the shader knows it). */
	private static final int EM = 36;
	private static final int RANGE = 12;
	private static final int SIZE = 1024;
	/** The faces of the menu font, by the prefix of their font files (uq10 is the regular face at 10 quarters). */
	private static final String[] FILES = {"inter.ttf", "inter_semibold.ttf", "inter_bold.ttf"};
	/** Beside Latin: what panels write that the font has (dots, arrows, signs). */
	private static final String EXTRA = "·•…×−±←↑→↓↗↘▲▼★☆✓✕‹›«»";
	/** Where the game puts a glyph's baseline in a font of Lumio's: its own ascent plus the shift of the font file. */
	private static final float GAME_ASCENT = 7f;
	/** At most this many glyphs of one face per text come from the fields; the game draws the rest. */
	private static final int MOST_GLYPHS = 512;

	private static final RenderPipeline PIPELINE = ModPipelines.registerForStartup(
		RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
			.withLocation(Lumio.id("pipeline/gui_plain_text"))
			.withVertexShader(Lumio.id("core/gui_plain_text"))
			.withFragmentShader(Lumio.id("core/gui_plain_text"))
			.withVertexBinding(0, DefaultVertexFormat.ENTITY)
			.build()
	);

	/**
	 * The metrics of a font file of Lumio's: which face, how large an em is and where the baseline is, in the font's units; with its glyphs as
	 * placed at that size, made on first use (at most one per glyph of the face's field).
	 */
	private static final class Metrics {
		final int face;
		final float em;
		final float baseline;
		private final Char2ObjectOpenHashMap<Placed> placed = new Char2ObjectOpenHashMap<>();

		Metrics(int face, float em, float baseline) {
			this.face = face;
			this.em = em;
			this.baseline = baseline;
		}

		/** @return the glyph of a character at this font's size, or null when the face's field has none */
		Placed placed(SdfAtlas atlas, char c) {
			Placed found = placed.get(c);
			if (found == null) {
				SdfAtlas.Glyph glyph = atlas.glyph(c);
				if (glyph == null) {
					return null;
				}
				found = new Placed(glyph.width() > 0, glyph.left() * em, glyph.top() * em, glyph.right() * em, glyph.bottom() * em, baseline,
					glyph.atlasX(), glyph.atlasY(), glyph.atlasX() + glyph.width(), glyph.atlasY() + glyph.height());
				placed.put(c, found);
			}
			return found;
		}
	}

	/**
	 * A glyph at one font's size: whether it has a cell at all, its box from the pen's place on the baseline (the field's box in em times the em,
	 * the same float products as before they were kept), the font's baseline below the text's top, and its cell in the atlas with the cell's
	 * texture coordinates.
	 */
	private record Placed(boolean drawn, float left, float top, float right, float bottom, float baseline, int cellX0, int cellY0, int cellX1,
						  int cellY1, float u0, float v0, float u1, float v1) {
		Placed(boolean drawn, float left, float top, float right, float bottom, float baseline, int cellX0, int cellY0, int cellX1, int cellY1) {
			this(drawn, left, top, right, bottom, baseline, cellX0, cellY0, cellX1, cellY1, cellX0 / (float) SIZE, cellY0 / (float) SIZE,
				cellX1 / (float) SIZE, cellY1 / (float) SIZE);
		}
	}

	/** Where the dark copies of a fallback character lie, around it in all eight directions, in GUI pixels. */
	private static final int[] AROUND_X = {-1, 0, 1, -1, 1, -1, 0, 1};
	private static final int[] AROUND_Y = {-1, -1, -1, 0, 0, 1, 1, 1};
	private static final Metrics NOT_OURS = new Metrics(-1, 0f, 0f);
	private static final Map<FontDescription, Metrics> METRICS = new HashMap<>();
	private static final Map<FontDescription, Integer> FONT_INDEX = new HashMap<>();
	private static final Long2FloatOpenHashMap ADVANCES = new Long2FloatOpenHashMap();
	private static final int MOST_ADVANCES = 8192;
	/** The {@link TextMeasures} generation the advances were measured at: fonts loaded anew (a pack, the game's font options) measure them again. */
	private static int advancesAt;

	private static volatile SdfAtlas[] atlases;
	private static volatile boolean failed;
	private static boolean started;
	private static TextureSetup[] textures;
	/** 0 unknown, 1 the shader compiled, -1 it did not. */
	private static int state;

	// the glyphs of the text being drawn, per face: the pen's place, the glyph as placed, and its color; reused, the render thread only
	private static final float[][] PENS = new float[FILES.length][MOST_GLYPHS];
	private static final Placed[][] PLACED = new Placed[FILES.length][MOST_GLYPHS];
	private static final int[][] COLORS = new int[FILES.length][MOST_GLYPHS];
	private static final int[] COUNT = new int[FILES.length];

	private PlainText() {
	}

	/** @return whether Plain text can be drawn from the fields now; the first call starts making them */
	public static boolean ready() {
		if (failed) {
			return false;
		}
		if (!started) {
			started = true;
			Thread maker = new Thread(PlainText::make, "Lumio plain letters");
			maker.setDaemon(true);
			maker.setPriority(Thread.MIN_PRIORITY);
			maker.start();
		}
		SdfAtlas[] made = atlases;
		if (made == null) {
			return false;
		}
		if (state == 0 && ModPipelines.shadersLoaded()) {
			try {
				state = ModPipelines.compiles(PIPELINE) ? 1 : -1;
			} catch (RuntimeException | Error e) {
				state = -1;
			}
			if (state < 0) {
				Logs.warn("The outlined text of Plain panels could not be made by the graphics card; it is drawn with the game's shadow");
			}
		}
		if (state <= 0) {
			return false;
		}
		if (textures == null) {
			upload(made);
		}
		return textures != null;
	}

	private static void make() {
		try {
			SdfAtlas[] made = new SdfAtlas[FILES.length];
			for (int i = 0; i < FILES.length; i++) {
				try (InputStream in = PlainText.class.getResourceAsStream("/assets/lumio/font/" + FILES[i])) {
					if (in == null) {
						failed = true;
						return;
					}
					java.awt.Font face = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in);
					made[i] = SdfAtlas.build(face, SdfAtlas.LATIN + EXTRA, EM, RANGE, RANGE, SIZE);
				}
			}
			atlases = made;
		} catch (Exception | Error e) {
			failed = true;
			Lumio.LOGGER.warn("Lumio could not make the outlined letters of Plain panels; they are drawn with the game's shadow", e);
		}
	}

	private static void upload(SdfAtlas[] made) {
		TextureSetup[] setups = new TextureSetup[made.length];
		for (int i = 0; i < made.length; i++) {
			SdfAtlas atlas = made[i];
			NativeImage image = new NativeImage(NativeImage.Format.RGBA, atlas.width, atlas.height, false);
			for (int y = 0; y < atlas.height; y++) {
				for (int x = 0; x < atlas.width; x++) {
					int at = (y * atlas.width + x) * 4;
					image.setPixelABGR(x, y, (atlas.rgba[at + 3] & 0xFF) << 24 | (atlas.rgba[at + 2] & 0xFF) << 16 | (atlas.rgba[at + 1] & 0xFF) << 8
						| atlas.rgba[at] & 0xFF);
				}
			}
			Identifier id = Lumio.id("plain_letters_" + i);
			PictureTexture texture = new PictureTexture(() -> "Lumio plain letters", image);
			texture.upload();
			Minecraft.getInstance().getTextureManager().register(id, texture);
			setups[i] = TextureSetup.singleTexture(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		}
		textures = setups;
	}

	/**
	 * Draws a text with outlines, at a place in the units of the current pose, as {@code graphics.text(font, text, x, y, color, false)} would.
	 *
	 * @return false when nothing was drawn because the fields are not ready: then draw it the usual way
	 */
	public static boolean draw(GuiGraphicsExtractor graphics, Font font, Component text, float x, float y, int color) {
		if (!ready() || text == null) {
			return false;
		}
		begin(graphics, font, x, y, color);
		text.visit((style, part) -> {
			for (int i = 0; i < part.length(); ) {
				int codepoint = part.codePointAt(i);
				add(style, codepoint);
				i += Character.charCount(codepoint);
			}
			return Optional.empty();
		}, Style.EMPTY);
		end();
		return true;
	}

	/** The same for text already laid out, as the action bar and the scoreboard keep it. */
	public static boolean draw(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, float x, float y, int color) {
		if (!ready() || text == null) {
			return false;
		}
		begin(graphics, font, x, y, color);
		text.accept((index, style, codepoint) -> {
			add(style, codepoint);
			return true;
		});
		end();
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the text being drawn

	private static GuiGraphicsExtractor drawing;
	private static Font drawingFont;
	private static float penX;
	private static float penY;
	private static int baseColor;

	private static void begin(GuiGraphicsExtractor graphics, Font font, float x, float y, int color) {
		drawing = graphics;
		drawingFont = font;
		penX = x;
		penY = y;
		baseColor = color;
		Arrays.fill(COUNT, 0);
		if (advancesAt != TextMeasures.generation()) {
			advancesAt = TextMeasures.generation();
			ADVANCES.clear();
		}
	}

	private static void add(Style style, int codepoint) {
		useFont(style.getFont());
		float advance = advance(style, codepoint);
		int color = colorOf(style);
		Metrics metrics = fontMetrics;
		boolean plainStyle = !style.isBold() && !style.isObfuscated() && !style.isUnderlined() && !style.isStrikethrough();
		Placed glyph = metrics.face >= 0 && codepoint <= Character.MAX_VALUE && plainStyle ? metrics.placed(atlases[metrics.face], (char) codepoint) : null;
		if (glyph != null && COUNT[metrics.face] < MOST_GLYPHS) {
			if (glyph.drawn()) {
				int face = metrics.face;
				int n = COUNT[face]++;
				PENS[face][n] = penX;
				PLACED[face][n] = glyph;
				COLORS[face][n] = color;
			}
		} else if (!Character.isWhitespace(codepoint)) {
			fallback(style, codepoint, color);
		}
		penX += advance;
	}

	/** A character the fields lack: drawn by the game, with dark copies all around it (eight directions) as its outline. */
	private static void fallback(Style style, int codepoint, int color) {
		FormattedCharSequence one = FormattedCharSequence.codepoint(codepoint, style.withColor((TextColor) null));
		var pose = drawing.pose();
		int outline = Mth.clamp(Math.round((color >>> 24) * PlainColors.OUTLINE_OPACITY * 0.6f), 0, 255) << 24 | PlainColors.OUTLINE_RGB;
		for (int i = 0; i < AROUND_X.length; i++) {
			pose.pushMatrix();
			pose.translate(penX + AROUND_X[i], penY + AROUND_Y[i]);
			drawing.text(drawingFont, one, 0, 0, outline, false);
			pose.popMatrix();
		}
		pose.pushMatrix();
		pose.translate(penX, penY);
		drawing.text(drawingFont, FormattedCharSequence.codepoint(codepoint, style), 0, 0, color, false);
		pose.popMatrix();
	}

	private static void end() {
		if (textures == null) {
			return;
		}
		Matrix3x2f pose = new Matrix3x2f(drawing.pose());
		ScreenRectangle scissor = drawing.scissorStack.peek();
		for (int face = 0; face < FILES.length; face++) {
			int n = COUNT[face];
			if (n == 0) {
				continue;
			}
			float[] pens = Arrays.copyOf(PENS[face], n);
			Placed[] placed = Arrays.copyOf(PLACED[face], n);
			int[] colors = Arrays.copyOf(COLORS[face], n);
			float minX = Float.MAX_VALUE;
			float minY = Float.MAX_VALUE;
			float maxX = -Float.MAX_VALUE;
			float maxY = -Float.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				Placed glyph = placed[i];
				float baseline = penY + glyph.baseline();
				minX = Math.min(minX, pens[i] + glyph.left());
				minY = Math.min(minY, baseline + glyph.top());
				maxX = Math.max(maxX, pens[i] + glyph.right());
				maxY = Math.max(maxY, baseline + glyph.bottom());
			}
			noteLine(pose, minX, minY, maxX, maxY);
			ScreenRectangle own = new ScreenRectangle(Mth.floor(minX), Mth.floor(minY), Math.max(1, Mth.ceil(maxX - minX) + 1), Math.max(1, Mth.ceil(maxY - minY) + 1))
				.transformMaxBounds(pose);
			ScreenRectangle bounds = scissor != null ? scissor.intersection(own) : own;
			if (bounds != null) {
				drawing.guiRenderState.addGuiElement(new Run(pens, placed, colors, penY, PlainVeil.bright(), pose, textures[face], scissor, bounds));
			}
		}
		drawing = null;
		drawingFont = null;
	}

	/** Tells the veil where a text lies on the screen, so its line gets a veil behind it in the next frame. */
	private static void noteLine(Matrix3x2f pose, float minX, float minY, float maxX, float maxY) {
		pose.transformPosition(minX, minY, CORNER);
		float left = CORNER.x;
		float top = CORNER.y;
		pose.transformPosition(maxX, maxY, CORNER);
		PlainVeil.note(left, top, CORNER.x, CORNER.y);
	}

	private static final org.joml.Vector2f CORNER = new org.joml.Vector2f();

	/** @return the color of a character: its style's own, with the opacity given, else the one given; lifted to read on the game */
	private static int colorOf(Style style) {
		TextColor own = style.getColor();
		int color = own == null ? baseColor : baseColor & 0xFF000000 | own.getValue() & 0xFFFFFF;
		// a text's characters mostly share one color: the lifted one is a pure function of it, kept for the next character
		if ((color & 0xFFFFFFFFL) != liftedFrom) {
			liftedFrom = color & 0xFFFFFFFFL;
			lifted = PlainColors.readable(color);
		}
		return lifted;
	}

	/** The color last lifted (as an unsigned int, -1 for none yet) and what it became. */
	private static long liftedFrom = -1L;
	private static int lifted;

	/** The font of the character being added, its metrics and its index for the advances; the same object as the last character's mostly. */
	private static FontDescription lastFont;
	private static Metrics fontMetrics;
	private static int fontIndex;

	/** Looks the font up only when it is another object than the last character's: both maps only ever grow, so the same object finds the same. */
	private static void useFont(FontDescription description) {
		if (description == lastFont && fontMetrics != null) {
			return;
		}
		Integer index = FONT_INDEX.get(description);
		if (index == null) {
			index = FONT_INDEX.size();
			FONT_INDEX.put(description, index);
		}
		fontIndex = index;
		fontMetrics = metrics(description);
		lastFont = description;
	}

	/** @return how far the game moves on after a character in its style: its own advance, so the text is as wide as the game measures it */
	private static float advance(Style style, int codepoint) {
		long key = (long) fontIndex << 33 | (long) codepoint << 1 | (style.isBold() ? 1 : 0);
		float found = ADVANCES.getOrDefault(key, -1f);
		if (found < 0f) {
			found = drawingFont.getSplitter().stringWidth(FormattedCharSequence.codepoint(codepoint, style));
			if (ADVANCES.size() > MOST_ADVANCES) {
				ADVANCES.clear();
			}
			ADVANCES.put(key, found);
		}
		return found;
	}

	/** @return the metrics of a font of Lumio's menu font, read from its file once; {@link #NOT_OURS} for any other */
	private static Metrics metrics(FontDescription font) {
		Metrics found = METRICS.get(font);
		if (found == null) {
			found = NOT_OURS;
			if (font instanceof FontDescription.Resource resource && Lumio.MOD_ID.equals(resource.id().getNamespace())) {
				found = read(resource.id().getPath());
			}
			METRICS.put(font, found);
		}
		return found;
	}

	/** @return the face, em and baseline of a font file: its first provider must be one of the menu font's faces */
	static Metrics read(String path) {
		try (InputStream in = PlainText.class.getResourceAsStream("/assets/lumio/font/" + path + ".json")) {
			if (in == null) {
				return NOT_OURS;
			}
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject first = json.getAsJsonArray("providers").get(0).getAsJsonObject();
			if (!"ttf".equals(first.get("type").getAsString())) {
				return NOT_OURS;
			}
			String file = first.get("file").getAsString();
			int face = -1;
			for (int i = 0; i < FILES.length; i++) {
				if (file.equals(Lumio.MOD_ID + ":" + FILES[i])) {
					face = i;
				}
			}
			if (face < 0) {
				return NOT_OURS;
			}
			float oversample = first.has("oversample") ? first.get("oversample").getAsFloat() : 1f;
			float size = first.get("size").getAsFloat();
			JsonArray shift = first.getAsJsonArray("shift");
			float down = shift == null ? 0f : shift.get(1).getAsFloat();
			// the game loads the face at a whole number of pixels per em and moves its glyphs down by the shift
			return new Metrics(face, Math.round(size * oversample) / oversample, GAME_ASCENT + down);
		} catch (Exception e) {
			return NOT_OURS;
		}
	}

	/**
	 * The glyphs of one face of a text: first all their outlines and halos, then all their fills; with how bright the scene behind is, for the outline.
	 * Each glyph is kept as the pen's place, its placed glyph and its color, and its box is worked out from them with the same float sums as when it
	 * was laid out: the pen plus the glyph's left, the text's top plus the font's baseline, plus the glyph's top.
	 */
	private record Run(float[] pens, Placed[] placed, int[] colors, float top, float bright, Matrix3x2f pose, TextureSetup textureSetup,
					   ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int layer = 0; layer < 2; layer++) {
				for (int i = 0; i < placed.length; i++) {
					Placed glyph = placed[i];
					float pen = pens[i];
					float baseline = top + glyph.baseline();
					float x0 = pen + glyph.left();
					float y0 = baseline + glyph.top();
					float x1 = pen + glyph.right();
					float y1 = baseline + glyph.bottom();
					int cx0 = glyph.cellX0();
					int cy0 = glyph.cellY0();
					int cx1 = glyph.cellX1();
					int cy1 = glyph.cellY1();
					int color = colors[i];
					float u0 = glyph.u0();
					float v0 = glyph.v0();
					float u1 = glyph.u1();
					float v1 = glyph.v1();
					corner(consumer, x0, y0, u0, v0, color, cx0, cy0, cx1, cy1, layer);
					corner(consumer, x0, y1, u0, v1, color, cx0, cy0, cx1, cy1, layer);
					corner(consumer, x1, y1, u1, v1, color, cx0, cy0, cx1, cy1, layer);
					corner(consumer, x1, y0, u1, v0, color, cx0, cy0, cx1, cy1, layer);
				}
			}
		}

		private void corner(VertexConsumer consumer, float x, float y, float u, float v, int color, int cx0, int cy0, int cx1, int cy1, int layer) {
			consumer.addVertexWith2DPose(pose, x, y).setColor(color).setUv(u, v).setUv1(cx0, cy0).setUv2(cx1, cy1).setNormal(layer, bright, 1f);
		}

		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}
	}
}
