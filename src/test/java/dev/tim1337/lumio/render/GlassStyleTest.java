package dev.tim1337.lumio.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** A glass style asked for again with the same values is the one made before; any other value makes another, with exactly its values. */
class GlassStyleTest {
	private static GlassPanes.Style style(float glow, int flags) {
		return GlassPanes.Style.of(0x101820, 0.42f, 6f, 0.3f, 0.35f, 0.8f, 9f, 0.34f, 12f, glow, 0xFFFFFF, 10f, 0x3366FF, 0f, flags, 0f);
	}

	@Test
	void sameValuesSameStyle() {
		GlassPanes.Style first = style(0.5f, 3);
		assertSame(first, style(0.5f, 3));
		assertEquals(new GlassPanes.Style(0x101820, 0.42f, 6f, 0.3f, 0.35f, 0.8f, 9f, 0.34f, 12f, 0.5f, 0xFFFFFF, 10f, 0x3366FF, 0f, 3, 0f), first);
	}

	@Test
	void anyOtherValueAnotherStyle() {
		GlassPanes.Style first = style(0.5f, 3);
		GlassPanes.Style brighter = style(0.51f, 3);
		assertNotEquals(first, brighter);
		assertEquals(0.51f, brighter.glow());
		assertEquals(4, style(0.5f, 4).flags());
		// a record tells 0 from -0, and so does the cache
		GlassPanes.Style zero = style(0f, 3);
		GlassPanes.Style negativeZero = style(-0f, 3);
		assertNotEquals(zero, negativeZero);
		assertEquals(Float.floatToIntBits(-0f), Float.floatToIntBits(negativeZero.glow()));
	}

	@Test
	void manyStylesStayCorrect() {
		for (int i = 0; i < 200; i++) {
			GlassPanes.Style made = style(i / 200f, i);
			assertEquals(i / 200f, made.glow());
			assertEquals(i, made.flags());
		}
	}
}
