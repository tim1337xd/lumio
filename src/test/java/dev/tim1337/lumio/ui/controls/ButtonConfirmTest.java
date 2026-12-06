package dev.tim1337.lumio.ui.controls;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.tim1337.lumio.addon.MainSettingFactory;
import dev.tim1337.lumio.config.setting.ButtonSetting;
import dev.tim1337.lumio.ui.Control;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

/** An add-on's red button runs its action on the second click only; any other runs it on the first. */
class ButtonConfirmTest {
	private int runs;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void aRedButtonAsksFirst() throws ReflectiveOperationException {
		Control control = control(true);
		release(control);
		assertEquals(0, runs, "the first click only asks");
		release(control);
		assertEquals(1, runs, "the second click runs it");
		release(control);
		assertEquals(1, runs, "the next one asks again");
	}

	@Test
	void theQuestionRunsOut() throws ReflectiveOperationException {
		Control control = control(true);
		release(control);
		Field armedAt = ButtonControl.class.getDeclaredField("armedAt");
		armedAt.setAccessible(true);
		armedAt.setLong(control, armedAt.getLong(control) - 5_000L);
		release(control);
		assertEquals(0, runs, "a late second click asks again");
	}

	@Test
	void anyOtherButtonRunsAtOnce() throws ReflectiveOperationException {
		release(control(false));
		assertEquals(1, runs);
	}

	private Control control(boolean destructive) {
		return ((ButtonSetting) MainSettingFactory.INSTANCE.action("reset", Component.literal("Numbers"), Component.literal("Start over"), destructive,
			() -> runs++)).createControl(() -> { });
	}

	/** The end of a click on the button; its start plays a sound, which needs the game. */
	private static void release(Control control) throws ReflectiveOperationException {
		Field pressed = ButtonControl.class.getDeclaredField("pressed");
		pressed.setAccessible(true);
		pressed.setBoolean(control, true);
		for (String size : new String[] {"width", "height"}) {
			Field field = Control.class.getDeclaredField(size);
			field.setAccessible(true);
			field.setInt(control, 20);
		}
		control.mouseReleased(10, 10);
	}
}
