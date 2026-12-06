package dev.tim1337.lumio.api.experimental.util;

import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.experimental.ui.SlotLayer;
import dev.tim1337.lumio.api.spi.Backend;
import dev.tim1337.lumio.api.spi.Services;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.joml.Matrix3x2fStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A feature that throws in each kind of listener: it is off with one log line, the others go on, and the drawing is as it was before. */
class FeatureGuardTest {
	private final List<String> logged = new ArrayList<>();
	private final AbstractAppender appender = new AbstractAppender("feature guard test", null, null, true, Property.EMPTY_ARRAY) {
		@Override
		public void append(LogEvent event) {
			logged.add(event.getMessage().getFormattedMessage());
		}
	};

	/** What the main mod is asked to put back, instead of the main mod: that needs the running game. */
	private final List<String> asked = new ArrayList<>();
	private Object servicesBefore;

	private static Field services() throws ReflectiveOperationException {
		Field field = Backend.class.getDeclaredField("services");
		field.setAccessible(true);
		return field;
	}

	@BeforeEach
	void listen() throws ReflectiveOperationException {
		servicesBefore = services().get(null);
		services().set(null, Proxy.newProxyInstance(FeatureGuardTest.class.getClassLoader(), new Class<?>[] {Services.class}, (proxy, method, arguments) -> {
			asked.add(method.getName());
			return null;
		}));
		appender.start();
		((Logger) LogManager.getRootLogger()).addAppender(appender);
	}

	@AfterEach
	void stop() throws ReflectiveOperationException {
		services().set(null, servicesBefore);
		((Logger) LogManager.getRootLogger()).removeAppender(appender);
		Draw.setAlpha(1f);
		Draw.setZoom(1f);
	}

	private static RuntimeException broken() {
		return new IllegalStateException("broken on purpose");
	}

	@Test
	void aFailingTickIsOffWithOneLineAndTheOthersGoOn() {
		int[] calls = new int[3];
		FeatureGuard bad = FeatureGuard.of("test bad tick");
		List<ClientTickEvents.EndTick> ticks = List.of(client -> calls[0]++, bad.tick(client -> {
			calls[1]++;
			throw broken();
		}), FeatureGuard.of("test good tick").tick(client -> calls[2]++));
		for (int i = 0; i < 3; i++) {
			ticks.forEach(tick -> tick.onEndTick(null));
		}
		assertEquals(3, calls[0]);
		assertEquals(1, calls[1]);
		assertEquals(3, calls[2]);
		assertTrue(bad.off());
		assertEquals(1, logged.size(), logged::toString);
	}

	@Test
	void aFailingStartTickLetsGoOfWhatItHolds() {
		boolean[] held = {true};
		FeatureGuard bad = FeatureGuard.of("test keys").letGo(() -> held[0] = false);
		ClientTickEvents.StartTick tick = bad.startTick(client -> {
			throw broken();
		});
		tick.onStartTick(null);
		tick.onStartTick(null);
		assertFalse(held[0]);
		assertEquals(1, logged.size(), logged::toString);
	}

	@Test
	void aFailingTickTakesItsDrawingWithIt() {
		int[] drawn = {0};
		FeatureGuard feature = FeatureGuard.of("test stale");
		LevelRenderEvents.CollectSubmits world = feature.world(context -> drawn[0]++);
		LevelRenderContext context = context(new PoseStack());
		world.collectSubmits(context);
		feature.tick(client -> {
			throw broken();
		}).onEndTick(null);
		world.collectSubmits(context);
		assertEquals(1, drawn[0]);
	}

	@Test
	void whatManyReadIsOnlySkipped() {
		int[] calls = {0};
		int[] forgotten = {0};
		FeatureGuard shared = FeatureGuard.shared("test tab list").letGo(() -> forgotten[0]++);
		ClientTickEvents.EndTick tick = shared.tick(client -> {
			if (++calls[0] <= 2) {
				throw broken();
			}
		});
		for (int i = 0; i < 4; i++) {
			tick.onEndTick(null);
		}
		assertEquals(4, calls[0]);
		assertFalse(shared.off());
		assertEquals(2, forgotten[0], "what was half read is forgotten each time");
		assertEquals(1, logged.size(), logged::toString);
	}

