package dev.tim1337.lumio.config.setting;

import dev.tim1337.lumio.api.setting.PreviewRow;
import dev.tim1337.lumio.ui.PagePreview;

import net.minecraft.network.chat.Component;

/** An add-on's picture row ({@link PreviewRow}): a {@link PreviewSetting} whose drawing the add-on gives, without the note under it. */
public final class AddonPreviewSetting extends PreviewSetting implements PreviewRow {
	public AddonPreviewSetting(String key, Component label, int height, PreviewRow.Painter painter) {
		super(key, label, height, new PagePreview() {
			@Override
			public void draw(dev.tim1337.lumio.ui.Ui ui, int x, int y, int width, int height) {
				painter.draw(ui, x, y, width, height);
			}

			@Override
			public String note() {
				return "";
			}
		});
	}
}
