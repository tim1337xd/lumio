package dev.tim1337.lumio.hud;

import dev.tim1337.lumio.api.experimental.util.DrawBalance;
import dev.tim1337.lumio.api.experimental.util.FeatureGuard;
import dev.tim1337.lumio.render.PlainVeil;
import dev.tim1337.lumio.render.WorldBackdrop;
import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.experimental.draw.PanelKit;
import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.api.experimental.motion.Spring;
import dev.tim1337.lumio.api.setting.Choice;
import dev.tim1337.lumio.api.setting.Toggle;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.SettingsView;
import dev.tim1337.lumio.config.setting.ActionRowSetting;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.ButtonSetting;
import dev.tim1337.lumio.config.setting.ColorSetting;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.features.visual.hud.HudStack;
import dev.tim1337.lumio.ui.ScreenTitles;
import dev.tim1337.lumio.ui.Eased;
import dev.tim1337.lumio.ui.EditableHud;
import dev.tim1337.lumio.ui.HudEditScreen;
import dev.tim1337.lumio.ui.HudParts;
import dev.tim1337.lumio.ui.HudStyle;
import dev.tim1337.lumio.ui.MacScreen;
import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.ui.PagePreview;
import dev.tim1337.lumio.ui.PanelDepth;
import dev.tim1337.lumio.ui.PanelStyle;
import dev.tim1337.lumio.ui.PanelTheme;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.WidthSnap;

import com.google.gson.JsonObject;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Base class of HUD panels in the style of the info bar: a glass surface with content on it. It knows its position (a distance from one of the
 * screen edges), size and appearance, and can be moved and resized in the HUD editor. The content is drawn by the subclass.
 */
public abstract class HudPanelFeature extends Feature implements EditableHud {
	public enum Anchor {
		LEFT, CENTER, RIGHT
	}

	private final String hudName;
	// where the panel is placed from: 0 left or top, 1 center, 2 right or bottom (hidden settings, part of the HUD layout); it starts at the edge
	// the panel was made for, and the HUD editor moves it to the nearest one when the panel is dropped
	private final FloatSetting anchorX;
	private final FloatSetting anchorY;
	private static final int START = 0;
	private static final int MIDDLE = 1;
	private static final int END = 2;

	/** Where the panel's look comes from: the global HUD theme, or its own settings below. */
	private final EnumSetting<PanelLook.Mode> lookMode = add(new EnumSetting<>("look_mode", Component.literal("Look"), PanelLook.Mode.THEME, PanelLook.Mode::displayName,
		EnumSetting.Style.SEGMENTED), "Panel");
	private final PanelLook look = new PanelLook(lookMode);

	protected final ColorSetting accent = add(new ColorSetting("accent", Component.literal("Accent"), SystemColors.BLUE_RGB).menuByDefault(), "Panel");
	protected final FloatSetting scale = add(new FloatSetting("scale", Component.literal("Size"), 1f, PanelSizes.LEAST, PanelSizes.MOST, 2).percent(), "Panel");
	/** Shared default width of the SkyBlock cards (profit, commissions, pity, pests, visitors, farming), so they line up when stacked. */
	protected static final int SKYBLOCK_WIDTH = 200;

	/**
	 * The panel's style: as set for all panels, or glass or Plain for this one (2026-11-29). It replaced the Background switch; a panel saved with the
	 * background off became Plain ({@link PlainMigration}).
	 */
	protected final EnumSetting<PanelStyle.Own> panelStyle = add(new EnumSetting<>("panel_style", Component.literal("Style"), PanelStyle.Own.FOLLOW,
		PanelStyle.Own::displayName, EnumSetting.Style.SEGMENTED), "Panel");
	protected final BooleanSetting glow = add(new BooleanSetting("glow", Component.literal("Glow"), false), "Panel");
	/** Whether the glow is the soft one. */
	private final BooleanSetting glowSoft = add(new BooleanSetting("glow_soft", Component.literal("Soft glow"), false), "Panel");
	protected final EnumSetting<PanelLook.Glow> glowRow = add(PanelLook.glowRow("glow_row", glow, glowSoft), "Panel");
	/** The panel's theme: the HUD theme, or its own glass, dark or light. Also selectable from the panel's menu in the HUD editor. */
	protected final EnumSetting<PanelTheme> panelTheme = add(new EnumSetting<>("panel_theme",
		Component.literal("Theme"), PanelTheme.HUD, PanelTheme::displayName, EnumSetting.Style.SEGMENTED), "Panel");
	/** How much the game shows through the panel's background, from 0 to 80 %; set in its card in the HUD editor. */
	protected final FloatSetting seeThrough = add(new FloatSetting("see_through", Component.literal("See-through"), 0f, 0f, 0.8f, 2).percent().step(0.05f),
		"Panel");
	/** The panel's depth effect: as set in the menu settings, or on or off for this panel; also chosen in its card in the HUD editor. */
	protected final EnumSetting<PanelDepth> panelDepth = add(new EnumSetting<>("panel_depth",
		Component.literal("Depth effect"), PanelDepth.MENU, PanelDepth::displayName, EnumSetting.Style.SEGMENTED), "Panel");
	/** How this panel shows while a menu with slots is open: as the HUD's setting says, or always, or never. */
	private final EnumSetting<HudInMenus.Own> inMenus = add(new EnumSetting<>("in_menus", Component.literal("In menus"), HudInMenus.Own.FOLLOW,
		value -> Component.literal(value.label()), EnumSetting.Style.DROPDOWN), "Panel");
	/** Cached icon stacks for panel headers: creating a new stack every frame was measurable overhead. */
	private static final Map<Item, ItemStack> ICONS = new IdentityHashMap<>();

	/** @return a cached stack of the item, to draw as an icon */
	protected static ItemStack itemIcon(Item item) {
		return ICONS.computeIfAbsent(item, ItemStack::new);
	}

	/** The panel appearance settings (size, background, theme) come after the panel's own settings. */
	@Override
	public Set<String> trailingSections() {
		return Set.of("Panel");
	}

	/** Kept for the add-ons: every panel can be Plain now, so there is nothing left to offer. */
	protected void offerNoBackground() {
	}

	/** For a panel whose background is its only surface: without the background its glow and depth rows have nothing to act on. */
	protected final void glowAndDepthNeedBackground() {
		glowRow.visibleWhen(this::hasBackground);
		panelDepth.visibleWhen(this::hasBackground);
	}

	/** Places the panel by default from the middle of the screen's height, as the game places its sidebar scoreboard. */
	protected final void placeCenteredVertically() {
		anchorY.setDefault((float) MIDDLE);
		anchorY.reset();
	}

	/** @return whether the glass background is drawn: always but in the Plain style */
	protected boolean hasBackground() {
		return !plain();
	}

	/** @return whether the panel is drawn in the Plain style: its own choice, or the style set for all panels */
	public boolean plain() {
		PanelStyle global = ModFeatures.MENU == null ? PanelStyle.GLASS : ModFeatures.MENU.hudPanelStyle();
		return panelStyle.get().resolve(global) == PanelStyle.PLAIN;
	}

