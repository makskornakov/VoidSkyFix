package com.maksim.voidskyfix.mixins;

import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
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
 * Some dimensions lock the time themselves (Personal Space "always day / always night"): their provider ignores the
 * time and returns its own sky color, sun and star brightness. There the vanilla day/night code is used instead, as if
 * the dimension had a normal cycle stopped at noon or midnight.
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

    /** The provider ignores the time of day (locked day or night), so its own sky methods must be bypassed. */
    @Unique
    private boolean voidskyfix$lockedProvider() {
        World w = voidskyfix$self();
        return w.provider.calculateCelestialAngle(6000L, 0F) == w.provider.calculateCelestialAngle(18000L, 0F);
    }

    @Unique
    private boolean voidskyfix$bypass() {
        return voidskyfix$time() >= 0 && voidskyfix$lockedProvider();
    }

    @Inject(method = "getCelestialAngle", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$clientTime(float partialTicks, CallbackInfoReturnable<Float> cir) {
        long time = voidskyfix$time();
        if (time < 0) return;
        World w = voidskyfix$self();
        // noon = 0, midnight = 0.5 in the vanilla formula; a locked provider would ignore the time
        if (voidskyfix$lockedProvider()) cir.setReturnValue(time == 18000L ? 0.5F : 0.0F);
        else cir.setReturnValue(w.provider.calculateCelestialAngle(time, partialTicks));
    }

    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$skyColor(Entity camera, float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (voidskyfix$bypass()) cir.setReturnValue(voidskyfix$self().getSkyColorBody(camera, partialTicks));
    }

    @Inject(method = "getStarBrightness", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$starBrightness(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (voidskyfix$bypass()) cir.setReturnValue(voidskyfix$self().getStarBrightnessBody(partialTicks));
    }

    @Inject(method = "getSunBrightness", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$sunBrightness(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (voidskyfix$bypass()) cir.setReturnValue(voidskyfix$self().getSunBrightnessBody(partialTicks));
    }

    @Inject(method = "calculateSkylightSubtracted", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$skylight(float partialTicks, CallbackInfoReturnable<Integer> cir) {
        if (!voidskyfix$bypass()) return;
        float f = 1.0F - voidskyfix$self().getSunBrightnessFactor(partialTicks);
        cir.setReturnValue((int) (f * 11.0F));
    }

    /** Vanilla WorldProvider.getFogColor for the drawn time of day. */
    @Inject(method = "getFogColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$fogColor(float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (!voidskyfix$bypass()) return;
        float angle = voidskyfix$self().getCelestialAngle(partialTicks);
        float f = MathHelper.cos(angle * (float) Math.PI * 2.0F) * 2.0F + 0.5F;
        if (f < 0.0F) f = 0.0F;
        if (f > 1.0F) f = 1.0F;
        float r = 0.7529412F * (f * 0.94F + 0.06F);
        float g = 0.84705883F * (f * 0.94F + 0.06F);
        float b = 1.0F * (f * 0.91F + 0.09F);
        cir.setReturnValue(Vec3.createVectorHelper(r, g, b));
    }
}
