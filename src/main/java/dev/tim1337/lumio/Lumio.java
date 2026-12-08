package dev.tim1337.lumio;

import dev.tim1337.lumio.config.PageOutlines;
import dev.tim1337.lumio.api.experimental.debug.DebugHooks;
import dev.tim1337.lumio.api.experimental.util.FeatureGuard;
import dev.tim1337.lumio.api.experimental.util.HudCover;
import dev.tim1337.lumio.api.experimental.util.ScreenInput;
import dev.tim1337.lumio.addon.AddonLoader;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.command.ModCommands;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.features.music.MusicKeys;
import dev.tim1337.lumio.features.music.MusicService;
import dev.tim1337.lumio.features.visual.hud.HudStack;
import dev.tim1337.lumio.features.visual.world.AmbienceParticles;
import dev.tim1337.lumio.features.visual.world.cinematic.CinematicKeys;
import dev.tim1337.lumio.render.AmbienceDraw;
import dev.tim1337.lumio.render.FileTexture;
import dev.tim1337.lumio.render.SkyMeteorDraw;
import dev.tim1337.lumio.render.MenuGameTextures;
import dev.tim1337.lumio.render.ModPipelines;
import dev.tim1337.lumio.ui.ScreenTitles;
import dev.tim1337.lumio.ui.HudEditScreen;
import dev.tim1337.lumio.ui.HudStyle;
import dev.tim1337.lumio.ui.MenuGear;
import dev.tim1337.lumio.ui.MissingGlyphs;
import dev.tim1337.lumio.ui.Toasts;
import dev.tim1337.lumio.ui.UiSounds;
import dev.tim1337.lumio.ui.setup.SetupScreen;
import dev.tim1337.lumio.util.ModVersion;
import dev.tim1337.lumio.util.DebugLogFile;
import dev.tim1337.lumio.util.TakenClicks;
import dev.tim1337.lumio.api.experimental.debug.DebugNames;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import static dev.tim1337.lumio.ModFeatures.*;

/**
 * Client entrypoint of Lumio. Creates the features (see {@link ModFeatures}), loads their settings and registers the event hooks,
 * HUD elements, commands and key bindings in the order the features rely on.
 */
public class Lumio implements ClientModInitializer {
	public static final String MOD_ID = "lumio";

	/** Shared logger of the mod, named after the mod id. */
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	static {
		// Create all features as soon as this class is loaded. That can happen before onInitializeClient (an early mixin calling id() loads
		// this class), and code running that early may already look features up.
		ModFeatures.createAll();
	}

	/** @return whether a screen of the mod is open, all with text fields of their own: they ask for typed text while they are open; see ScreenInput */
	private static boolean takesTyping(net.minecraft.client.gui.screens.Screen screen) {
		return screen instanceof dev.tim1337.lumio.ui.MacScreen || screen instanceof dev.tim1337.lumio.ui.MacOptionsScreen || screen instanceof dev.tim1337.lumio.ui.MacTitleScreen
			|| screen instanceof dev.tim1337.lumio.ui.HudEditScreen || screen instanceof dev.tim1337.lumio.ui.setup.SetupScreen || screen instanceof dev.tim1337.lumio.features.music.SourceSetupScreen;
	}

	@Override
	public void onInitializeClient() {
		Logs.info("Lumio {} for Minecraft {}", ModVersion.forLog(), SharedConstants.getCurrentVersion().name());
		HudCover.add(ScreenTitles::hidesHud);
		HudCover.add(dev.tim1337.lumio.ui.ColoredCustomizeScreen::hidesHud);
		// The steps run in this order: the HUD elements attached in them are drawn in the order they were attached, and features rely on the
		// add-ons and the settings being loaded before their hooks are registered.
		prepareShaders();
		loadAddonsAndSettings();
		rememberJoinedServer();
		loadWhite();
		registerHudFrame();
		registerKeysAndCommands();
		registerTicks();
		registerWaypoints();
		registerFeatureHooks();
		registerHudElements();
	}

