package com.maksim.voidskyfix.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.maksim.voidskyfix.VoidSkyFixConfig;
import com.maksim.voidskyfix.client.FogDebug;
import com.maksim.voidskyfix.client.SkyDome;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @Shadow
    private Minecraft mc;

    @Shadow
    float fogColorRed;

    @Shadow
    float fogColorGreen;

    @Shadow
    float fogColorBlue;

    @Shadow
    private float fogColor1;

    @Shadow
    private float fogColor2;

    // Uniform sky: the background (glClearColor) and the fade of the upper sky plane both use the fog color, which
    // vanilla takes from WorldProvider.getFogColor() (pale, almost white). Replacing it with the sky color makes the
    // whole sky one color, with no light horizon band. Injected after the vanilla sky/rain/thunder blending and
    // before the water/lava/cloud overrides, so those still work, as do void darkening, blindness and night vision.
    @Inject(method = "updateFogColor", at = @At("HEAD"), require = 0)
    private void voidskyfix$fogFrameStart(float partialTicks, CallbackInfo ci) {
        SkyDome.partialTicks = partialTicks;
        voidskyfix$fogCaptured = false;
    }

    @Inject(
        method = "updateFogColor",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;getBlockAtEntityViewpoint(Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;F)Lnet/minecraft/block/Block;"),
        require = 0)
    private void voidskyfix$uniformSky(float partialTicks, CallbackInfo ci) {
        if (VoidSkyFixConfig.debugFog) FogDebug.set(FogDebug.vanillaFog, fogColorRed, fogColorGreen, fogColorBlue);
        voidskyfix$applyUniformSky(partialTicks);
        if (VoidSkyFixConfig.debugFog) FogDebug.set(FogDebug.uniformFog, fogColorRed, fogColorGreen, fogColorBlue);
    }

    @Unique
    private void voidskyfix$applyUniformSky(float partialTicks) {
        if (!VoidSkyFixConfig.uniformSkyColor) return;
        WorldClient world = this.mc.theWorld;
        EntityLivingBase viewer = this.mc.renderViewEntity;
        if (world == null || viewer == null || !world.provider.isSurfaceWorld()) return;

        // Already includes biome color, time of day, rain, thunder and lightning flashes.
        Vec3 sky = voidskyfix$skyColor(world, viewer, partialTicks);
        float r = (float) sky.xCoord;
        float g = (float) sky.yCoord;
        float b = (float) sky.zCoord;

        // Keep the vanilla sunrise/sunset tint when looking towards the sun (not needed with directionalSunset:
        // the dome tints each direction itself, and a camera-dependent fog tint would recolor the whole horizon).
        if (this.mc.gameSettings.renderDistanceChunks >= 4 && !VoidSkyFixConfig.directionalSunsetActive()) {
            Vec3 sunDir = Vec3.createVectorHelper(
                MathHelper.sin(world.getCelestialAngleRadians(partialTicks)) > 0.0F ? -1.0D : 1.0D,
                0.0D,
                0.0D);
            float f = (float) viewer.getLook(partialTicks)
                .dotProduct(sunDir);
            if (f > 0.0F) {
                float[] c = world.provider.calcSunriseSunsetColors(world.getCelestialAngle(partialTicks), partialTicks);
                if (c != null) {
                    f *= c[3];
                    r = r * (1.0F - f) + c[0] * f;
                    g = g * (1.0F - f) + c[1] * f;
                    b = b * (1.0F - f) + c[2] * f;
                }
            }
        }

        this.fogColorRed = r;
        this.fogColorGreen = g;
        this.fogColorBlue = b;
    }

    // stableCustomSkyFog, biomes: World.getSkyColorBody takes the sky color of the biomes around the player (Forge
    // blends them), and the fog, i.e. the color behind a custom sky, is blended towards it, so the lower half of a
    // custom sky changed color in a desert. In worlds with their own sky renderer the same formula runs with the
    // Plains sky color. Only when the provider uses that default path (Personal Space with the day/night cycle);
    // providers with their own fixed sky color (Personal Space with fixed day or night, planets) are kept.
    // Not a @Redirect: Galacticraft already redirects this getSkyColor call (required), and a second redirect of the
    // same call leaves its injector without a target and crashes the game. Here the result is adjusted when it is
    // stored in the first Vec3 local (the sky color), after any redirect.
    @ModifyVariable(method = "updateFogColor", at = @At(value = "STORE", ordinal = 0), ordinal = 0, require = 0)
    private Vec3 voidskyfix$fogSkyColor(Vec3 sky) {
        return voidskyfix$stableSky(this.mc.theWorld, this.mc.renderViewEntity, SkyDome.partialTicks, sky);
    }

    @Unique
    private static Vec3 voidskyfix$skyColor(WorldClient world, Entity camera, float partialTicks) {
        return voidskyfix$stableSky(world, camera, partialTicks, world.getSkyColor(camera, partialTicks));
    }

    @Unique
    private static Vec3 voidskyfix$stableSky(WorldClient world, Entity camera, float partialTicks, Vec3 sky) {
        if (sky == null || camera == null || !VoidSkyFixConfig.stableCustomSkyFogActive(world)) return sky;
        Vec3 body = world.getSkyColorBody(camera, partialTicks);
        if (sky.xCoord != body.xCoord || sky.yCoord != body.yCoord || sky.zCoord != body.zCoord) return sky;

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
        return Vec3.createVectorHelper(r, g, b);
    }

    // stableCustomSkyFog, mods: Forge posts EntityViewRenderEvent.FogColors right before glClearColor, and a mod there
    // blends the fog with the biomes in a radius around the player (seen with debugFog: identical up to pre-void,
    // different only in clearColor, and in between near a biome border). In worlds with their own sky renderer the
    // color from before the event (vanilla, night vision, blindness, void fog already applied) is put back at the end,
    // into the fields and into glClearColor. Not in water or lava, and not a redirect, so no conflict with other mods.
    @Unique
    private float voidskyfix$fogR, voidskyfix$fogG, voidskyfix$fogB;

    @Unique
    private boolean voidskyfix$fogCaptured;

    @Unique
    private boolean voidskyfix$stableHere() {
        WorldClient world = this.mc.theWorld;
        EntityLivingBase viewer = this.mc.renderViewEntity;
        return viewer != null && VoidSkyFixConfig.stableCustomSkyFogActive(world)
            && !ActiveRenderInfo.getBlockAtEntityViewpoint(world, viewer, 1.0F)
                .getMaterial()
                .isLiquid();
    }

    @Inject(
        method = "updateFogColor",
        at = @At(
            value = "INVOKE",
            target = "Lcpw/mods/fml/common/eventhandler/EventBus;post(Lcpw/mods/fml/common/eventhandler/Event;)Z",
            remap = false),
        require = 0)
    private void voidskyfix$beforeFogEvent(float partialTicks, CallbackInfo ci) {
        if (!voidskyfix$stableHere()) return;
        voidskyfix$fogR = fogColorRed;
        voidskyfix$fogG = fogColorGreen;
        voidskyfix$fogB = fogColorBlue;
        voidskyfix$fogCaptured = true;
    }

    @Inject(method = "updateFogColor", at = @At("TAIL"), require = 0)
    private void voidskyfix$afterFogEvent(float partialTicks, CallbackInfo ci) {
        if (!voidskyfix$fogCaptured) return;
        voidskyfix$fogCaptured = false;
        fogColorRed = voidskyfix$fogR;
        fogColorGreen = voidskyfix$fogG;
        fogColorBlue = voidskyfix$fogB;
        GL11.glClearColor(fogColorRed, fogColorGreen, fogColorBlue, 0.0F);
    }

    // directionalSunset: no camera-dependent sunrise tint in the fog (the dome tints each direction itself).
    @Redirect(
        method = "updateFogColor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;calcSunriseSunsetColors(FF)[F"),
        require = 0)
    private float[] voidskyfix$fogSunsetTint(WorldProvider provider, float celestialAngle, float partialTicks) {
        if (VoidSkyFixConfig.directionalSunsetActive() && provider.isSurfaceWorld()) return null;
        return provider.calcSunriseSunsetColors(celestialAngle, partialTicks);
    }

    // Vanilla: d0 = playerY * getVoidFogYFactor(); if d0 < 1 the fog/sky color is scaled by d0^2 (black at d0 <= 0).
    // Normal worlds use factor 1/32, i.e. the sky darkens between Y=32 and Y=0.
    // Factor 1.0 makes d0 equal the player's Y; the shift below then moves the fade to Y = -depth .. 0.
    @Redirect(
        method = "updateFogColor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;getVoidFogYFactor()D"),
        require = 0)
    private double voidskyfix$voidFog(WorldProvider provider) {
        if (VoidSkyFixConfig.debugFog) {
            FogDebug.set(FogDebug.preVoidFog, fogColorRed, fogColorGreen, fogColorBlue);
            FogDebug.fogColor1 = fogColor1;
            FogDebug.fogColor2 = fogColor2;
        }
        return VoidSkyFixConfig.removeVoidDarkening ? 1.0D : provider.getVoidFogYFactor();
    }

    // d0 is the only double local in updateFogColor; modify it right after its first assignment.
    @ModifyVariable(method = "updateFogColor", at = @At(value = "STORE", ordinal = 0), ordinal = 0, require = 0)
    private double voidskyfix$voidFogDepth(double y) {
        double out = y;
        if (VoidSkyFixConfig.removeVoidDarkening) {
            double depth = VoidSkyFixConfig.voidDarkeningDepth;
            if (depth > 0.0D) out = (y + depth) / depth;
        }
        double k = out < 1.0D ? Math.max(out, 0.0D) : 1.0D;
        SkyDome.voidFactor = (float) (k * k);
        if (VoidSkyFixConfig.debugFog) {
            FogDebug.voidIn = y;
            FogDebug.voidOut = out;
        }
        return out;
    }

    // The final fog color handed to glClearColor: the gradient sky uses it as its horizon color.
    @Inject(
        method = "updateFogColor",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glClearColor(FFFF)V", remap = false),
        require = 0)
    private void voidskyfix$finalFogColor(float partialTicks, CallbackInfo ci) {
        SkyDome.fog[0] = fogColorRed;
        SkyDome.fog[1] = fogColorGreen;
        SkyDome.fog[2] = fogColorBlue;
        if (VoidSkyFixConfig.debugFog) FogDebug.set(FogDebug.clearFog, fogColorRed, fogColorGreen, fogColorBlue);
    }

    // stableCustomSkyFog, night vision: vanilla scales the fog color in updateFogColor so its brightest channel
    // becomes 1. That color is also the glClearColor behind a custom sky, so at night the lower half of the sky turned
    // bright blue. In worlds with their own sky renderer the night vision check in updateFogColor answers false;
    // updateLightmap is a separate method, so blocks are still lit. Other potions (blindness) pass through. The call's
    // owner in the bytecode is the static type of the receiver, so each variant is redirected (require = 0).
    @Unique
    private static boolean voidskyfix$potion(EntityLivingBase entity, Potion potion) {
        if (potion == Potion.nightVision && VoidSkyFixConfig.stableCustomSkyFogActive(entity.worldObj)) return false;
        return entity.isPotionActive(potion);
    }

    @Redirect(
        method = "updateFogColor",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityClientPlayerMP;isPotionActive(Lnet/minecraft/potion/Potion;)Z"),
        require = 0)
    private boolean voidskyfix$nightVisionClient(EntityClientPlayerMP entity, Potion potion) {
        return voidskyfix$potion(entity, potion);
    }

    @Redirect(
        method = "updateFogColor",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;isPotionActive(Lnet/minecraft/potion/Potion;)Z"),
        require = 0)
    private boolean voidskyfix$nightVisionPlayer(EntityPlayer entity, Potion potion) {
        return voidskyfix$potion(entity, potion);
    }

    @Redirect(
        method = "updateFogColor",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;isPotionActive(Lnet/minecraft/potion/Potion;)Z"),
        require = 0)
    private boolean voidskyfix$nightVisionLiving(EntityLivingBase entity, Potion potion) {
        return voidskyfix$potion(entity, potion);
    }

    // Vanilla bug with render distance > 16 chunks: the fog brightness multiplier fogColor1 targets
    // light * (1 - rd/16) + rd/16, which goes above 1 in the dark (up to 2x at 32 chunks) and turns the fog
    // bright turquoise below Y=0 or in caves. Vanilla's slider stops at 16, where it is exactly 1 at most.
    //
    // stableCustomSkyFog: the same multiplier follows the light where the player stands, so under a roof or indoors
    // the fog and the lower half of a custom sky got darker. In worlds with their own sky renderer it stays 1
    // (except under water/lava, where vanilla keeps its own fog).
    @Inject(method = "updateRenderer", at = @At("TAIL"), require = 0)
    private void voidskyfix$clampFogBrightness(CallbackInfo ci) {
        if (VoidSkyFixConfig.fixFogBrightness && fogColor1 > 1.0F) fogColor1 = 1.0F;
        if (voidskyfix$stableHere()) {
            fogColor1 = 1.0F;
            fogColor2 = 1.0F;
        }
    }
}