	@Override
	public boolean ownPlain() {
		return panelStyle.get() == PanelStyle.Own.PLAIN;
	}

	/** Corner radius of the glass when it was last drawn, in panel pixels. */
	private float lastRadius = 12f;
	/** Distance from the anchored side edge and from the top or bottom edge, set in the HUD editor. */
	private final FloatSetting x;
	private final FloatSetting y;

	/** The default places on a medium and a small screen; null where the one for a large screen holds too. */
	private Place mediumPlace;
	private Place smallPlace;

	/** A default place: the anchors across and down ({@link HudAnchors}), the distances from them, in GUI pixels, and the size there; 0 for the usual one. */
	private record Place(int across, int down, float x, float y, float size) {
	}

	/** Where presets that ship with the mod put the panel, with their size: such a place is nobody's choice either. */
	private final List<Place> presetPlaces = new ArrayList<>();
	/** Whether the player set the size themselves, for a panel with another default size on small screens: the usual size can be their choice too. Null for others. */
	private BooleanSetting sizeChosen;
	/** Saved before {@link #sizeChosen} was: settled once everything is loaded. */
	private boolean sizeUnsaid;

	private int[] bounds = {0, 0, 0, 0};
	/** The parts a click in the HUD editor switches, as drawn this frame. */
	private final HudParts parts = new HudParts();
	private final Eased shownScale = new Eased();
	private int lastGuiWidth = 854;
	private int lastGuiHeight = 480;

	protected HudPanelFeature(String id, String name, String description, boolean enabledByDefault, Anchor anchor, boolean fromBottom, float defaultX, float defaultY) {
		super(id, name, description, enabledByDefault);
		this.hudName = name;
		x = add(new FloatSetting("x", Component.literal("Place across"), defaultX, -4000f, 4000f, 0), "Panel");
		y = add(new FloatSetting("y", Component.literal("Place down"), defaultY, -4000f, 8000f, 0), "Panel");
		anchorX = add(new FloatSetting("anchor_x", Component.literal("Placed from across"), anchor.ordinal(), START, END, 0), "Panel");
		anchorY = add(new FloatSetting("anchor_y", Component.literal("Placed from down"), fromBottom ? END : START, START, END, 0), "Panel");
		look.followAccent(accent, () -> ModFeatures.MENU.hudAccent());
		look.follow(scale, () -> ModFeatures.MENU.hudSize());
		look.follow(panelStyle, () -> PanelStyle.Own.FOLLOW);
		look.follow(glow, () -> ModFeatures.MENU.hudGlow());
		look.follow(glowSoft, () -> ModFeatures.MENU.hudGlowSoft(), () -> ModFeatures.MENU.hudGlow());
		look.follow(panelTheme, () -> PanelTheme.HUD);
		look.follow(seeThrough, () -> ModFeatures.MENU.hudSeeThrough());
		look.follow(panelDepth, () -> PanelDepth.MENU);
		glowSoft.visibleWhen(() -> false);
		x.visibleWhen(() -> false);
		y.visibleWhen(() -> false);
		anchorX.visibleWhen(() -> false);
		anchorY.visibleWhen(() -> false);
		seeThrough.visibleWhen(this::hasBackground);
		// the glow surrounds the panel, so there is none without a background
		glow.visibleWhen(this::hasBackground);
	}

	/**
	 * Gives the panel another default place on screens of a size, for a panel whose usual one covers the hotbar or leaves the screen there. It holds
	 * as long as nobody moved the panel; a place the player chose is the same on every screen.
	 *
	 * @param fromBottom whether the place is measured from the bottom of the screen
	 */
	public final void defaultPlaceOn(ScreenRoom room, Anchor anchor, boolean fromBottom, float placeX, float placeY) {
		defaultPlaceOn(room, anchor, fromBottom, placeX, placeY, 0f);
	}

	/**
	 * The same with another default size on such a screen. The size holds as long as nobody set one, for this panel or for all; the place as long as
	 * nobody moved the panel.
	 */
	public final void defaultPlaceOn(ScreenRoom room, Anchor anchor, boolean fromBottom, float placeX, float placeY, float size) {
		Place place = new Place(anchor.ordinal(), fromBottom ? END : START, placeX, placeY, size);
		if (size > 0f && sizeChosen == null) {
			offerSmallSize();
		}
		switch (room) {
			case MEDIUM -> mediumPlace = place;
			case SMALL -> smallPlace = place;
			case LARGE -> throw new IllegalArgumentException("the place on a large screen is the panel's own");
		}
	}

	private void offerSmallSize() {
		sizeChosen = add(new BooleanSetting("size_chosen", Component.literal("Size chosen"), false), "Panel");
		sizeChosen.visibleWhen(() -> false);
		sizeChosen.hideFromRecent();
		// with the theme a size was set if one was set for all panels
		look.follow(sizeChosen, () -> !isUsual(ModFeatures.MENU.hudSize()), () -> !sizeUnsaid);
		look.whenSettled(this::settleSize);
		scale.whenSet(() -> {
			if (!PanelLook.isLoading()) {
				sizeChosen.setQuietly(true);
			}
			look.edited();
		});
		scale.setDescription(() -> ownSize() > 0f ? Math.round(ownSize() * 100f) + "% on this screen until you set it" : null);
	}

	/** Adds a place and size one of the mod's presets gives the panel: whoever has exactly these did not choose them. */
	public final void presetPlace(float across, float down, float placeX, float placeY, float size) {
		presetPlaces.add(new Place(Math.round(across), Math.round(down), placeX, placeY, size));
	}

	/** @return the preset's place the panel has, or null */
	private Place placeOfPreset() {
		for (int i = 0; i < presetPlaces.size(); i++) {
			Place place = presetPlaces.get(i);
			if (x.get() == place.x() && y.get() == place.y() && Math.round(anchorX.get()) == place.across() && Math.round(anchorY.get()) == place.down()) {
				return place;
			}
		}
		return null;
	}

	/** @return the default of the screen's size, place and size, or null on a large screen and for a panel without one */
	private Place screenPlace() {
		if (mediumPlace == null && smallPlace == null) {
			return null;
		}
		return switch (ScreenRoom.of(lastGuiWidth, lastGuiHeight)) {
			case LARGE -> null;
			case MEDIUM -> mediumPlace;
			case SMALL -> smallPlace;
		};
	}

	/** @return the default place of the screen's size, or null where the settings hold: on a large screen, and once the player moved the panel */
	private Place ownPlace() {
		Place place = screenPlace();
		boolean unmoved = place != null && (x.isDefault() && y.isDefault() && anchorX.isDefault() && anchorY.isDefault() || placeOfPreset() != null);
		return unmoved ? place : null;
	}

	/** @return the default size of the screen's size, or 0 where the settings hold: on a large screen, and once the player set a size, here or for all panels */
	private float ownSize() {
		Place place = screenPlace();
		if (place == null || place.size() <= 0f || sizeChosen.get()) {
			return 0f;
		}
		return isUsual(scale.get()) || !look.themed() && isPresetSize() ? place.size() : 0f;
	}

