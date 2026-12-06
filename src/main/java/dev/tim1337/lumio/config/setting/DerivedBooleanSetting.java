package dev.tim1337.lumio.config.setting;

import com.google.gson.JsonElement;

import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A switch that is not stored itself but read from and written to another setting, such as one value shared by the sheets of several features,
 * each showing it where it applies. It saves nothing; the setting it stands for does.
 */
public class DerivedBooleanSetting extends BooleanSetting {
	private final BooleanSupplier reader;
	private final Consumer<Boolean> writer;

	public DerivedBooleanSetting(String key, Component label, BooleanSupplier reader, Consumer<Boolean> writer) {
		super(key, label, false);
		this.reader = reader;
		this.writer = writer;
	}

	@Override
	public Boolean get() {
		return reader.getAsBoolean();
	}

	@Override
	public void set(Boolean value) {
		writer.accept(value);
	}

	@Override
	public void reset() {
		// the setting it stands for is reset itself
	}

	@Override
	public boolean isDefault() {
		return true;
	}

	@Override
	public JsonElement save() {
		return null;
	}

	@Override
	public void load(JsonElement json) {
	}
}