	private static void prepareShaders() {
		// Prepare the mod's shaders now; ModPipelines compiles them one by one right after the game has loaded instead of on first use, which
		// used to stall the menu fade-in and the first frames of a world for a good part of a second. They are not registered as required
		// pipelines, so a shader the GPU driver rejects cannot block the game from loading.
		for (String name : new String[]{"dev.tim1337.lumio.render.CustomSky", "dev.tim1337.lumio.render.MenuWorld", "dev.tim1337.lumio.render.GlassPanes", "dev.tim1337.lumio.render.OutlineRenderTypes", "dev.tim1337.lumio.render.RoundedShapes", "dev.tim1337.lumio.render.Arcs"}) {
			try {
				Class.forName(name, true, Lumio.class.getClassLoader());
			} catch (ClassNotFoundException | LinkageError e) {
				Logs.warn("Could not prepare the shaders of {}", name, e);
			}
		}
	}

	private static void loadAddonsAndSettings() {
		// the add-ons register their features and providers now: after the features of the main mod exist, before the settings are read
		PageOutlines.apply(MOD_ID);
		// the waypoints' place key first: an add-on lists it on its own page too (points in a dungeon room)
		WAYPOINTS.registerKeys();
		AddonLoader.load();
		dev.tim1337.lumio.ModFeatures.CHAT.addonsLoaded();
		FeatureManager.load();
		dev.tim1337.lumio.menu.Presets.tellPlaces();
		// key combinations of the key mappings (Tab + R), beside the game's own keys; small, read once like the config
		dev.tim1337.lumio.features.misc.keybinds.KeyCombos.load();
		// the game's crop and particle textures for the main menu's world, read while the game loads
		MenuGameTextures.register();
		// another mod's or a resource pack's main menu, which Lumio then leaves alone
		dev.tim1337.lumio.ui.title.OtherMainMenu.register();
		UiSounds.warmUp();
		// read-only, for a debug tool: Lumio's font buffers, shared per font file
		dev.tim1337.lumio.api.experimental.debug.DebugHooks.view("lumio.fonts", () -> java.util.List.of(dev.tim1337.lumio.render.SharedFontMemory.describe()));
		// the update check (off at first) and the notice; nothing reaches the network here
		dev.tim1337.lumio.update.Updates.register();
	}

