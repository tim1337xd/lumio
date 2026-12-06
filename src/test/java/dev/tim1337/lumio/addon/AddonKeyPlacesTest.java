package dev.tim1337.lumio.addon;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.feature.KeyPlace;
import dev.tim1337.lumio.config.setting.KeyClash;
import dev.tim1337.lumio.config.setting.KeySetting;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A key a feature adds for two places (Favorite items: in the world and in menus) is one row, which acts, and conflicts, in both. */
class AddonKeyPlacesTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	/** The test's key must not stay in the list of the mod's keys, which other tests go through. */
	@AfterAll
	static void forgetTheKey() throws ReflectiveOperationException {
		Field all = KeySetting.class.getDeclaredField("ALL");
		all.setAccessible(true);
		((List<?>) all.get(null)).removeIf(key -> ((KeySetting) key).key().startsWith("key.test."));
	}

	private static final class Favorites extends AddonFeature {
		Favorites() {
			super("test_favorites", "Favorites", "A feature of a test add-on.", false);
		}

		void register(KeyMapping key) {
			addKey(key, KeyPlace.WORLD);
			addKey(key, KeyPlace.SCREENS);
		}
	}

	@Test
	void aKeyAddedForTwoPlacesIsOneRowThatActsInBoth() {
		Favorites favorites = new Favorites();
		KeyMapping mapping = new KeyMapping("key.test.favorite", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC);
		favorites.register(mapping);

		List<KeySetting> rows = Adapters.featureOf(favorites).settings().stream()
			.filter(setting -> setting instanceof KeySetting key && key.mapping() == mapping).map(KeySetting.class::cast).toList();
		assertEquals(1, rows.size(), "one row on the feature's page");
		assertEquals(1, KeySetting.all().stream().filter(key -> key.mapping() == mapping).count(), "one entry in Module keys and the conflict check");

		KeySetting key = rows.getFirst();
		assertEquals(List.of(KeyClash.Context.WORLD, KeyClash.Context.ANY_MENU), key.contexts(), "both places kept");
		assertEquals(KeyClash.Kind.BOTH, KeyClash.between(key.contexts(), List.of(KeyClash.Context.WORLD)), "conflicts with a key of the world");
		assertEquals(KeyClash.Kind.BOTH, KeyClash.between(key.contexts(), List.of(KeyClash.Context.ANY_MENU)), "and with a key of any menu");
		assertEquals(KeyClash.Kind.NONE, KeyClash.between(key.contexts(), List.of(KeyClash.Context.TYPING)), "never with one while typing");
	}
}
