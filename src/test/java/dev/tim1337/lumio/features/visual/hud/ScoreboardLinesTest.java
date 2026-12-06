package dev.tim1337.lumio.features.visual.hud;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lines of a scoreboard read as label and value. */
class ScoreboardLinesTest {
	/** A line can reach the debug switch, which needs the game's registries. */
	@org.junit.jupiter.api.BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	/** An add-on that puts lines of its own around the server's, as SkyBlock's custom scoreboard does. */
	private static final dev.tim1337.lumio.api.ScoreboardProvider ADDS_LINES = new dev.tim1337.lumio.api.ScoreboardProvider() {
		@Override
		public boolean active() {
			return true;
		}

		@Override
		public Component title() {
			return Component.literal("SKYBLOCK");
		}

		@Override
		public java.util.List<Component> lines(java.util.List<Component> sidebar) {
			return java.util.List.of(sidebar.get(0), Component.literal("Mayor: Foxy"), Component.literal("Bank: 1.2M"));
		}

		@Override
		public String settingsHeading() {
			return "Lines on SkyBlock";
		}

		@Override
		public java.util.List<? extends dev.tim1337.lumio.api.setting.AddonSetting<?>> settings() {
			return java.util.List.of();
		}
	};

	@Test
	void theGameLookPassesTheServersLinesThroughUnchanged() {
		java.util.List<Component> sidebar = java.util.List.of(Component.literal("00A7711/13/26 00A78m12A"), Component.empty(),
			Component.literal(" 00A7723E3 00A7bYour Island"), Component.literal("Purse: 00A761,204,553"), Component.literal("00A7ewww.hypixel.net"));
		// the same list, so the same lines, texts, colors and order: nothing of the add-on, with it active or without one
		org.junit.jupiter.api.Assertions.assertSame(sidebar, ScoreboardLines.shownLines(false, ADDS_LINES, sidebar));
		org.junit.jupiter.api.Assertions.assertSame(sidebar, ScoreboardLines.shownLines(false, null, sidebar));
		org.junit.jupiter.api.Assertions.assertSame(sidebar, ScoreboardLines.shownLines(true, null, sidebar));
		// only the Custom look takes the add-on's choice
		assertEquals(3, ScoreboardLines.shownLines(true, ADDS_LINES, sidebar).size());
		assertEquals("Mayor: Foxy", ScoreboardLines.shownLines(true, ADDS_LINES, sidebar).get(1).getString());
	}

	@Test
	void aLabelWithAValueIsSplit() {
		assertEquals(7, ScoreboardLines.valueStart("Purse: 1,204,553"));
		assertEquals(6, ScoreboardLines.valueStart("Bits: 12,400"));
	}

	@Test
	void otherLinesStayWhole() {
		assertEquals(-1, ScoreboardLines.valueStart(" 7:20pm"));
		assertEquals(-1, ScoreboardLines.valueStart("Late Summer 14th"));
		assertEquals(-1, ScoreboardLines.valueStart("Objective: "));
		assertEquals(-1, ScoreboardLines.valueStart(": 12"));
		assertEquals(-1, ScoreboardLines.valueStart(""));
	}

	@Test
	void theValueKeepsTheColorOfItsLabel() {
		assertEquals("§6", ScoreboardLines.lastColor("§6Purse"));
		assertEquals("§6§l", ScoreboardLines.lastColor("§c§6§lPurse"));
		assertEquals("", ScoreboardLines.lastColor("Purse"));
		assertEquals("§r", ScoreboardLines.lastColor("§6Pu§rrse"));
	}

	@Test
	void theValueOfALineWrittenInOnePieceKeepsItsCodes() {
		ScoreboardLines.Split split = ScoreboardLines.split(Component.literal("§fPurse: §61,204,553"));
		assertEquals("§fPurse", split.label().getString());
		assertEquals("§f§61,204,553", split.value().getString());
	}

	@Test
	void aValueInAPartOfItsOwnStartsAfresh() {
		ScoreboardLines.Split split = ScoreboardLines.split(Component.literal("§ePurse: ").append(Component.literal("1,204")));
		assertEquals("1,204", split.value().getString());
	}