	@Test
	void errorsAreNotCaught() {
		FeatureGuard feature = FeatureGuard.of("test errors");
		assertThrows(AssertionError.class, () -> feature.tick(client -> {
			throw new AssertionError("a test's own");
		}).onEndTick(null));
		assertThrows(OutOfMemoryError.class, () -> feature.tick(client -> {
			throw new OutOfMemoryError("not really");
		}).onEndTick(null));
		assertFalse(feature.off());
		assertTrue(logged.isEmpty());
	}

	@Test
	void aFailingWorldDrawLeavesThePoseAndTheTickAlone() {
		PoseStack stack = new PoseStack();
		stack.pushPose();
		stack.translate(1f, 2f, 3f);
		PoseStack.Pose top = stack.last();
		PoseStack.Pose was = top.copy();
		int[] calls = {0, 0};
		FeatureGuard feature = FeatureGuard.of("test world");
		LevelRenderEvents.CollectSubmits world = feature.world(context -> {
			calls[0]++;
			context.poseStack().translate(9f, 9f, 9f);
			context.poseStack().pushPose();
			context.poseStack().pushPose();
			context.poseStack().scale(5f, 5f, 5f);
			Draw.setAlpha(0.2f);
			Draw.setZoom(3f);
			throw broken();
		});
		world.collectSubmits(context(stack));
		world.collectSubmits(context(stack));
		feature.tick(client -> calls[1]++).onEndTick(null);
		assertEquals(1, calls[0]);
		assertEquals(1, calls[1], "the tick goes on");
		assertTrue(top == stack.last(), "as deep as before");
		assertEquals(was.pose(), stack.last().pose());
		assertEquals(1f, Draw.alpha());
		assertEquals(1f, Draw.zoom());
		assertEquals(List.of("leaveLook"), asked, "the look and the font are put back, once");
		assertEquals(1, logged.size(), logged::toString);
	}

	@Test
	void aDrawThatStandsInForTheGamesTakesTheWholeFeature() {
		FeatureGuard feature = FeatureGuard.of("test wholly").wholly();
		feature.world(context -> {
			throw broken();
		}).collectSubmits(context(new PoseStack()));
		assertTrue(feature.off());
	}

	@Test
	void theHudsPoseIsAsDeepAndWhereItWas() {
		Matrix3x2fStack stack = new Matrix3x2fStack(16);
		stack.pushMatrix();
		stack.translate(4f, 5f);
		DrawBalance before = new DrawBalance();
		before.savePose(stack);
		stack.scale(2f, 2f);
		stack.pushMatrix();
		stack.translate(50f, 50f);
		stack.pushMatrix();
		before.restorePose(stack);
		assertEquals(4f, stack.m20());
		assertEquals(5f, stack.m21());
		assertEquals(1f, stack.m00());
		stack.popMatrix();
		assertEquals(0f, stack.m20());
		assertThrows(IllegalStateException.class, stack::popMatrix, "nothing is left on the stack");
	}

	@Test
	void hudLabelsAndPaintersAreWrappedOnce() {
		FeatureGuard feature = FeatureGuard.of("test once");
		HudElement hud = feature.hud((graphics, tracker) -> {
		});
		assertTrue(hud == FeatureGuard.unnamed(hud).hud(hud));
		SlotLayer.Painter painter = feature.slots((screen, graphics, mouseX, mouseY) -> {
		});
		assertTrue(painter == FeatureGuard.unnamed(painter).slots(painter));
	}

	private static LevelRenderContext context(PoseStack stack) {
		return (LevelRenderContext) Proxy.newProxyInstance(FeatureGuardTest.class.getClassLoader(), new Class<?>[] {LevelRenderContext.class},
			(proxy, method, arguments) -> method.getName().equals("poseStack") ? stack : null);
	}
}
