package dev.tim1337.lumio.mixin.client;

import dev.tim1337.lumio.features.misc.keybinds.KeyKeeper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.nbt.CompoundTag;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * The keys of Lumio and its add-ons survive a game start without them ({@link KeyKeeper}): the game writes options.txt only with the keys registered
 * in that start, so such a start drops theirs.
 */
@Mixin(Options.class)
public abstract class OptionsKeysMixin {
	@Shadow
	@Final
	public KeyMapping[] keyMappings;

	/** The lines options.txt had, read once per load: only here are lines told apart from the defaults the game fills in for missing ones. */
	@Inject(method = "dataFix", at = @At("RETURN"))
	private void lumio$noteKeyLines(CompoundTag read, CallbackInfoReturnable<CompoundTag> cir) {
		CompoundTag fixed = cir.getReturnValue();
		Map<String, String> lines = new HashMap<>();
		for (String name : fixed.keySet()) {
			lines.put(name, fixed.getStringOr(name, ""));
		}
		KeyKeeper.readOptions(lines);
	}

	/** After the game applied options.txt (or found none), before its first save of this start: Lumio's keys without a line get theirs again. */
	@Inject(method = "load", at = @At("RETURN"))
	private void lumio$restoreKeys(CallbackInfo ci) {
		KeyKeeper.restore(keyMappings);
	}

	@Inject(method = "save", at = @At("TAIL"))
	private void lumio$keepKeys(CallbackInfo ci) {
		KeyKeeper.keep(keyMappings);
	}
}