	@Test
	void aGainIsNotPartOfTheValue() {
		assertEquals("+5", ScoreboardLines.gainOf("12,480,553 (+5)"));
		assertEquals("", ScoreboardLines.gainOf("12,480,553"));
		assertEquals("+1.2k", ScoreboardLines.gainOf("Bits: 4,200 (+1.2k)"));
		ScoreboardLines.Split split = ScoreboardLines.split(net.minecraft.network.chat.Component.literal("Purse: 12,480,553 (+5)"));
		assertEquals("12,480,553", split.value().getString());
		assertEquals("+5", split.gain());
	}

	@Test
	void theShortFormHasOneDecimal() {
		assertEquals("25.9M", ScoreboardLines.shortAmount("25,855,123"));
		assertEquals("8.75K", ScoreboardLines.shortAmount("8,748"));
		assertEquals("1.23B", ScoreboardLines.shortAmount("1,234,567,890"));
		// no trailing ".0"
		assertEquals("2M", ScoreboardLines.shortAmount("2,000,000"));
		assertEquals("1K", ScoreboardLines.shortAmount("1,000"));
		// rounding up past a unit gives the next one, not 1000K
		assertEquals("1M", ScoreboardLines.shortAmount("999,950"));
		assertEquals("100M", ScoreboardLines.shortAmount("100,081,263"));
		assertEquals("-12.5K", ScoreboardLines.shortAmount("-12,480"));
		assertEquals("1.46K", ScoreboardLines.shortAmount("1,456.7"));
		// under 1,000 as it is
		assertEquals("999", ScoreboardLines.shortAmount("999"));
		assertEquals("The End", ScoreboardLines.shortAmount("The End"));
	}

	@Test
	void onlyAmountsAreWrittenShorter() {
		assertEquals("25.9M", ScoreboardLines.shortened("25,855,123"));
		assertEquals("§625.9M §7(+1.23K)", ScoreboardLines.shortened("§625,855,123 §7(+1,234)"));
		assertEquals("12.5M Bits", ScoreboardLines.shortened("12,480,553 Bits"));
		// progress, shares, small numbers, dates, times, ids and levels stay
		assertEquals("1,200/5,000", ScoreboardLines.shortened("1,200/5,000"));
		assertEquals("1,200 / 5,000", ScoreboardLines.shortened("1,200 / 5,000"));
		assertEquals("12,345%", ScoreboardLines.shortened("12,345%"));
		assertEquals("999", ScoreboardLines.shortened("999"));
		assertEquals("01/01/26 m14D", ScoreboardLines.shortened("01/01/26 m14D"));
		assertEquals("12:30pm", ScoreboardLines.shortened("12:30pm"));
		assertEquals("Year 452", ScoreboardLines.shortened("Year 452"));
		assertEquals("mini1,234", ScoreboardLines.shortened("mini1,234"));
		assertEquals("The End", ScoreboardLines.shortened("The End"));
	}

	@Test
	void shorterKeepsEachPartsColor() {
		Component value = Component.literal("25,855,123").withStyle(style -> style.withColor(0xFF55FF));
		Component shorter = ScoreboardLines.shortened(value);
		assertEquals("25.9M", shorter.getString());
		assertEquals(0xFF55FF, shorter.getSiblings().getFirst().getStyle().getColor().getValue());
		// nothing to shorten: no short form at all
		assertEquals(null, ScoreboardLines.shortened(Component.literal("Spring 4th")));
	}

	@Test
	void eachLineIsWrittenShorterOnlyWhenItDoesNotFit() {
		// label 60, value 50, gap 14: 124 in full
		assertEquals(false, ScoreboardLines.writeShorter(60f, 50f, 14f, 124f), "fits exactly: in full");
		assertEquals(false, ScoreboardLines.writeShorter(60f, 50f, 14f, 300f), "a wide board shows the exact value");
		assertEquals(true, ScoreboardLines.writeShorter(60f, 50f, 14f, 123f), "one pixel short: written shorter");
		// another line of the same board that fits stays in full
		assertEquals(false, ScoreboardLines.writeShorter(40f, 30f, 14f, 123f));
	}