	private static void rememberJoinedServer() {
		// Remember the joined server for the main menu's "rejoin" button
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			var server = client.getCurrentServer();
			if (server != null && server.ip != null) {
				MENUS.rememberServer(server.name, server.ip);
			}
		});
	}

	/** The white picture the world's plain shapes are drawn with is there before the first of them is, see {@link FileTexture}. */
	private static void loadWhite() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> FileTexture.load(FileTexture.WHITE));
	}

	/** What frames the HUD and every screen: the HUD theme, the HUD fit, world labels, notifications and typed text. */
	private static void registerHudFrame() {
		// The HUD may use its own theme: it is applied from the first HUD element to the last, menus keep the menu theme
		// both run in every frame, also where another mod keeps the HUD as a picture: the panels between them take their theme from them
		HudElementRegistry.addFirst(id("hud_theme_begin"), FeatureGuard.shared("HUD theme").hud((graphics, tracker) -> {
			dev.tim1337.lumio.render.HudCaches.drawnLive();
			dev.tim1337.lumio.render.GlassPanes.hudBegins();
			HudEditScreen.dimWorld(graphics);
			HudStyle.beginHud();
			HudStack.newFrame();
		}));
		HudElementRegistry.addLast(id("hud_theme_end"), (graphics, tracker) -> {
			dev.tim1337.lumio.render.HudCaches.drawnLive();
			HudStyle.endHud();
		});
		// after the whole HUD: where every element lies now, so the next frame keeps the panels on the screen and off each other
		// what stands at a place in the world lies under all of the HUD: before everything that is attached behind the game's first element
		HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, id("world_labels"), dev.tim1337.lumio.api.experimental.util.WorldLabels::draw);
		// Error notifications, drawn over the game and over every screen
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("toasts"), FeatureGuard.shared("notifications").hud(Toasts::renderHud));
		ScreenEvents.AfterExtract toasts = FeatureGuard.shared("notifications over a screen").screen((shown, graphics, mouseX, mouseY, delta) -> Toasts.render(graphics));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			ScreenEvents.afterExtract(screen).register(toasts);
			ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> {
				if (takesTyping(shown)) {
					ScreenInput.wantText();
				}
				ScreenInput.applyText();
			});
		});
		// without a screen no frame above says it any more
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("typed text").tick(client -> {
			if (client.gui.screen() == null) {
				ScreenInput.applyText();
			}
		}));
	}

	private static void registerKeysAndCommands() {
		BLOCK_OVERLAY.register();
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("action_bar_hud"), ACTION_BAR::render);
		MUSIC.registerKeys();
		CINEMATIC.registerKeys();
		CAMERA.registerKeys();
		MenuGear.register();
		Toasts.register();
		TakenClicks.register();
		// which symbols the menu font lacks, read from the font file in the background
		MissingGlyphs.load();

		ModCommands.register();
	}

	private static void registerTicks() {
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("shaders").tick(ModPipelines::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(AMBIENCE.id()).tick(client -> AmbienceParticles.tick(client, AMBIENCE)));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of("setup").tick(SetupScreen::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("music service").tick(MusicService::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(BORDERLESS.id()).tick(BORDERLESS::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(CAMERA.id()).tick(CAMERA::tick));
	}

	private static void registerWaypoints() {
		WAYPOINTS.start();
		// the player's own points and the markers of every add-on: one that fails must not take the others for the whole session
		FeatureGuard waypointsGuard = FeatureGuard.shared("waypoints");
		LevelRenderEvents.COLLECT_SUBMITS.register(waypointsGuard.world(WAYPOINTS::collect));
		dev.tim1337.lumio.api.experimental.util.WorldLabels.add(waypointsGuard.hud(WAYPOINTS::drawLabels));
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> WAYPOINTS.blockBroken(pos));
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("waypoint_recording"), waypointsGuard.hud(WAYPOINTS::renderRecording));
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("waypoint_map"), WAYPOINT_MAP::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("waypoint_big_map"), waypointsGuard.hud(WAYPOINTS::renderBigMap));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(WAYPOINT_MAP.id()).tick(client -> WAYPOINT_MAP.tick()));
		ClientTickEvents.END_CLIENT_TICK.register(waypointsGuard.tick(WAYPOINTS::tick));
	}

	/** The ticks, world drawing and overlays of the other features, the settings flush and the Debug log switch. */
	private static void registerFeatureHooks() {
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(CHAT.id()).tick(CHAT::tick));
		// The music players' controls take clicks on screens while the mouse is free, where the screen has nothing of its own
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			ScreenMouseEvents.allowMouseClick(screen).register((shown, event) -> {
				int button = ScreenInput.button(event);
				if (!MUSIC.playerClick(shown, event.x(), event.y(), button)) {
					return true;
				}
				// the release is the player's too (it may end a drag of the song bar first): over a menu the game would throw the item on the cursor
				TakenClicks.taken(shown, button);
				return false;
			});
			ScreenMouseEvents.allowMouseRelease(screen).register((shown, event) -> !MUSIC.playerRelease(ScreenInput.button(event)));
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(FeatureGuard.of(AMBIENCE.id()).world(AmbienceDraw::collect));
		LevelRenderEvents.COLLECT_SUBMITS.register(FeatureGuard.of("sky meteors").world(SkyMeteorDraw::collect));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(WALK.id()).tick(WALK::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(ARROW_TRAILS.id()).tick(ARROW_TRAILS::tick));
		LevelRenderEvents.COLLECT_SUBMITS.register(FeatureGuard.of(ARROW_TRAILS.id()).world(ARROW_TRAILS::collect));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("settings file").tick(client -> FeatureManager.flushIfDue()));
		// the Debug log switch: its file listens to the probes while it is on (a no-op while nothing changes)
		DebugLogFile.install();
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("debug log switch").tick(client -> DebugHooks.wantLogFile(DebugLogFile.SWITCH, DEBUG != null && DEBUG.isEnabled())));
		// the names the debug log leaves out, read on the game's thread while a probe listens
		DebugLogFile.nameSources();
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("debug log names").tick(client -> {
			if (DebugHooks.ACTIVE) {
				DebugNames.refreshIfDue(System.currentTimeMillis());
			}
		}));
		// Flush pending setting changes when the game closes
		Runtime.getRuntime().addShutdownHook(new Thread(FeatureManager::saveNow, "Lumio settings"));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of("music warm up").tick(client -> MUSIC.warmUp()));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("music keys").tick(MusicKeys::tick));
		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.of(CINEMATIC.id()).letGo(CINEMATIC::leave).tick(CinematicKeys::tick));
		// While the HUD is hidden, the letterbox bars and subtitles are drawn by a mixin; otherwise they are drawn here, above the HUD
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("cinematic_overlay"), FeatureGuard.of(CINEMATIC.id()).hud((graphics, tracker) -> {
			if (!CINEMATIC.hidesHud()) {
				CINEMATIC.renderOverlay(graphics, tracker);
			}
		}));

		ClientTickEvents.END_CLIENT_TICK.register(FeatureGuard.shared("commands").tick(ModCommands::openPendingScreen));
	}

	/** The HUD panels of the features, and the vanilla elements they replace while they are on. */
	private static void registerHudElements() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("info_bar"), FeatureGuard.of(INFO_BAR.id()).hud(INFO_BAR::render));
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("music_window"), FeatureGuard.of(MUSIC.id()).hud(MUSIC::renderWindow));
		LevelRenderEvents.COLLECT_SUBMITS.register(FeatureGuard.of(MUSIC.id()).world(MUSIC::collectWorld));
		// the glows of the world lyrics, after the see-through blocks behind them
		LevelRenderEvents.AFTER_TRANSLUCENT_TERRAIN.register(FeatureGuard.shared("late glows").world(dev.tim1337.lumio.render.LateSubmits::submit)::collectSubmits);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("armor_hud"), ARMOR::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("inventory_hud"), INVENTORY::render);
		// Replace the vanilla hotbar and armor bar while the corresponding features are enabled
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (graphics, tracker) -> {
			if (HOTBAR.isEnabled() && !HOTBAR.failed()) {
				graphics.nextStratum(); // own layer, like every panel
				HOTBAR.render(graphics, tracker);
			} else {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, id("item_name"), HOTBAR.nameGuard.hud(HOTBAR::renderName));
		// Replace the vanilla boss bars while the feature is enabled
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, original -> (graphics, tracker) -> {
			if (BOSS_BARS.replacesVanilla()) {
				BOSS_BARS.render(graphics, tracker);
			} else {
				original.extractRenderState(graphics, tracker);
			}
		});
		// The vanilla item name and action bar move up above the stacked bars, so they never cover them
		HudElementRegistry.replaceElement(VanillaHudElements.HELD_ITEM_TOOLTIP, original -> (graphics, tracker) -> {
			if (!HOTBAR.hidesVanillaName()) {
				boolean lifted = HudStack.beginLift(graphics, HudStack.vanillaNameBottom(graphics.guiHeight()), true);
				original.extractRenderState(graphics, tracker);
				HudStack.endLift(graphics, lifted);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, original -> (graphics, tracker) -> {
			boolean lifted = HudStack.beginLift(graphics, HudStack.vanillaActionBarBottom(graphics.guiHeight()), false);
			original.extractRenderState(graphics, tracker);
			HudStack.endLift(graphics, lifted);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.AIR_BAR, original -> (graphics, tracker) -> {
			if (!STATUS.hidesVanillaAir()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("scoreboard_hud"), SCOREBOARD::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.PLAYER_LIST, id("tab_list_hud"), TAB_LIST::render);
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (graphics, tracker) -> {
			if (!SCOREBOARD.hidesVanilla()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, original -> (graphics, tracker) -> {
			if (!TAB_LIST.hidesVanilla()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, original -> (graphics, tracker) -> {
			if (!ARMOR.hidesVanillaBar() && !STATUS.hidesVanillaArmor()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("status_bars"), STATUS.guard.hud(STATUS::render));
		HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, original -> (graphics, tracker) -> {
			if (!STATUS.hidesVanillaHealthFood()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, original -> (graphics, tracker) -> {
			if (!STATUS.hidesVanillaHealthFood()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, original -> (graphics, tracker) -> {
			if (!STATUS.hidesVanillaXp()) {
				original.extractRenderState(graphics, tracker);
			}
		});
		// The info bar slot below the hotbar also holds the horse jump bar, which is left untouched
		HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, original -> (graphics, tracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (!STATUS.hidesVanillaXp() || client.player == null || client.player.jumpableVehicle() != null) {
				original.extractRenderState(graphics, tracker);
			}
		});

	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