	private boolean isPresetSize() {
		for (int i = 0; i < presetPlaces.size(); i++) {
			if (presetPlaces.get(i).size() == scale.get()) {
				return true;
			}
		}
		return false;
	}

	/** @return whether a size is the usual one, as it is shown: the shipped HUD theme's is a hair under 100 % */
	private static boolean isUsual(float size) {
		return Math.round(size * 100f) == 100;
	}

	/**
	 * Once everything is loaded, for a size without the word on who set it: a preset's is nobody's while the panel is at the preset's place, the usual
	 * one while it is the usual one for all panels too; any other was the player's choice.
	 */
	private void settleSize() {
		if (!sizeUnsaid) {
			return;
		}
		sizeUnsaid = false;
		boolean usualForAll = isUsual(ModFeatures.MENU.hudSize());
		Place preset = placeOfPreset();
		boolean untouched = look.themed() ? usualForAll : isUsual(scale.get()) && usualForAll || preset != null && preset.size() == scale.get();
		sizeChosen.setQuietly(!untouched);
	}

	/** Before the player's change to the place: it goes on from where the panel is seen, so that place becomes the settings'. */
	private void takeOwnPlace() {
		Place place = ownPlace();
		if (place != null) {
			anchorX.set((float) place.across());
			anchorY.set((float) place.down());
			x.set(place.x());
			y.set(place.y());
		}
	}

	private float placeX() {
		Place place = ownPlace();
		return place == null ? x.get() : place.x();
	}

	private float placeY() {
		Place place = ownPlace();
		return place == null ? y.get() : place.y();
	}

	/** The screen the panel is placed on, in GUI pixels. */
	final void onScreen(int guiWidth, int guiHeight) {
		lastGuiWidth = guiWidth;
		lastGuiHeight = guiHeight;
	}

	protected abstract int panelWidth();

	protected abstract int panelHeight();

	/** Draws the panel content with its top-left corner at 0, 0, in panel pixels. */
	protected abstract void drawPanel(Ui ui, GuiGraphicsExtractor graphics, Minecraft client);

	/** Called every frame before the size is queried, so panels with changing content can gather it once. */
	protected void prepare(Minecraft client) {
	}

	/**
	 * @return a factor applied to the size the player set: 1 for every panel, since a panel's size is the player's alone, whatever it covers or
	 *         reaches past. Only the player list, an overlay that shows while its key is held, has its own.
	 */
	protected float fit(int width, int height, int guiWidth, int guiHeight, float scale) {
		return 1f;
	}

	/**
	 * @return 0, or for a panel of variable width the width it is anchored for: on the right half of the screen the panel then keeps its right edge
	 *         in place and grows to the left, so it stays attached to the nearer edge
	 */
	protected float edgeWidth() {
		return 0f;
	}

	/** Width setting of SkyBlock cards that offer one; null for other panels. */
	private FloatSetting cardWidthSetting;
	private FloatSetting cardHeightSetting;

	/** Adds width and line spacing settings to a SkyBlock card; all cards start at the same width so they line up. */
	protected final void offerCardSize() {
		// a factor of the shared card width (1 = 200), like the height, so it reads 1, 0.8 or 1.2 instead of a pixel count such as 204
		cardWidthSetting = add(new FloatSetting("card_width_factor", Component.literal("Width"), 1f, 0.75f, 1.8f, 2).percent(), "Panel");
		cardHeightSetting = add(new FloatSetting("card_height", Component.literal("Line spacing"), 1f, 0.8f, 1.8f, 2), "Panel");
		spacingRow = add(PanelLook.spacingRow("card_height_row", cardHeightSetting, 0.8f, 1.8f), "Panel");
		look.follow(cardWidthSetting, () -> ModFeatures.MENU.hudWidthMode() == WidthMode.AUTO ? 1f : ModFeatures.MENU.hudWidth());
		look.follow(cardHeightSetting, () -> ModFeatures.MENU.hudLineSpacing());
	}

	private EnumSetting<PanelLook.Spacing> spacingRow;

	/** A panel's width: fitted to its content, or as wide as the player set it. */
	public enum WidthMode {
		CUSTOM("Custom"),
		AUTO("Auto");

		private final Component displayName;

		WidthMode(String displayName) {
			this.displayName = Component.literal(displayName);
		}

		public Component displayName() {
			return displayName;
		}
	}

	private EnumSetting<WidthMode> widthMode;
	private FloatSetting customWidth;
	/** The narrowest the panel can be with its content still fitting, and its width with Auto, both in panel pixels, as last laid out. */
	private int minimumWidth = 60;
	private int autoWidth = 120;

	/** Gives the panel a width setting (Auto or Custom with a slider), also set by dragging its edges in the HUD editor. */
	protected final void offerWidth(int defaultWidth) {
		widthMode = add(new EnumSetting<>("width_mode", Component.literal("Width"), WidthMode.AUTO, WidthMode::displayName,
			EnumSetting.Style.SEGMENTED), "Panel");
		customWidth = add(new FloatSetting("width", Component.literal("Custom width"), defaultWidth, 60f, 1000f, 0), "Panel");
		customWidth.under(widthMode, () -> widthMode.get() == WidthMode.CUSTOM);
		autoWidth = defaultWidth;
		look.follow(widthMode, () -> ModFeatures.MENU.hudWidthMode());
		look.follow(customWidth, () -> Mth.clamp((float) Math.round(defaultWidth * ModFeatures.MENU.hudWidth()), customWidth.min(), customWidth.max()),
			() -> ModFeatures.MENU.hudWidthMode() == WidthMode.CUSTOM);
	}

	/** Tells the panel its narrowest width with the content still fitting, and its width with Auto, in panel pixels. */
	protected final void widthLimits(int minimum, int auto) {
		minimumWidth = Math.max(1, minimum);
		autoWidth = Math.max(minimumWidth, auto);
	}

	/** @return whether the player set a width of their own */
	protected final boolean customWidth() {
		return widthMode != null && widthMode.get() == WidthMode.CUSTOM;
	}

	/** @return the width the panel is drawn at: the player's, but never narrower than the content allows, or the given automatic width */
	protected final int widthOr(int auto) {
		return customWidth() ? Math.max(minimumWidth, Math.round(customWidth.get())) : auto;
	}

	@Override
	public boolean hudResizableWidth() {
		return widthMode != null || cardWidthSetting != null;
	}

	/** The edge that stays in place while the other one is dragged, in GUI pixels. */
	private float fixedEdge;

	@Override
	public void hudWidthStart(boolean right) {
		fixedEdge = right ? bounds[0] : bounds[0] + bounds[2];
	}

