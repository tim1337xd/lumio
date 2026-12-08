package dev.tim1337.lumio.ui.title;

import dev.tim1337.lumio.Lumio;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.api.experimental.util.FeatureGuard;
import dev.tim1337.lumio.ui.MacTitleScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.util.Optional;

/**
 * Another mod's or a resource pack's main menu. A mod that shows a main menu of its own (a title screen of its own class, such as a modpack's) or a resource
 * pack that brings the main menu's own art (its logo or its panorama) provides the main menu: Lumio then leaves the main menu alone completely, with no menu
 * of its own in its place, no glass on its buttons and no gear. Lumio's main menu setting keeps its value and says why it is off. Without such a mod or pack
 * nothing changes.
 */
public final class OtherMainMenu {
	private static final Identifier ID = Lumio.id("other_main_menu");
	/** What a resource pack that restyles the main menu replaces: the logo, and the first picture of the panorama behind it. */
	private static final Identifier[] TITLE_ART = {Identifier.withDefaultNamespace("textures/gui/title/minecraft.png"),
		Identifier.withDefaultNamespace("textures/gui/title/background/panorama_0.png")};
	/** The resource packs a player chose are packs from files; the game's own, the mods' and the server's are not. */
	private static final String PLAYER_PACK = "file/";
	private static final String LUMIO_PACKAGE = "dev.tim1337.lumio.";
	private static final String GAME_PACKAGE = "net.minecraft.";

	/** A mod's title screen counts once it stayed the screen this long: one that only passes through (a bridge at the start, as a loading screen mod has) does not. */
	private static final int STAYS_TICKS = 20;

	private static volatile String mod;
	private static volatile String pack;
	private static Class<?> candidate;
	private static int candidateTicks;
	/** The screen of another mod that took the main menu's place before the main menu drew a frame, as a modpack's own main menu does. */
	private static Class<?> takenOverBy;
	private static boolean menuDrawn;

	private OtherMainMenu() {
	}

	/** Reads which resource pack, if any, brings its own main menu art, on every resource load, and watches the main menu's first frame. */
	public static void register() {
		ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(ID, (ResourceManagerReloadListener) OtherMainMenu::resourcesLoaded);
		FeatureGuard guard = FeatureGuard.of("other main menu");
		ClientTickEvents.END_CLIENT_TICK.register(guard.tick(OtherMainMenu::tick));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (mainMenu(screen)) {
				ScreenEvents.afterExtract(screen).register(guard.screen((shown, graphics, mouseX, mouseY, delta) -> menuDrawn = true));
			}
		});
	}

	/**
	 * Every change of the screen. Another mod's screen set in the main menu's place before the main menu drew its first frame (the player has not seen
	 * it, so it is not a button of the menu they pressed) is that mod's main menu.
	 */
	public static void screenChanging(Screen from, Screen to) {
		if (to == null) {
			return;
		}
		if (mainMenu(to)) {
			menuDrawn = false;
		} else if (mainMenu(from) && !menuDrawn && !gameOrLumio(to.getClass()) && Minecraft.getInstance().level == null) {
			takenOverBy = to.getClass();
		}
	}

	private static boolean mainMenu(Screen screen) {
		return screen instanceof TitleScreen || screen instanceof MacTitleScreen;
	}

	private static boolean gameOrLumio(Class<?> type) {
		return type.getName().startsWith(GAME_PACKAGE) || type.getName().startsWith(LUMIO_PACKAGE);
	}

	/** @return whether the screen is a main menu of another mod: its own kind of title screen, or a screen that took the main menu's place */
	private static boolean othersMenu(Screen screen) {
		return screen != null && (screen instanceof TitleScreen && !gameOrLumio(screen.getClass()) || screen.getClass() == takenOverBy);
	}

	/** @return the name of the mod or resource pack that provides the main menu, or null while it is the game's own, which Lumio's may replace */
	public static String name() {
		String byMod = mod;
		return byMod != null ? byMod : pack;
	}

	/** Another mod's main menu that stays the screen makes that mod the main menu's provider for the rest of the session. */
	private static void tick(Minecraft client) {
		if (mod != null) {
			return;
		}
		Screen screen = client.gui.screen();
		Class<?> type = othersMenu(screen) ? screen.getClass() : null;
		if (type != candidate) {
			candidate = type;
			candidateTicks = 0;
			return;
		}
		if (type != null && ++candidateTicks >= STAYS_TICKS) {
			mod = ownerOf(type);
			Logs.info("The main menu comes from {} ({}): Lumio leaves it alone", mod, type.getName());
		}
	}

	/** @return whether the screen is the main menu someone else provides: the game's title screen or another mod's, while a mod or pack provides it */
	public static boolean providedElsewhere(Screen screen) {
		// another mod's own main menu is its own from its first frame on, before it counts as the main menu
		return othersMenu(screen) || screen instanceof TitleScreen && name() != null;
	}

	private static void resourcesLoaded(ResourceManager manager) {
		String found = null;
		for (Identifier art : TITLE_ART) {
			Optional<Resource> resource = manager.getResource(art);
			if (resource.isPresent() && resource.get().source().packId().startsWith(PLAYER_PACK)) {
				PackResources source = resource.get().source();
				found = source.location().title().getString();
				break;
			}
		}
		if (found != null && !found.equals(pack)) {
			Logs.info("The resource pack {} restyles the main menu: Lumio leaves it alone", found);
		}
		pack = found;
	}

	/** @return the name of the mod whose jar holds the class; the class's package when none does */
	private static String ownerOf(Class<?> type) {
		String file = type.getName().replace('.', '/') + ".class";
		for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
			if (container.findPath(file).isPresent()) {
				return container.getMetadata().getName();
			}
		}
		return type.getPackageName();
	}
}
