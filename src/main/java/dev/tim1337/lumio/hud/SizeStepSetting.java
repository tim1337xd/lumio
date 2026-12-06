package dev.tim1337.lumio.hud;

import dev.tim1337.lumio.config.setting.DerivedEnumSetting;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.config.setting.FloatSetting;

import net.minecraft.network.chat.Component;

/**
 * The size steps of {@link PanelSizes} as a row of a settings page, for an element's size slider. A size between the steps stays as it is: then
 * none is chosen ({@link #get} is null) and the row says the size.
 */
public final class SizeStepSetting extends DerivedEnumSetting<PanelSizes.Step> {
	private final FloatSetting size;

	public SizeStepSetting(String key, Component label, FloatSetting size) {
		super(key, label, PanelSizes.Step.USUAL, PanelSizes.Step::displayName, EnumSetting.Style.SEGMENTED, () -> {
			int step = PanelSizes.stepOf(size.get());
			return step < 0 ? null : PanelSizes.Step.values()[step];
		}, step -> size.set(step.size()));
		this.size = size;
		setDescription(() -> get() == null ? "Now " + size.valueText() : null);
	}

	@Override
	public String valueText() {
		PanelSizes.Step step = get();
		return step == null ? size.valueText() : nameOf(step).getString();
	}
}
