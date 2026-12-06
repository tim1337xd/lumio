package dev.tim1337.lumio.addon;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.AddonInfo;
import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.setting.Toggle;
import dev.tim1337.lumio.config.ConfigStore;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.FeatureManagerAccess;
import dev.tim1337.lumio.config.SharedConfig;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.game.GameProvider;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An add-on's step on its saved settings, in each way settings come in: the settings file, a config saved in Configs and an imported one. */
class SettingsUpgradeTest {
	private static final AddonInfo ADDON = new AddonInfo("test-upgrade", "Upgrade", "1.0.0", ">=1.0.0 <2.0.0", "Moves settings.");
	private static final String CODE_DEFAULTS = "lumio.test.codeDefaults";
	/** As an older version saved it: the switch was a feature of its own, and the sound had another key. */
	private static final String OLD = "{\"_version\":16,\"test_old_riddle\":{\"enabled\":false},\"test_mobs\":{\"enabled\":true,\"ping\":true}}";
	private static final String KEPT = "test-upgrade.before-one-page.bak";

	@TempDir
	static Path game;

	private static final class Mobs extends AddonFeature {
		final Toggle riddle = add(settings().toggle("riddle", Component.literal("Riddle"), true));
		final Toggle sound = add(settings().toggle("sound", Component.literal("Sound"), false));

		Mobs() {
			super("test_mobs", "Mobs", "A feature of a test add-on.", false);
		}
	}

