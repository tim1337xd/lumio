package dev.tim1337.lumio.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.ui.EditableHud;

import com.google.gson.JsonObject;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The size steps: one list for every HUD element, which every element can be set to, and saved sizes between the steps stay as they are. */
class PanelSizesTest {
	private static final float EPS = 0.0001f;

	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	@Test
	void theStepsAreTheFiveAskedFor() {
		assertArrayEquals(new String[]{"0.6", "0.8", "1.0", "1.2", "1.4"}, PanelSizes.stepLabels());
		assertEquals(PanelSizes.stepLabels().length, PanelSizes.stepCount());
		for (int i = 0; i < PanelSizes.stepCount(); i++) {
			assertEquals(Float.parseFloat(PanelSizes.stepLabels()[i]), PanelSizes.step(i), EPS);
			assertEquals(i, PanelSizes.stepOf(PanelSizes.step(i)));
		}
	}

	@Test
	void everyElementCanHaveEveryStep() {
		for (EditableHud element : ModFeatures.editableHuds()) {
			for (int i = 0; i < PanelSizes.stepCount(); i++) {
				float step = PanelSizes.step(i);
				assertTrue(element.hudMinScale() <= step && step <= element.hudMaxScale(), element.hudName() + " cannot be " + step);
				float before = element.hudScale();
				element.hudSetScaleAnchored(step);
				// the bars stacked at the hotbar have its size and none of their own
				assertTrue(element.hudSizeNote() != null || Math.abs(element.hudScale() - step) < EPS, element.hudName() + " does not take " + step);
				element.hudSetScaleAnchored(before);
			}
		}
	}

	@Test
	void theCardHasNoListOfItsOwn() throws IOException {
		// a row of numbers written as sizes ({0.9f, 1f, ...}) anywhere in the HUD's classes would be a second list
		Pattern list = Pattern.compile("(?i)float\\[\\]\\s+\\w*(size|step|scale)\\w*\\s*=\\s*\\{");
		List<String> found = new ArrayList<>();
		for (String folder : List.of("ui", "hud")) {
			try (Stream<Path> files = Files.walk(Path.of("src/main/java/dev/tim1337/lumio", folder))) {
				for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
					if (!file.endsWith("PanelSizes.java") && list.matcher(Files.readString(file)).find()) {
						found.add(file.toString());
					}
				}
			}
		}
		assertEquals(List.of(), found, "size steps outside PanelSizes");
	}

	@Test
	void theStepsRowOfAPageShowsASizeBetweenTheStepsAsNone() {
		FloatSetting size = new FloatSetting("scale", net.minecraft.network.chat.Component.literal("Size"), 1f, PanelSizes.LEAST, PanelSizes.MOST, 2).percent();
		SizeStepSetting row = new SizeStepSetting("steps", net.minecraft.network.chat.Component.literal("Size"), size);
		assertEquals(2, row.chosenIndex());
		size.set(0.9f);
		assertEquals(-1, row.chosenIndex());
		assertEquals(size.valueText(), row.valueText());
		assertTrue(row.description().contains(size.valueText()));
		row.set(PanelSizes.Step.SMALLEST);
		assertEquals(0.6f, size.get(), EPS);
		assertEquals(0, row.chosenIndex());
	}

	@Test
	void aSavedSizeBetweenTheStepsStays() {
		for (float saved : new float[]{0.9f, 1.1f}) {
			assertEquals(-1, PanelSizes.stepOf(saved), "no step is highlighted for " + saved);
			for (EditableHud element : ModFeatures.editableHuds()) {
				Feature feature = element.hudFeature();
				if (!(feature instanceof HudPanelFeature) || element != feature) {
					continue;
				}
				FloatSetting scale = (FloatSetting) feature.settingOf("scale");
				JsonObject json = feature.save();
				json.addProperty("look_mode", "CUSTOM");
				json.addProperty("scale", saved);
				feature.load(json);
				assertEquals(saved, scale.get(), EPS, element.hudName());
				assertEquals(saved, element.hudScale(), EPS, element.hudName());
				assertEquals(saved, feature.save().get("scale").getAsFloat(), EPS, element.hudName() + " saved again");
				feature.resetSettings();
			}
		}
	}
}
