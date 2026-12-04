# Changelog

All settings are in **Mods → Void Sky Fix → Config** and apply immediately.

## [1.0.14]

- New setting **Time of day you see** (`clientTime`): `off` (default), `day` or `night`. Your client draws a fixed time of day, noon or midnight, including the sky, sun, moon, stars and block light, while the server keeps the real time. Example: Personal Space locked to day so crops grow, but you see night. In a dimension that locks the time itself (Personal Space always day / always night), the sky then follows the normal day/night cycle stopped at noon or midnight instead of the dimension's own sky color and star setting. Each player picks it for themselves. Not in dimensions without a sky (Nether, End). Shaders that read the world time directly may still follow the real time.

## [1.0.13]

- New setting **Stable fog under a custom sky** (`stableCustomSkyFog`), on by default. A custom sky renderer (Personal Space sky types, planets) draws stars and planets but not a background, so the lower half of the sky shows the fog color. That color followed the biome (a desert gave a gray-blue band, also blended in by mods through Forge's fog color event), night vision (a bright band at night) and the light where you stand (a darker band under a roof). In such dimensions it now uses the Plains sky color, ignores night vision and does not darken indoors; day and night still change it, and water, lava and blindness stay vanilla.
- It replaces **Night vision brightens sky** (`nightVisionAffectsSky`) from 1.0.10. In dimensions without a custom sky, night vision brightens the fog as in vanilla again.

## [1.0.10]

- New setting **Night vision brightens sky** (`nightVisionAffectsSky`), off by default. Vanilla night vision brightens the fog color, which is also the color behind the sky, so at night a custom sky showed a bright blue band under the horizon. Now night vision only lights blocks; the sky and distant fog stay as dark as without it. Turn it on for vanilla behaviour.

## [1.0.9]

- New setting **Fix void darkening in other mods** (`globalVoidFogFix`). Some mods copy the vanilla void darkening and bypass this mod's fix. For example, Biomes O' Plenty biome fog (Frost Forest and others) turned almost black below Y=32. With this setting on, those mods darken exactly like vanilla does with this mod's fix.
- Only **Remove black box** and **Remove lower sky disc** are on by default. Everything else is opt-in. An existing `config/voidskyfix.cfg` keeps its values; delete it to get the new defaults.

## [1.0.8]

- New setting **Directional sunset** (`directionalSunset`). The sunrise and sunset glow is computed for each direction of the sky, replacing the vanilla glow fan. The horizon no longer recolors when you turn the camera.
- New setting **High detail sky** (`highDetailSky`). A denser sky mesh near the horizon, which removes faint lines in the gradient at sunrise and sunset.

## [1.0.7]

- Gradient sky: smoother transition at the horizon, with no visible line where the upper and lower halves meet.

## [1.0.6]

- New setting **Gradient sky** (`gradientSky`). The sky is drawn as one smooth sphere: sky color above and below, fog color at the horizon. There's no seam between the upper and lower sky, and it doesn't depend on fog settings, including Angelica's.
- New setting **Void darkens whole sky** (`voidDarkenWholeSky`). Falling into the void darkens the whole sky, not only the horizon.
- New setting **Fix fog brightness** (`fixFogBrightness`). Fixes a vanilla bug at render distance over 16 chunks: in the dark, fog got up to 2x brighter, causing a turquoise sky below Y=0 and a flash when flying up.
- New setting **Debug: fog info on F3** (`debugFog`) for diagnosing sky colors with other mods.

## [1.0.5]

- New setting **Uniform sky color** (`uniformSkyColor`). The fog color matches the sky color, so the sky is one color with no pale horizon band or white area below you.
- Settings have readable names and tooltips (English and Russian). Hover over a setting's name to see what it does.

## [1.0.4]

- New setting **Void darkening depth** (`voidDarkeningDepth`). The sky fades to black smoothly from Y=0 down to Y=-depth instead of cutting off within one block.

## [1.0.3]

- Every fix has its own toggle: **Remove black box**, **Remove lower sky disc**, **Remove void darkening**.
- In-game config screen in the mod list. Changes apply without restarting.

## [1.0.2]

- First version: removes the black box under the horizon, the blue lower sky disc and the vanilla void darkening in void and skyblock worlds.