	private Mobs mobs;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
		// the settings files go to a folder of the test
		FabricLoaderImpl.INSTANCE.setGameProvider((GameProvider) Proxy.newProxyInstance(SettingsUpgradeTest.class.getClassLoader(), new Class<?>[]{GameProvider.class},
			(proxy, method, args) -> method.getName().equals("getLaunchDirectory") ? game : null));
	}

	@BeforeEach
	void start() throws IOException {
		System.setProperty(CODE_DEFAULTS, "true");
		Files.deleteIfExists(file(KEPT));
		register(SettingsUpgradeTest::onePage);
	}

	@AfterEach
	void end() {
		FeatureManagerAccess.forget(ADDON.id());
		new AddonCollector().freeze(List.of(), List.of(), Map.of());
		// waits for a save still being written, so none comes after the folder is gone
		FeatureManager.saveNow();
		System.clearProperty(CODE_DEFAULTS);
	}

	private void register(Consumer<JsonObject> step) {
		FeatureManagerAccess.forget(ADDON.id());
		mobs = new Mobs();
		assertTrue(new AddonCollector().initialize(context -> {
			context.registerFeature(mobs);
			context.registerSettingsUpgrade("one-page", step);
		}, ADDON));
	}

	private static void onePage(JsonObject saved) {
		JsonObject now = saved.get("test_mobs") instanceof JsonObject there ? there : new JsonObject();
		if (saved.remove("test_old_riddle") instanceof JsonObject riddle && riddle.has("enabled") && !now.has("riddle")) {
			now.add("riddle", riddle.get("enabled"));
		}
		if (now.has("ping")) {
			var ping = now.remove("ping");
			if (!now.has("sound")) {
				now.add("sound", ping);
			}
		}
		if (!now.isEmpty()) {
			saved.add("test_mobs", now);
		}
	}

	private static Path file(String name) {
		return AddonConfigs.fileOf(ADDON.id()).resolveSibling(name);
	}

	private static void write(Path file, String text) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, text);
	}

	private static JsonObject json(String text) {
		return JsonParser.parseString(text).getAsJsonObject();
	}

	private void assertMoved() {
		assertFalse(mobs.riddle.get(), "the switch of the feature that is gone");
		assertTrue(mobs.sound.get(), "the value under its new key");
	}

	@Test
	void theSettingsFileAndTheOldOneIsKeptOnce() throws IOException {
		Path file = AddonConfigs.fileOf(ADDON.id());
		write(file, OLD);
		FeatureManager.load();
		assertMoved();
		assertTrue(mobs.isEnabled());
		assertFalse(Files.exists(file(KEPT)), "nothing is written before the first save");

		FeatureManager.saveNow();
		JsonObject saved = json(Files.readString(file));
		assertFalse(saved.has("test_old_riddle"));
		assertFalse(saved.getAsJsonObject("test_mobs").has("ping"));
		assertEquals(OLD, Files.readString(file(KEPT)), "the file as it was, beside it");

		// the next start: the step runs again and changes nothing the player set since
		mobs.riddle.set(true);
		FeatureManager.saveNow();
		register(SettingsUpgradeTest::onePage);
		FeatureManager.load();
		assertTrue(mobs.riddle.get());
		assertTrue(mobs.sound.get());

		// an older version wrote its file again: what was kept first stays
		write(file, OLD.replace("\"ping\":true", "\"ping\":false"));
		FeatureManager.load();
		assertFalse(mobs.sound.get());
		FeatureManager.saveNow();
		assertEquals(OLD, Files.readString(file(KEPT)));
	}

	@Test
	void sectionsStillInTheMainFile() throws IOException {
		Files.deleteIfExists(AddonConfigs.fileOf(ADDON.id()));
		Path main = AddonConfigs.fileOf(ADDON.id()).getParent().resolveSibling("config.json");
		write(main, OLD);
		FeatureManager.load();
		assertMoved();
		FeatureManager.saveNow();
		assertEquals(OLD, Files.readString(main.resolveSibling("config.before-one-page.bak")));
	}

	@Test
	void anImportedConfig() {
		assertTrue(SharedConfig.isSettings(OLD));
		assertTrue(SharedConfig.importText(SharedConfig.encode(OLD)));
		assertMoved();
	}

	@Test
	void aConfigWithOnlyWhatTheOldFeatureHad() {
		String only = "{\"_version\":16,\"test_old_riddle\":{\"enabled\":false}}";
		assertTrue(SharedConfig.isSettings(only));
		assertFalse(SharedConfig.partsIn(only).isEmpty());
		assertTrue(SharedConfig.importText(only));
		assertFalse(mobs.riddle.get());
	}

	@Test
	void aConfigSavedInConfigs() throws IOException {
		// as it lies there since before the update
		Path configs = AddonConfigs.fileOf(ADDON.id()).getParent().resolveSibling("configs");
		write(configs.resolve("Mine.lumioconfig"), SharedConfig.encode(OLD));
		String imported = ConfigStore.freeName("Shared");
		assertTrue(ConfigStore.add(imported, OLD), "a pasted one is stored as it came");
		for (String name : List.of("Mine", imported)) {
			mobs.riddle.set(true);
			mobs.sound.set(false);
			ConfigStore.Saved saved = ConfigStore.list().stream().filter(config -> config.name().equals(name)).findFirst().orElseThrow();
			assertTrue(ConfigStore.load(saved, false), name);
			assertMoved();
		}
	}

	@Test
	void aConfigOfTodayIsTakenAsItIs() {
		assertTrue(SharedConfig.importText("{\"_version\":16,\"test_old_riddle\":{\"enabled\":false},\"test_mobs\":{\"riddle\":true,\"ping\":false,\"sound\":true}}"));
		assertTrue(mobs.riddle.get());
		assertTrue(mobs.sound.get());
	}

	@Test
	void aStepSeesNothingOfOthersAndAFailingOneChangesNothing() {
		register(saved -> {
			assertFalse(saved.has("sky") || saved.has("_version"));
			saved.add("sky", json("{\"enabled\":true}"));
			saved.remove("test_mobs");
			throw new IllegalStateException("failing halfway, on purpose");
		});
		boolean sky = ModFeatures.SKY.isEnabled();
		assertTrue(SharedConfig.importText("{\"_version\":16,\"sky\":{\"enabled\":" + sky + "},\"test_mobs\":{\"sound\":true}}"));
		assertTrue(mobs.sound.get());

		register(saved -> saved.add("sky", json("{\"enabled\":" + !sky + "}")));
		assertTrue(SharedConfig.importText("{\"_version\":16,\"test_mobs\":{\"sound\":true}}"));
		assertEquals(sky, ModFeatures.SKY.isEnabled(), "a step cannot set what is not its add-on's");
	}
}
