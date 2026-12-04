package com.maksim.voidskyfix.mixins;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.maksim.voidskyfix.VoidSkyFixConfig;

/**
 * clientTime: the client draws a fixed time of day. Everything the client derives from the time of day (sky and fog
 * color, sun and moon position, stars, sunrise glow, block light) goes through getCelestialAngle; the server world
 * (isRemote = false, also in singleplayer) keeps the real time.
 * <p>
 * Personal Space with a locked day or night ignores the time: its sky color, fog and stars come from the world's
 * settings and are the same for day and night. Only the sun/moon position (celestial angle 0 / 0.5), the sun brightness
 * (1.0 / 0.2, block light on screen) and the sunlight factor (1 / 0) differ, so exactly these three are switched, as if
 * the world were set to the other lock.
 */
@Mixin(World.class)
public abstract class MixinWorld {

    @Unique
    private World voidskyfix$self() {
        return (World) (Object) this;
    }

    /** -1 = real time; otherwise the fixed time of day drawn on this client. */
    @Unique
    private long voidskyfix$time() {
        return VoidSkyFixConfig.clientTimeOverride(voidskyfix$self());
    }

    /** Personal Space world with a locked day or night (its provider ignores the time). */
    @Unique
    private boolean voidskyfix$lockedPersonalSpace() {
        World w = voidskyfix$self();
        return "me.eigenraven.personalspace.world.PersonalWorldProvider".equals(w.provider.getClass().getName())
            && w.provider.calculateCelestialAngle(6000L, 0F) == w.provider.calculateCelestialAngle(18000L, 0F);
    }

    @Inject(method = "getCelestialAngle", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$clientTime(float partialTicks, CallbackInfoReturnable<Float> cir) {
        long time = voidskyfix$time();
        if (time < 0) return;
        if (voidskyfix$lockedPersonalSpace()) cir.setReturnValue(time == 18000L ? 0.5F : 0.0F);
        else cir.setReturnValue(voidskyfix$self().provider.calculateCelestialAngle(time, partialTicks));
    }

    /** Personal Space locked: 1.0 by day, 0.2 by night (its own values); drives block light on screen. */
    @Inject(method = "getSunBrightness", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$sunBrightness(float partialTicks, CallbackInfoReturnable<Float> cir) {
        long time = voidskyfix$time();
        if (time >= 0 && voidskyfix$lockedPersonalSpace()) cir.setReturnValue(time == 18000L ? 0.2F : 1.0F);
    }

    /** Personal Space locked: sunlight factor 1 by day, 0 by night (its own values). */
    @Inject(method = "calculateSkylightSubtracted", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$skylight(float partialTicks, CallbackInfoReturnable<Integer> cir) {
        long time = voidskyfix$time();
        if (time >= 0 && voidskyfix$lockedPersonalSpace()) cir.setReturnValue(time == 18000L ? 11 : 0);
    }
}
