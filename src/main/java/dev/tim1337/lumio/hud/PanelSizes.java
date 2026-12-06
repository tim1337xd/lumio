package dev.tim1337.lumio.hud;

import net.minecraft.network.chat.Component;

/**
 * The one range of the Size slider of everything shown like a panel: HUD panels, the info bar, the music window, tooltips and notifications.
 * The held item and the maps keep ranges of their own (see there). And the one list of the size steps that can be picked with a click
 * ({@link Step}), the same for every HUD element of the mod and of its add-ons.
 */
public final class PanelSizes {
	/** Half and twice the usual size. */
	public static final float LEAST = 0.5f;
	public static final float MOST = 2f;

	/** How near a size must be to a step to be that step: saved sizes have two decimals. */
	private static final float SAME = 0.001f;
	private static final Step[] STEPS = Step.values();
	private static final String[] LABELS = labels();

	/** The size steps, from small to large. */
	public enum Step {
		SMALLEST("0.6", 0.6f),
		SMALL("0.8", 0.8f),
		USUAL("1.0", 1f),
		LARGE("1.2", 1.2f),
		LARGEST("1.4", 1.4f);

		private final Component displayName;
		private final float size;

		Step(String displayName, float size) {
			this.displayName = Component.literal(displayName);
			this.size = size;
		}

		public Component displayName() {
			return displayName;
		}

		public float size() {
			return size;
		}
	}

	private PanelSizes() {
	}

	private static String[] labels() {
		String[] labels = new String[STEPS.length];
		for (int i = 0; i < STEPS.length; i++) {
			labels[i] = STEPS[i].displayName().getString();
		}
		return labels;
	}

	/** @return how many steps there are */
	public static int stepCount() {
		return STEPS.length;
	}

	/** @return the size of a step */
	public static float step(int index) {
		return STEPS[index].size();
	}

	/** @return the steps as they are shown, "0.6" to "1.4"; not to be changed */
	public static String[] stepLabels() {
		return LABELS;
	}

	/** @return the step a size is, or -1 for a size between the steps (set with the corner, the wheel or the slider), which stays as it is */
	public static int stepOf(float size) {
		for (int i = 0; i < STEPS.length; i++) {
			if (Math.abs(STEPS[i].size() - size) < SAME) {
				return i;
			}
		}
		return -1;
	}
}