	@Test
	void theLocationSymbolAfterWhatShowsNothing() {
		for (String line : new String[]{"\u23E3 Village", " \u23E3 Village", "\u00A77 \u23E3 \u00A7aVillage", "\u200E \u23E3 Village", "\uE100 \u23E3 Village", "\uD83C\uDFAD \u23E3 Village", "\u0444 Village", "\uD83D\uDCCD Village"}) {
			ScoreboardLines.Icon icon = ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal(line));
			assertEquals("pin", icon.name(), line);
			assertEquals("Village", dev.tim1337.lumio.api.experimental.util.TextColors.noColors(icon.rest().getString()), line);
		}
	}

	@Test
	void theLocationSymbolOnlyAtTheStartOfALine() {
		for (String line : new String[]{"Purse: \u23E3 1,000", "Late \u23E3 Summer", "\u0444\u043E\u0442\u043E", "\u2600 Sunny", "Village", "", "   "}) {
			assertEquals(null, ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal(line)), line);
		}
	}

	@Test
	void theSymbolInThePrefixAndTheNameInTheSuffix() {
		var line = net.minecraft.network.chat.Component.empty().append(net.minecraft.network.chat.Component.literal(" \u00A77\u200B\u23E3\uFE0F ")).append(net.minecraft.network.chat.Component.literal("\u00A7r")).append(net.minecraft.network.chat.Component.literal("\u00A75Void Sepulture"));
		ScoreboardLines.Icon icon = ScoreboardLines.locationIcon(line);
		assertEquals("pin", icon.name());
		assertEquals(0xAA00AA, icon.rgb());
		assertEquals("Void Sepulture", dev.tim1337.lumio.api.experimental.util.TextColors.noColors(icon.rest().getString()));
	}

	@Test
	void colorCodesBetweenThemAndExtraFillers() {
		var line = net.minecraft.network.chat.Component.literal("\u200E\uD83C\uDFAD \u00A7f\u2003\u00A77\u23E3\u00A7r \u200D\u00A7dVoid Sepulture");
		ScoreboardLines.Icon icon = ScoreboardLines.locationIcon(line);
		assertEquals("pin", icon.name());
		assertEquals("Void Sepulture", dev.tim1337.lumio.api.experimental.util.TextColors.noColors(icon.rest().getString()));
	}

	@Test
	void theNameStaysAsSent() {
		var line = net.minecraft.network.chat.Component.literal("\u00A77\u23E3 \u00A7bThe Mist  (x2)");
		ScoreboardLines.Icon icon = ScoreboardLines.locationIcon(line);
		assertEquals("\u00A7bThe Mist  (x2)", icon.rest().getString().replace("\u00A77", ""));
	}

	@Test
	void thePinHasTheColorOfTheAreasName() {
		assertEquals(0x55FFFF, ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal("\u00A77\u23E3 \u00A7bHub")).rgb());
		assertEquals(0x55FFFF, ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal("\u23E3 Hub").withStyle(net.minecraft.ChatFormatting.AQUA)).rgb());
		assertEquals(-1, ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal("\u23E3 Hub")).rgb());
	}

	@Test
	void aLeadingSymbolIsTheLinesIcon() {
		ScoreboardLines.Icon area = ScoreboardLines.icon(net.minecraft.network.chat.Component.literal(" \u23E3 The End"));
		assertEquals("pin", area.name());
		assertEquals("The End", area.rest().getString());
		ScoreboardLines.Icon colored = ScoreboardLines.icon(net.minecraft.network.chat.Component.literal("\u00A77 \u23E3 \u00A7bThe End"));
		assertEquals("pin", colored.name());
		assertEquals("\u00A7bThe End".length(), colored.rest().getString().length());
		assertEquals(null, ScoreboardLines.icon(net.minecraft.network.chat.Component.literal("Late Summer 14th")));
		assertEquals("pin", ScoreboardLines.iconName(0x1F4CD));
	}

	private static final java.util.function.Predicate<String> NOTHING_KNOWN = name -> false;

	private static ScoreboardLines.LocationFound found(String line, String area) {
		return ScoreboardLines.findLocation(line, java.util.List.of(area), NOTHING_KNOWN);
	}

	private static String rest(net.minecraft.network.chat.Component line, String area) {
		return ScoreboardLines.locationIcon(line, java.util.List.of(area), NOTHING_KNOWN).rest().getString().replaceAll("§.", "");
	}

	@Test
	void theAreaNameTellsTheLineWhateverStandsBeforeIt() {
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found("⏣ Your Island", "Your Island").rule());
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found("ф The Rift", "The Rift").rule());
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found("⌘ Village", "Village").rule(), "a symbol nobody has seen yet");
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found("Hub", "Hub").rule(), "nothing before it");
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found("§7⏣ §bYour Island", "your island").rule(), "colors, and the case of the letters");
	}

	@Test
	void theNameIsWhatStays() {
		var plain = net.minecraft.network.chat.Component.literal("⏣ Your Island");
		assertEquals("Your Island", rest(plain, "Your Island"));
		assertEquals("The Rift", rest(net.minecraft.network.chat.Component.literal("ф The Rift"), "The Rift"));
		assertEquals("pin", ScoreboardLines.locationIcon(plain, java.util.List.of("Your Island"), NOTHING_KNOWN).name());
	}

	@Test
	void zeroWidthAndFillerBeforeTheGlyph() {
		String line = "​️ §7⏣​ §bYour Island";
		assertEquals(ScoreboardLines.LocationRule.CURRENT_AREA, found(line, "Your Island").rule());
		assertEquals("Your Island", rest(net.minecraft.network.chat.Component.literal(line), "Your Island"));
		assertEquals("Your Island", rest(net.minecraft.network.chat.Component.literal("🎂⏣ Your Island"), "Your Island"), "a filler emoji");
	}

	@Test
	void theGlyphAndTheNameInDifferentParts() {
		var line = net.minecraft.network.chat.Component.empty()
			.append(net.minecraft.network.chat.Component.literal("​§7⏣ "))
			.append(net.minecraft.network.chat.Component.literal("​"))
			.append(net.minecraft.network.chat.Component.literal("§bYour Island"));
		var icon = ScoreboardLines.locationIcon(line, java.util.List.of("Your Island"), NOTHING_KNOWN);
		assertEquals("Your Island", icon.rest().getString().replaceAll("§.", ""));
		assertEquals(0x55FFFF, icon.rgb());
		var split = net.minecraft.network.chat.Component.empty()
			.append(net.minecraft.network.chat.Component.literal("⏣ §bYour "))
			.append(net.minecraft.network.chat.Component.literal("Island"));
		assertEquals("Your Island", ScoreboardLines.locationIcon(split, java.util.List.of("Your Island"), NOTHING_KNOWN).rest().getString().replaceAll("§.", ""));
	}

	@Test
	void theColorOfALineWithoutASymbolIsTheNames() {
		var icon = ScoreboardLines.locationIcon(net.minecraft.network.chat.Component.literal("​§bHub"), java.util.List.of("Hub"), NOTHING_KNOWN);
		assertEquals(0x55FFFF, icon.rgb());
	}

	@Test
	void otherLinesWithTheNameAreNotIt() {
		assertEquals(null, found("Warp to Hub", "Hub"));
		assertEquals(null, found("Purse: 12 Hub", "Hub"));
		assertEquals(null, found("Your Island is nice", "Your Island"));
	}

	@Test
	void anAreaNotKnownYetIsToldByTheKnownNames() {
		java.util.function.Predicate<String> known = name -> name.equals("Your Island");
		assertEquals(ScoreboardLines.LocationRule.KNOWN_AREA, ScoreboardLines.findLocation("⌘ Your Island", java.util.List.of(""), known).rule());
		assertEquals(ScoreboardLines.LocationRule.KNOWN_AREA, ScoreboardLines.findLocation("​️⌘ Your Island", java.util.List.of(), known).rule());
		assertEquals(null, ScoreboardLines.findLocation("Your Island", java.util.List.of(), known), "no symbol: nothing says it is the location");
	}

	@Test
	void anUnknownArea() {
		assertEquals(ScoreboardLines.LocationRule.SYMBOL, found("⏣ Somewhere New", "Hub").rule(), "Hypixel's own symbol");
		assertEquals(null, found("⌘ Somewhere New", "Hub"), "neither its name nor its symbol is known");
		assertEquals(null, found("Somewhere New", ""));
	}

	@Test
	void aValueIsTheSameWithAndWithoutAGain() {
		String without = ScoreboardLines.split(net.minecraft.network.chat.Component.literal("§fPurse: §6689,000")).value().getString();
		String with = ScoreboardLines.split(net.minecraft.network.chat.Component.literal("§fPurse: §6689,000 §e(+12)")).value().getString();
		assertEquals(without, with);
		assertEquals("+12", ScoreboardLines.split(net.minecraft.network.chat.Component.literal("§fPurse: §6689,000 §e(+12)")).gain());
		assertEquals(without, ScoreboardLines.split(net.minecraft.network.chat.Component.literal("§fPurse: §6689,000 (+12)")).value().getString());
	}
}
