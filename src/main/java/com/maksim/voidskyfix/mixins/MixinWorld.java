package com.maksim.voidskyfix.mixins;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.maksim.voidskyfix.VoidSkyFixConfig;

/**
 * clientTime: the client draws a fixed time of day. Everything the client derives from the time of day (sky and fog
 * color, sun and moon position, stars, sunrise glow, block light) goes through getCelestialAngle; the server world
 * (isRemote = false, also in singleplayer) keeps the real time.
 */
@Mixin(World.class)
public abstract class MixinWorld {

    @Inject(method = "getCelestialAngle", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$clientTime(float partialTicks, CallbackInfoReturnable<Float> cir) {
        World world = (World) (Object) this;
        long time = VoidSkyFixConfig.clientTimeOverride(world);
        if (time >= 0) cir.setReturnValue(world.provider.calculateCelestialAngle(time, partialTicks));
    }
}
