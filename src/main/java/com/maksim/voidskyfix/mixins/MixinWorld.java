package com.maksim.voidskyfix.mixins;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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
 * <p>
 * These methods are called many times per frame, so the handlers only read cached fields: the mode is a number set
 * when the config changes, and what depends on the dimension (is it a locked Personal Space, the fixed angle) is
 * worked out once per second per world. ModifyReturnValue doesn't allocate anything per call.
 */
@Mixin(World.class)
public abstract class MixinWorld {

    /** World time when the cache below was filled (Long.MIN_VALUE = never). */
    @Unique
    private long voidskyfix$checkedAt = Long.MIN_VALUE;
    @Unique
    private int voidskyfix$checkedMode;
    @Unique
    private boolean voidskyfix$psLocked;
    @Unique
    private float voidskyfix$angle;

    /** 0 = real time here, 1 = day, 2 = night. */
    @Unique
    private int voidskyfix$mode() {
        int mode = VoidSkyFixConfig.clientTimeMode;
        if (mode == 0) return 0;
        World w = (World) (Object) this;
        if (!w.isRemote || w.provider.hasNoSky) return 0;
        long t = w.getTotalWorldTime();
        if (mode != voidskyfix$checkedMode || t - voidskyfix$checkedAt >= 20 || t < voidskyfix$checkedAt) {
            voidskyfix$checkedMode = mode;
            voidskyfix$checkedAt = t;
            // a locked Personal Space ignores the time: same angle at noon and midnight
            voidskyfix$psLocked = "me.eigenraven.personalspace.world.PersonalWorldProvider".equals(
                w.provider.getClass()
                    .getName())
                && w.provider.calculateCelestialAngle(6000L, 0F) == w.provider.calculateCelestialAngle(18000L, 0F);
            voidskyfix$angle = voidskyfix$psLocked ? (mode == 2 ? 0.5F : 0.0F)
                : w.provider.calculateCelestialAngle(mode == 2 ? 18000L : 6000L, 0F);
        }
        return mode;
    }

    @ModifyReturnValue(method = "getCelestialAngle", at = @At("RETURN"), require = 0)
    private float voidskyfix$clientTime(float original) {
        return voidskyfix$mode() == 0 ? original : voidskyfix$angle;
    }

    /** Personal Space locked: 1.0 by day, 0.2 by night (its own values); drives block light on screen. */
    @ModifyReturnValue(method = "getSunBrightness", at = @At("RETURN"), require = 0)
    private float voidskyfix$sunBrightness(float original) {
        int mode = voidskyfix$mode();
        if (mode == 0 || !voidskyfix$psLocked) return original;
        return mode == 2 ? 0.2F : 1.0F;
    }

    /** Personal Space locked: sunlight factor 1 by day, 0 by night (its own values). */
    @ModifyReturnValue(method = "calculateSkylightSubtracted", at = @At("RETURN"), require = 0)
    private int voidskyfix$skylight(int original) {
        int mode = voidskyfix$mode();
        if (mode == 0 || !voidskyfix$psLocked) return original;
        return mode == 2 ? 11 : 0;
    }
}