	@Override
	public String hudDragWidth(boolean right, float mouseX, boolean free) {
		float s = Math.max(0.01f, drawnScale);
		float wanted = Math.abs(mouseX - fixedEdge) / s;
		// the hotbar's width, and half of it, are useful widths to line up with
		float[] bar = new float[4];
		HudStack.hotbar(lastGuiWidth, lastGuiHeight, bar);
		float hotbar = bar[2] / s;
		if (cardWidthSetting != null) {
			if (!free) {
				wanted = WidthSnap.snap(wanted, WidthSnap.REACH / s, SKYBLOCK_WIDTH, hotbar);
			}
			float factor = Mth.clamp(wanted / SKYBLOCK_WIDTH, cardWidthSetting.min(), cardWidthSetting.max());
			cardWidthSetting.set(Math.round(factor * 100f) / 100f);
			// a panel wider than the width set (its rows need more in the Minecraft font) keeps its other edge too
			keepEdge(right, Math.max(cardWidth(), panelWidth()) * s);
			return WidthSnap.label(cardWidth());
		}
		if (!free) {
			wanted = WidthSnap.snap(wanted, WidthSnap.REACH / s, autoWidth, hotbar, hotbar / 2f);
		}
		wanted = Math.max(minimumWidth, wanted);
		if (!free && Math.abs(wanted - autoWidth) < 0.5f) {
			// snapped onto the automatic width: Auto again
			widthMode.set(WidthMode.AUTO);
			keepEdge(right, autoWidth * s);
			return "Auto";
		}
		widthMode.set(WidthMode.CUSTOM);
		customWidth.set(Mth.clamp((float) Math.round(wanted), customWidth.min(), customWidth.max()));
		keepEdge(right, widthOr(autoWidth) * s);
		return WidthSnap.label(widthOr(autoWidth));
	}

	/** Places the panel so the edge that is not dragged stays where it was, whichever screen edge the panel is placed from. */
	private void keepEdge(boolean right, float drawnWidth) {
		takeOwnPlace();
		float left = right ? fixedEdge : fixedEdge - drawnWidth;
		float value = switch (across()) {
			case START -> left;
			case END -> lastGuiWidth - left - drawnWidth;
			default -> left + drawnWidth / 2f - lastGuiWidth / 2f;
		};
		x.set(Mth.clamp(value, x.min(), x.max()));
	}

	@Override
	public void hudResetWidth(boolean right) {
		if (cardWidthSetting != null) {
			cardWidthSetting.reset();
		}
		if (widthMode != null) {
			widthMode.reset();
			customWidth.reset();
		}
	}

	/** @return the card width in pixels */
	protected int cardWidth() {
		return cardWidthSetting == null ? SKYBLOCK_WIDTH : Math.round(SKYBLOCK_WIDTH * cardWidthSetting.get());
	}

	/** @return the height of a card line: the base height adjusted by the line spacing setting */
	protected int line(int base) {
		float spacing = (cardHeightSetting == null ? 1f : cardHeightSetting.get()) * (plain() ? PLAIN_SPACING : 1f);
		return Math.round(base * spacing);
	}

	/** Rows of a Plain panel sit this much closer than on glass: with no surface around them they need less air. */
	private static final float PLAIN_SPACING = 0.9f;

	/** @return whether the panel should be shown right now, when not being edited */
	protected boolean shown(Minecraft client) {
		return true;
	}

	/** The panel whose sample the editor's list asked for, while it is not active here. */
	private static HudPanelFeature previewed;

	/**
	 * @return whether the panel has a sample to show when the editor's list asks for it while it is hidden. Panels that only appear during an activity return
	 *         false: they show in the editor while that activity is going on, and not otherwise.
	 */
	protected boolean inEditorWhenHidden() {
		return true;
	}

	protected int accentArgb() {
		return 0xFF000000 | accent.get();
	}

	/** The size the panel was last drawn at, while it eases to a new one too. */
	private float drawnScale = 1f;

	/** @return the size the panel was last drawn at */
	public float drawnScale() {
		return drawnScale;
	}

	/**
	 * @return for a panel docked to the stack above the hotbar, the bottom edge it sits on in GUI pixels; NaN for a panel placed by its own
	 *         position (all others)
	 */
	protected float dockedBottom(int guiWidth, int guiHeight) {
		return Float.NaN;
	}

	/** @return for a docked panel, the center it is placed on across */
	protected float dockedCenterX(int guiWidth, int guiHeight) {
		return guiWidth / 2f;
	}

	@Override
	public HudParts hudParts() {
		return parts;
	}

	/** Records a part that a click in the HUD editor switches, at a box in panel pixels. */
	protected void part(String name, Toggle setting, float x, float y, float width, float height) {
		if (HudEditScreen.isOpen()) {
			parts.add(name, (BooleanSetting) setting, bounds[0] + x * drawnScale, bounds[1] + y * drawnScale, width * drawnScale, height * drawnScale);
		}
	}

	/** Draws the glass background, like the info bar's. */
	protected void drawGlass(Canvas ui, int width, int height, float radius) {
		lastRadius = radius;
		if (!hasBackground()) {
			return; // no background: content only
		}
		HudStyle.panel((Ui) ui, 0, 0, width, height, radius, HudStyle.opacity() * (1f - seeThrough.get()), glow.get());
	}

	/**
	 * @return whether the HUD editor simulates this panel's activity: the panel then shows with its sample content, whatever the game is doing
	 *         (see {@link HudSimulation})
	 */
	protected boolean simulated() {
		return HudSimulation.simulates(this) || allPanelsSample();
	}

	/** @return whether the editor's All panels shows this panel with its sample, wherever the player is */
	private boolean allPanelsSample() {
		return dev.tim1337.lumio.ui.HudEditPreview.allPanels() && HudEditScreen.isOpen() && inEditorWhenHidden();
	}

	/** @return whether the menu glow is drawn around this panel */
	public boolean glowOn() {
		return glow.get();
	}

	@Override
	public float hudRadius() {
		return lastRadius * shownScale.value();
	}

	/** Draws a stack at a slot: the item, its count and its durability bar. */
	protected void drawStack(GuiGraphicsExtractor graphics, Minecraft client, ItemStack stack, int slotX, int slotY, boolean decorations) {
		drawStack(graphics, client, stack, slotX, slotY, decorations, 0, 0, 0, 0);
	}

	/** Same as above, clipped to the given box. */
	protected void drawStack(GuiGraphicsExtractor graphics, Minecraft client, ItemStack stack, int slotX, int slotY, boolean decorations, int boxX, int boxY, int boxWidth, int boxHeight) {
		if (stack.isEmpty()) {
			return;
		}
		boolean clipped = boxWidth > 0;
		if (clipped) {
			graphics.enableScissor(boxX, boxY, boxX + boxWidth, boxY + boxHeight);
		}
		graphics.item(stack, slotX, slotY);
		if (decorations) {
			graphics.itemDecorations(client.font, stack, slotX, slotY);
		}
		if (clipped) {
			graphics.disableScissor();
		}
	}

	/**
	 * @return the left edge of the panel at a drawn width: only what the player set decides, from the anchor it is placed at. What else is there and
	 *         where the screen ends never move it.
	 */
	final float placedLeft(float drawnWidth, float s, int guiWidth) {
		float offset = placeX();
		if (across() == START && edgeWidth() > 0f && offset + edgeWidth() * s / 2f > guiWidth / 2f) {
			return offset + edgeWidth() * s - drawnWidth;
		}
		return HudAnchors.start(across(), offset, drawnWidth, guiWidth);
	}

