package com.maksim.voidskyfix.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.maksim.voidskyfix.VoidSkyFixConfig;
import com.maksim.voidskyfix.client.SkyDome;

/**
 * globalVoidFogFix: some mods copy the vanilla void darkening (d0 = playerY * getVoidFogYFactor(), color *= d0^2) and
 * call getVoidFogYFactor() directly, bypassing our redirect in EntityRenderer.updateFogColor. Biomes O' Plenty does
 * this in FogHandler.postProcessColor, which turned the fog almost black below Y=32 in its biomes.
 * Here the method itself returns a factor such that playerY * factor equals our shifted value (Y + depth) / depth,
 * so such mods darken exactly like the vanilla path. Dimensions that override this method are not affected.
 */
@Mixin(WorldProvider.class)
public abstract class MixinWorldProvider {

    @Shadow
    public World worldObj;

    /**
     * stableCustomSkyFog, biomes: the default getSkyColor goes to World.getSkyColorBody, which takes the sky color of
     * the biomes around the player (Forge blends them). Vanilla blends the fog, i.e. the color behind a custom sky,
     * towards it, so the lower half of a custom sky changed color in a desert. In worlds with their own sky renderer
     * the same formula runs with the Plains sky color. Providers that override getSkyColor without calling super
     * (Personal Space with a fixed day/night setting, planets) already ignore biomes and are not touched; the upper
     * sky is drawn by the renderer itself and never used this color.
     */
    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void voidskyfix$plainsSky(Entity camera, float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        World world = this.worldObj;
        if (!VoidSkyFixConfig.stableCustomSkyFogActive(world)) return;

        // Same steps as World.getSkyColorBody, with the Plains color instead of the biome blend.
        float light = MathHelper.cos(world.getCelestialAngle(partialTicks) * (float) Math.PI * 2.0F) * 2.0F + 0.5F;
        light = MathHelper.clamp_float(light, 0.0F, 1.0F);
        int color = BiomeGenBase.plains.getSkyColorByTemp(BiomeGenBase.plains.temperature);
        float r = (color >> 16 & 255) / 255.0F * light;
        float g = (color >> 8 & 255) / 255.0F * light;
        float b = (color & 255) / 255.0F * light;

        float rain = world.getRainStrength(partialTicks);
        if (rain > 0.0F) {
            float grey = (r * 0.3F + g * 0.59F + b * 0.11F) * 0.6F;
            float keep = 1.0F - rain * 0.75F;
            r = r * keep + grey * (1.0F - keep);
            g = g * keep + grey * (1.0F - keep);
            b = b * keep + grey * (1.0F - keep);
        }
        float thunder = world.getWeightedThunderStrength(partialTicks);
        if (thunder > 0.0F) {
            float grey = (r * 0.3F + g * 0.59F + b * 0.11F) * 0.2F;
            float keep = 1.0F - thunder * 0.75F;
            r = r * keep + grey * (1.0F - keep);
            g = g * keep + grey * (1.0F - keep);
            b = b * keep + grey * (1.0F - keep);
        }
        cir.setReturnValue(Vec3.createVectorHelper(r, g, b));
    }

    @Inject(method = "getVoidFogYFactor", at = @At("HEAD"), cancellable = true, require = 0)
    private void voidskyfix$globalVoidFog(CallbackInfoReturnable<Double> cir) {
        if (!VoidSkyFixConfig.removeVoidDarkening || !VoidSkyFixConfig.globalVoidFogFix) return;
        double depth = VoidSkyFixConfig.voidDarkeningDepth;
        if (depth <= 0.0D) {
            cir.setReturnValue(1.0D); // d0 = Y: hard cut at Y = 0..1
            return;
        }
        EntityLivingBase viewer = Minecraft.getMinecraft().renderViewEntity;
        if (viewer == null) return;

        // Same interpolated Y the callers use (they get the same partialTicks from the frame).
        float pt = SkyDome.partialTicks;
        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * pt;
        if (Math.abs(y) < 1.0E-4D) y = y < 0.0D ? -1.0E-4D : 1.0E-4D;
        cir.setReturnValue(((y + depth) / depth) / y);
    }
}
