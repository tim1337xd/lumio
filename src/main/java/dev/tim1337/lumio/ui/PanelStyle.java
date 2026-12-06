package dev.tim1337.lumio.ui;

import net.minecraft.network.chat.Component;

/**
 * How a HUD panel is drawn (asked for on 2026-11-29): the glass surface, or Plain, only its text and pictures over the game, each glyph with a thin
 * dark outline and a soft shadow and a soft dark veil behind the text block (see {@code PlainText} and {@code PlainVeil}).
 */
public enum PanelStyle {
	GLASS("Glass"),
	PLAIN("Plain");

	private final Component displayName;

	PanelStyle(String displayName) {
		this.displayName = Component.literal(displayName);
	}

	public Component displayName() {
		return displayName;
	}

	/** A panel's own choice: the style set for all panels, or one of its own. */
	public enum Own {
		FOLLOW("Follow", null),
		GLASS("Glass", PanelStyle.GLASS),
		PLAIN("Plain", PanelStyle.PLAIN);

		private final Component displayName;
		private final PanelStyle style;

		Own(String displayName, PanelStyle style) {
			this.displayName = Component.literal(displayName);
			this.style = style;
		}

		public Component displayName() {
			return displayName;
		}

		/** @return the style it stands for, with the style of all panels for Follow */
		public PanelStyle resolve(PanelStyle global) {
			return style != null ? style : global;
		}
	}

	/** "Plain text backing": how dark the veil behind Plain text gets. */
	public enum Backing {
		OFF("Off"),
		STRONG("Strong"),
		// Auto is the last choice, as in every choice that has one
		AUTO("Auto");

		private final Component displayName;

		Backing(String displayName) {
			this.displayName = Component.literal(displayName);
		}

		public Component displayName() {
			return displayName;
		}
	}
}