	/** @return the top edge of the panel at a drawn height, as {@link #placedLeft} */
	final float placedTop(float drawnHeight, int guiHeight) {
		return HudAnchors.start(down(), placeY(), drawnHeight, guiHeight);
	}

	/** Shared with the tick that feeds the panel: when that fails, the panel is gone too. */
	private final FeatureGuard guard = FeatureGuard.of(id());
	private final DrawBalance before = new DrawBalance();
	private boolean drawFailed;

	/** @return whether the panel failed and is off until the game is started again; its setting stays as the player has it */
	public final boolean failed() {
		return drawFailed || guard.off();
	}

	/** Draws the panel, on the HUD or over a menu; one that fails is off for the session, and the rest of the frame is drawn as without it. */
	public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		if (!isEnabled()) {
			return;
		}
		if (failed()) {
			gone();
			return;
		}
		before.save(graphics);
		try {
			renderPanel(graphics, deltaTracker);
		} catch (RuntimeException e) {
			before.restore(graphics);
			drawFailed = guard.drawFailed(e);
			gone();
		}
	}

	/** Not there: it takes no place and no click either. */
	private void gone() {
		hiddenNow = true;
		if (bounds[2] != 0) {
			bounds = new int[]{bounds[0], bounds[1], 0, 0};
		}
	}

	private void renderPanel(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) {
			return;
		}
		// one used in menus is drawn above the screen's dim and blur instead, while a screen is open
		if (ScreenLift.waitsForScreen(client, usedInMenus())) {
			return;
		}
		long now = System.nanoTime();
		// shown in the preview beside its page: moving on here too would pull its animations two ways in a frame, and the window covers this place anyway
		if (now - previewDrawnAt < PREVIEW_HOLD_NANOS) {
			return;
		}
		frameSeconds = lastFrameNanos == 0L ? 0f : Math.min(MOST_STEP_SECONDS, (now - lastFrameNanos) / 1_000_000_000f);
		lastFrameNanos = now;
		prepare(client);
		boolean editing = HudEditScreen.isOpen();
		// the editor shows what would show now; while an activity is simulated there, the panels of the activity show and the others are hidden
		boolean asked = editing && (previewed == this || allPanelsSample());
		boolean hidden = editing && HudSimulation.active() ? !HudSimulation.shows(this) || !simulated() && !asked && !shown(client)
			: !asked && !shown(client);
		if (hidden || !editing && ScreenTitles.titleShown() && ScreenTitles.over(bounds[0], bounds[1], bounds[2], bounds[3], graphics.guiWidth())) {
			hiddenNow = true;
			return;
		}
		hiddenNow = false;
		// Give every panel its own stratum. The game places each new GUI element above the highest element it overlaps, which it finds by scanning
		// every element of the stratum: with the whole HUD in one stratum that was a third of the HUD's cost. Panels do not overlap each other, so
		// separate strata change nothing visible.
		graphics.nextStratum();
		int w = panelWidth();
		int h = panelHeight();
		int guiWidth = graphics.guiWidth();
		int guiHeight = graphics.guiHeight();
		onScreen(guiWidth, guiHeight);
		float eased = shownScale.follow(hudScale());
		float s = eased * fit(w, h, guiWidth, guiHeight, eased);
		float left = placedLeft(w * s, s, guiWidth);
		float top = placedTop(h * s, guiHeight);
		float dockBottom = dockedBottom(guiWidth, guiHeight);
		if (!Float.isNaN(dockBottom)) {
			// docked to the stack above the hotbar: centered on it, offset across by the place setting
			left = dockedCenterX(guiWidth, guiHeight) + x.get() - w * s / 2f;
			top = dockBottom - h * s;
		}
		bounds = new int[]{Math.round(left), Math.round(top), Math.round(w * s), Math.round(h * s)};
		// behind a menu with slots: dimmed, as it is, or not at all, as the HUD's setting and the panel's own say
		HudInMenus.Look menuLook = editing ? HudInMenus.Look.NORMAL : menuLook(client);
		float menuOpacity = menuLook == HudInMenus.Look.NORMAL && HudMenuCover.window() == null ? 1f
			: HudInMenus.opacity(menuLook, ModFeatures.MENU.hudMenuDim(), HudMenuCover.covered(bounds));
		if (menuWatch && HudMenuCover.window() != null && !editing) {
			(menuOpacity <= 0f ? MENU_HIDDEN : menuOpacity < HudInMenus.opacity(menuLook, ModFeatures.MENU.hudMenuDim(), 0f) ? MENU_FADED : MENU_SHOWN).add(id());
		}
		if (menuOpacity <= 0f) {
			gone();
			return;
		}
		drawnScale = s;
		parts.clear();

		Ui.setZoom(s);
		// the panel's own look while it is drawn (colors are taken from it for the whole panel)
		enterLook();
		Ui ui = new Ui(graphics, client.font, HudStyle.palette(), accentArgb(), 0f, false);
		float alphaBefore = Ui.alpha();
		float menuShade = HudInMenus.shade(menuLook, ModFeatures.MENU.hudMenuDim());
		// under the open chat: dimmed while it is open, never hidden
		float chatKept = editing ? 1f : underChat.step(HudUnderChat.under(bounds, ModFeatures.CHAT == null ? null : ModFeatures.CHAT.openPanel()), ModFeatures.MENU.animations(), System.nanoTime());
		var pose = graphics.pose();
		pose.pushMatrix();
		try {
			pose.translate(left, top);
			Ui.setAlpha(alphaBefore * menuOpacity * chatKept);
			pose.scale(s, s);
			boolean plainNow = plain();
			boolean screenUp = plainNow && !editing && client.gui.screen() != null;
			if (plainNow) {
				// over a menu a lifted panel is faded while the mouse is elsewhere: there is no glass to dim
				Ui.setAlpha(Ui.alpha() * (screenUp && usedInMenusNow() ? Mth.lerp(lift, PLAIN_DIMMED, 1f) : 1f));
				PlainVeil.begin(graphics, this, PlainVeil.strength(this, bounds, ModFeatures.MENU.hudPlainBacking()), Ui.alpha());
			}
			float clear = screenUp ? plainHover(client) : 0f;
			if (screenUp) {
				// a panel without a body shows where it is while a screen is open: a thin faint outline with a very light fill
				ui.rounded(-BOUNDS_PAD, -BOUNDS_PAD, w + 2 * BOUNDS_PAD, h + 2 * BOUNDS_PAD, BOUNDS_RADIUS, Ui.withOpacity(0xFFFFFFFF, Mth.lerp(clear, 0.03f, 0.07f)));
			}
			drawPanel(ui, graphics, client);
			PlainVeil.end();
			if (screenUp) {
				ui.ring(-BOUNDS_PAD, -BOUNDS_PAD, w + 2 * BOUNDS_PAD, h + 2 * BOUNDS_PAD, BOUNDS_RADIUS, 1, Ui.withOpacity(0xFFFFFFFF, Mth.lerp(clear, 0.2f, 0.7f)));
			}
			if (plainNow) {
				// no dark box over a panel without a body: fainter instead
				menuShade = 0f;
			}
			if (menuShade > 0f) {
				// darker too, not only fainter: a shade over the panel's box
				Ui.setAlpha(alphaBefore);
				ui.rounded(0, 0, w, h, MENU_SHADE_RADIUS, Ui.withOpacity(0xFF000000, menuShade));
			}
			if (chatKept < 1f && !plainNow) {
				Ui.setAlpha(alphaBefore);
				ui.rounded(0, 0, w, h, MENU_SHADE_RADIUS, Ui.withOpacity(0xFF000000, HudUnderChat.shade(chatKept)));
			}
		} finally {
			// always restore the render state, so an exception in here cannot break the rest of the screen
			PlainVeil.end();
			Ui.setAlpha(alphaBefore);
			pose.popMatrix();
			Ui.setZoom(1f);
			leaveLook();
		}
	}

	/** How far the bounds of a Plain panel are shown and clicked past its box, their corners, and how faint a lifted one is without the mouse. */
	public static final int BOUNDS_PAD = 3;
	private static final float BOUNDS_RADIUS = 5f;
	private static final float PLAIN_DIMMED = 0.5f;

	/** @return 1 while the mouse is over the panel's bounds (with their few pixels more), else 0; for a lifted panel its fade */
	private float plainHover(Minecraft client) {
		if (usedInMenusNow()) {
			return lift;
		}
		double mouseX = client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / Math.max(1, client.getWindow().getScreenWidth());
		double mouseY = client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / Math.max(1, client.getWindow().getScreenHeight());
		return mouseX >= bounds[0] - BOUNDS_PAD && mouseY >= bounds[1] - BOUNDS_PAD && mouseX < bounds[0] + bounds[2] + BOUNDS_PAD
			&& mouseY < bounds[1] + bounds[3] + BOUNDS_PAD ? 1f : 0f;
	}

	/** The corners of the shade over a dimmed panel. */
	private static final float MENU_SHADE_RADIUS = 6f;
	/** How far the panel is dimmed under the open chat. */
	private final HudUnderChat.Fade underChat = new HudUnderChat.Fade();
	/** For the tests, while they watch: the panels drawn behind a menu as set, those faded more because they lie partly under it, and those not drawn. */
	public static volatile boolean menuWatch;
	public static final java.util.Set<String> MENU_SHOWN = new java.util.TreeSet<>();
	public static final java.util.Set<String> MENU_FADED = new java.util.TreeSet<>();
	public static final java.util.Set<String> MENU_HIDDEN = new java.util.TreeSet<>();

	/**
	 * @return whether the panel is meant to be used while an inventory is open (a profit panel with its clicks): it stays as it is there,
	 *         whatever the HUD's setting says
	 */
	protected boolean usedInMenus() {
		return false;
	}

	/** Over a screen: how whole the panel is (1 while the mouse is over it, 0 dimmed), and when that was last stepped ({@link ScreenLift}). */
	float lift;
	long liftedAt;

	/** @return whether the panel is used in menus now: drawn above a screen's dim and blur ({@link ScreenLift}) */
	final boolean usedInMenusNow() {
		return isEnabled() && usedInMenus();
	}

	private HudInMenus.Look menuLook(Minecraft client) {
		boolean menuOpen = HudMenuCover.read(client.gui.screen());
		return HudInMenus.look(ModFeatures.MENU.hudInMenus(), inMenus.get(), menuOpen, usedInMenus());
	}

	/** Everything drawn from here on has this panel's own look: its theme, depth, glow and transparency, and never the menu's, also outside of the HUD pass. */
	public final void enterLook() {
		// its own theme, else the HUD's; set to Glass while the HUD theme is Plain, the glass theme set before Plain
		HudStyle.setPanelTheme(panelTheme.get().theme() != null || ModFeatures.MENU == null ? panelTheme.get().theme() : ModFeatures.MENU.hudThemeFor(plain()));
		HudStyle.setPanelDepth(panelDepth.get().depth());
		HudStyle.setPanelGlow(glowSoft.get() ? PanelLook.SOFT_GLOW : 1f);
		HudStyle.setPanelSurface(glow.get(), seeThrough.get());
		HudStyle.setPanelPlain(plain());
	}

	public static void leaveLook() {
		HudStyle.setPanelTheme(null);
		HudStyle.setPanelDepth(null);
		HudStyle.setPanelGlow(1f);
		HudStyle.setPanelSurface(null, 0f);
		HudStyle.setPanelPlain(false);
	}

	// ------------------------------------------------------------------------------------------------ the panel's look

	private ActionRowSetting lookRow;
	/** The group the Look row stands in. */
	private String lookGroup = PanelLook.ROW_GROUP;

	/** Puts the Look row at the end of one of the panel's own groups. */
	protected final void lookIn(String group) {
		lookGroup = group;
	}
	private SettingsView lookView;
	/** The settings the Look sheet holds, which leave the panel's page. */
	private List<Setting<?>> lookSettings;

	/** @return the one row a panel's page has for its look */
	private ActionRowSetting lookRow() {
		if (lookRow == null) {
			lookRow = look.row(() -> MacScreen.openSubPage(lookView()));
			lookRow.setSection(lookGroup);
		}
		return lookRow;
	}

	private List<Setting<?>> lookSettings() {
		if (lookSettings == null) {
			List<Setting<?>> list = new ArrayList<>(List.of(lookMode, panelStyle, panelTheme, accent, seeThrough, glowRow, glow, glowSoft, panelDepth, scale, inMenus));
			if (cardWidthSetting != null) {
				list.addAll(List.of(cardWidthSetting, cardHeightSetting, spacingRow));
			}
			if (widthMode != null) {
				list.addAll(List.of(widthMode, customWidth));
			}
			if (header.title() != null) {
				list.addAll(List.of(header.title(), header.status()));
			}
			lookSettings = list;
		}
		return lookSettings;
	}

	/** The panel's look in one sheet. */
	private SettingsView lookView() {
		if (lookView == null) {
			List<SettingsView.Group> groups = new ArrayList<>();
			groups.add(new SettingsView.Group("Theme", List.of(panelStyle, panelTheme, accent, seeThrough)));
			groups.add(new SettingsView.Group("Glow and depth", List.of(glowRow, panelDepth)));
			List<Setting<?>> size = new ArrayList<>(List.of(scale));
			if (cardWidthSetting != null) {
				size.addAll(List.of(cardWidthSetting, spacingRow));
			}
			if (widthMode != null) {
				size.addAll(List.of(widthMode, customWidth));
			}
			groups.add(new SettingsView.Group("Size and text", size));
			if (header.title() != null) {
				groups.add(new SettingsView.Group("Header", List.of(header.title(), header.status())));
			}
			groups.add(new SettingsView.Group("HUD in menus", List.of(inMenus)));
			ButtonSetting copy = new ButtonSetting("copy_look", Component.literal("Copy this look to the other panels"), Component.literal("Copy"), false, () -> {
				copyStyleToOthers();
				FeatureManager.saveSoon();
			});
			groups.add(new SettingsView.Group("Other panels", List.of(copy)));
			lookView = look.sheet(id(), groups);
			copy.disabledWhen(() -> false);
		}
		return lookView;
	}

	/** The Look row is made for the page, and goes by a key in its outline like the settings. */
	@Override
	public Setting<?> settingOf(String key) {
		return key.equals("look_row") ? lookRow() : super.settingOf(key);
	}

	/** The panel itself, live, in the middle of the preview beside its page. */
	@Override
	public PagePreview preview() {
		return outline() == null ? null : panelPreview;
	}

	private final PagePreview panelPreview = new PagePreview() {
		@Override
		public void draw(Ui ui, int x, int y, int width, int height) {
			WorldBackdrop.draw(ui, x, y, width, height, Radius.LG);
			drawFitted(ui, x, y, width, height);
		}

		@Override
		public boolean tall() {
			return true;
		}

		@Override
		public String note() {
			return look.themed() ? "Panel follows the HUD theme" : "Custom look on this panel only";
		}
	};

	/** The room a panel keeps from the edges of its preview. */
	private static final int PREVIEW_MARGIN = 14;

	private static final long PREVIEW_HOLD_NANOS = 200_000_000L;
	private long previewDrawnAt = -PREVIEW_HOLD_NANOS;

	private void drawFitted(Ui menu, int x, int y, int width, int height) {
		Minecraft client = Minecraft.getInstance();
		long now = System.nanoTime();
		frameSeconds = lastFrameNanos == 0L ? 0f : Math.min(MOST_STEP_SECONDS, (now - lastFrameNanos) / 1_000_000_000f);
		lastFrameNanos = now;
		previewDrawnAt = now;
		GuiGraphicsExtractor graphics = menu.graphics;
		float zoom = Ui.zoom();
		enterLook();
		HudSimulation.previewing(this);
		var pose = graphics.pose();
		pose.pushMatrix();
		try {
			prepare(client);
			int w = panelWidth();
			int h = panelHeight();
			if (w <= 0 || h <= 0) {
				return;
			}
			float s = Math.min(hudScale(), Math.min((width - 2f * PREVIEW_MARGIN) / w, (height - 2f * PREVIEW_MARGIN) / h));
			Ui.setZoom(zoom * s);
			Ui ui = new Ui(graphics, client.font, HudStyle.palette(), accentArgb(), 0f, false);
			pose.translate(x + (width - w * s) / 2f, y + (height - h * s) / 2f);
			pose.scale(s, s);
			drawPanel(ui, graphics, client);
		} finally {
			pose.popMatrix();
			Ui.setZoom(zoom);
			HudSimulation.previewing(null);
			leaveLook();
		}
	}

	/** Search leads to the sheet for a value of the look. */
	@Override
	public Feature viewOf(Setting<?> setting) {
		return lookSettings().contains(setting) ? lookView() : super.viewOf(setting);
	}

	@Override
	public void load(JsonObject json) {
		PanelLook.loading(() -> super.load(json));
		if (sizeChosen != null && json.has(scale.key()) && !json.has(sizeChosen.key())) {
			sizeUnsaid = true;
		}
		if (PlainMigration.becomesPlain(json, PlainMigration.PANEL_BACKGROUND, panelStyle.key())) {
			// the Background switch was off: the panel keeps its look as Plain, once
			PanelLook.loading(() -> panelStyle.setQuietly(PanelStyle.Own.PLAIN));
		}
		if (!json.has(lookMode.key())) {
			look.markUndecided();
			if (json.has(glow.key()) && !json.has(glowSoft.key())) {
				// from before the soft glow: it had the strong one
				glowSoft.setQuietly(false);
			}
		}
	}

	@Override
	protected void afterReset() {
		PanelLook.settleAll();
	}

	@Override
	public int changedSettings() {
		return super.changedSettings() - look.changedByTheme();
	}

	// ------------------------------------------------------------------------------------------------ the panel family

	/** The family header: its Title and Status switches and the panel's modes, see {@link PanelHeader}. */
	private final PanelHeader header = new PanelHeader(this);

	/** Gives the panel modes (a rich and a simple look), chosen with picture tiles in its settings card and, in the HUD editor, in its header; their names come from the setting's choices. */
	protected final <E extends Enum<E>> void offerModes(Choice<E> setting) {
		header.offerModes(setting);
	}

	/** Marks a panel that draws no family header, so it has no Title and Status switches; call before {@link #offerHeader}. */
	protected final void withoutHeader() {
		header.none();
	}

	/** @return whether the family header row is there: with any of its parts shown, and always in the HUD editor (hidden parts faded there) */
	protected final boolean headerShown() {
		return header.shown();
	}

	/** @return where a family panel's content starts: under the header, or at the panel's top padding with the header hidden */
	protected final int contentTop() {
		return headerShown() ? PanelKit.CONTENT_TOP : PanelKit.TOP;
	}

	/** Gives the panel the switches of the family header's two parts, which follow the HUD theme. */
	protected final void offerHeader() {
		if (!header.wantsSwitches()) {
			return;
		}
		BooleanSetting title = add(new BooleanSetting("show_header_title", Component.literal("Title"), true), "Header");
		BooleanSetting status = add(new BooleanSetting("show_header_status", Component.literal("Status"), true), "Header");
		look.follow(title, () -> ModFeatures.MENU.hudTitle());
		look.follow(status, () -> ModFeatures.MENU.hudStatus());
		header.switches(title, status);
	}

	@Override
	public List<Setting<?>> shownSettings() {
		if (outline() != null) {
			return super.shownSettings();
		}
		// a panel without an outline: its own rows, and one row for its look
		List<Setting<?>> rows = new ArrayList<>(super.shownSettings());
		rows.removeAll(lookSettings());
		rows.add(lookRow());
		return rows;
	}

	/**
	 * Draws the family header (see {@link PanelKit#header}); on the panel selected in the HUD editor the mode switch takes the place of the value
	 * on the right, and a click on a mode picks it. Never during normal play.
	 */
	protected final void familyHeader(Canvas ui, int width, String icon, int[] tile, String title, String meta, int metaColor, boolean dot) {
		header.draw(ui, width, icon, tile, title, meta, metaColor, dot);
	}

	/** Records one mode of the header's mode switch as a choice a click in the HUD editor picks, at a box in panel pixels. */
	void modePart(String label, EnumSetting<?> setting, int index, float[] box) {
		parts.addChoice(label, setting, index, bounds[0] + box[0] * drawnScale, bounds[1] + box[1] * drawnScale, box[2] * drawnScale, box[3] * drawnScale);
	}

	/** Seconds since the panel was last drawn, at most a tenth of a second, so a slow frame cannot make anything jump. */
	private float frameSeconds;
	private long lastFrameNanos;
	private static final float MOST_STEP_SECONDS = 0.1f;

	/** @return the time step of this frame for the panel's motion, in seconds; 0 with the animations off */
	protected final float frameSeconds() {
		return animated() ? frameSeconds : 0f;
	}

	/** @return whether the panel animates: with "Animations" off in the menu settings everything is instant */
	protected static boolean animated() {
		return ModFeatures.MENU.animations();
	}

	/** Moves a spring toward its target with the panel's time step, or straight there with the animations off. */
	protected final float follow(Spring spring, float target) {
		return animated() ? spring.step(target, frameSeconds) : spring.snap(target);
	}

	// ------------------------------------------------------------------------------------------------ HUD editor

	@Override
	public String hudName() {
		return hudName;
	}

	/** Whether the panel was hidden the last time it should have been drawn; such panels are hidden in the editor too if they only show while active. */
	private boolean hiddenNow;

	@Override
	public boolean hudShown() {
		return isEnabled() && !hiddenNow;
	}

	@Override
	public boolean hudEnabled() {
		return isEnabled();
	}

	@Override
	public boolean hudPreviewable() {
		return inEditorWhenHidden();
	}

	@Override
	public void hudPreview(boolean on) {
		if (on) {
			previewed = this;
		} else if (previewed == this) {
			previewed = null;
		}
	}

	@Override
	public int[] hudBounds() {
		return bounds;
	}

	private int across() {
		Place place = ownPlace();
		return place == null ? Math.round(anchorX.get()) : place.across();
	}

	private int down() {
		Place place = ownPlace();
		return place == null ? Math.round(anchorY.get()) : place.down();
	}

	@Override
	public void hudLimitMove(int[] move) {
		int acrossSign = across() == END ? -1 : 1;
		int downSign = down() == END ? -1 : 1;
		float fromX = placeX();
		float fromY = placeY();
		move[0] = Math.round((Mth.clamp(fromX + acrossSign * move[0], x.min(), x.max()) - fromX) * acrossSign);
		move[1] = Math.round((Mth.clamp(fromY + downSign * move[1], y.min(), y.max()) - fromY) * downSign);
	}

	@Override
	public void hudMove(int dx, int dy) {
		if (dx == 0 && dy == 0) {
			return;
		}
		takeOwnPlace();
		x.set(Mth.clamp(x.get() + (across() == END ? -dx : dx), x.min(), x.max()));
		y.set(Mth.clamp(y.get() + (down() == END ? -dy : dy), y.min(), y.max()));
	}

	/**
	 * Places the panel from the screen anchor nearest to it (a corner, the middle of an edge or the center), without moving it, so it keeps its
	 * place relative to that anchor when the game window or the GUI scale changes.
	 */
	@Override
	public void hudAnchorNearest() {
		takeOwnPlace();
		int[] box = bounds;
		float width = lastGuiWidth;
		float height = lastGuiHeight;
		int nearX = third(box[0] + box[2] / 2f, width);
		int nearY = third(box[1] + box[3] / 2f, height);
		anchorX.set((float) nearX);
		anchorY.set((float) nearY);
		x.set(Mth.clamp(switch (nearX) {
			case START -> (float) box[0];
			case END -> width - box[0] - box[2];
			default -> box[0] + box[2] / 2f - width / 2f;
		}, x.min(), x.max()));
		y.set(Mth.clamp(switch (nearY) {
			case START -> (float) box[1];
			case END -> height - box[1] - box[3];
			default -> box[1] + box[3] / 2f - height / 2f;
		}, y.min(), y.max()));
	}

	/** @return which third of the screen a position falls in: start, middle or end */
	private static int third(float at, float size) {
		return at < size / 3f ? START : at > size * 2f / 3f ? END : MIDDLE;
	}

	@Override
	public float hudScale() {
		float own = ownSize();
		return own > 0f ? own : scale.get();
	}

	@Override
	public void hudSetScale(float value) {
		takeOwnPlace();
		float s = Mth.clamp(value, scale.min(), scale.max());
		// keep the top-left corner in place, so only the dragged corner moves
		scale.set(s);
		// keep the top-left corner in place, also when the panel is placed from the right, the bottom or the center
		if (across() == END) {
			x.set(Mth.clamp(lastGuiWidth - bounds[0] - panelWidth() * s, x.min(), x.max()));
		} else if (across() == MIDDLE) {
			x.set(Mth.clamp(bounds[0] + panelWidth() * s / 2f - lastGuiWidth / 2f, x.min(), x.max()));
		}
		if (down() == END) {
			y.set(Mth.clamp(lastGuiHeight - bounds[1] - panelHeight() * s, y.min(), y.max()));
		} else if (down() == MIDDLE) {
			y.set(Mth.clamp(bounds[1] + panelHeight() * s / 2f - lastGuiHeight / 2f, y.min(), y.max()));
		}
	}

	/** The place is kept from the edge or the middle the panel is anchored at, so only the size changes: never rounded through the last drawn box. */
	@Override
	public void hudSetScaleAnchored(float value) {
		scale.set(Mth.clamp(value, scale.min(), scale.max()));
	}

	@Override
	public float hudAnchorX(int[] box) {
		return across() == MIDDLE ? box[0] + box[2] / 2f : box[0];
	}

	@Override
	public float hudScaleAt(int mouseX, int mouseY) {
		float baseWidth = panelWidth();
		return across() == MIDDLE ? (mouseX - (bounds[0] + bounds[2] / 2f)) * 2f / baseWidth : (mouseX - bounds[0]) / baseWidth;
	}

	@Override
	public void hudResetPosition() {
		x.reset();
		y.reset();
		anchorX.reset();
		anchorY.reset();
	}

	@Override
	public void hudReset() {
		hudResetPosition();
		scale.reset();
		if (sizeChosen != null) {
			sizeChosen.reset();
		}
		PanelLook.settleAll();
	}

	@Override
	public boolean copiesStyle() {
		return true;
	}

	/** Gives every other panel this one's background, glow, theme, depth effect and see-through. */
	@Override
	public void copyStyleToOthers() {
		for (Feature feature : FeatureManager.features()) {
			if (feature instanceof HudPanelFeature other && other != this) {
				other.panelStyle.set(panelStyle.get());
				other.glow.set(glow.get());
				other.panelTheme.set(panelTheme.get());
				other.panelDepth.set(panelDepth.get());
				other.seeThrough.set(seeThrough.get());
				other.lookMode.set(lookMode.get());
			} else if (feature != this) {
				feature.takePanelTheme(panelTheme.get());
			}
		}
	}

	/** Takes a theme from what has one but is not a panel. */
	public void takeTheme(PanelTheme theme) {
		panelTheme.set(theme);
	}

	/** Resets the panel's look as the editor card shows it: background, glow, theme, depth effect, see-through and color. */
	@Override
	public void hudResetStyle() {
		panelStyle.reset();
		glow.reset();
		panelTheme.reset();
		panelDepth.reset();
		seeThrough.reset();
		accent.reset();
		lookMode.set(PanelLook.Mode.THEME);
	}
}
