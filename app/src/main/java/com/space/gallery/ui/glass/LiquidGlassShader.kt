package com.space.gallery.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.space.gallery.data.GlassConfig

/**
 * Apple iOS 26 / iOS 27 Bright White Liquid Glass AGSL GPU Shader (120 FPS optimized).
 *
 * Designed specifically for Apple's signature white-mode Liquid Glass:
 * - Strong convex water-lens bevel bending (28-36dp) + center optical magnification
 * - Bold prismatic RGB dispersion around curved pill edges
 * - Luminous white crystal veil + crisp white Fresnel specular rim + iridescent bevel glow
 * - Fast 5-tap micro-frost kernel + fast early-out bounding box so GPU stays locked at 120 FPS
 */
const val LIQUID_GLASS_AGSL = """
uniform shader content;

uniform float4 uBox0; // Bottom Floating Tab Bar / Viewer Dock
uniform float4 uBox1; // Draggable Magnifying Crystal Lens inside Tab Bar
uniform float4 uBox2; // Detached Search Orb / Morphing Search Bar
uniform float4 uBox3; // Top-Right Floating Glass Pill
uniform float4 uBox4; // Top-Left Floating Glass Pill
uniform float4 uBox5; // Floating Dropdown Menu / Right Scrubber

uniform float4 uRadiiA; // r0, r1, r2, r3
uniform float4 uRadiiB; // r4, r5, density, dragBoost

uniform float2 uTouch;
uniform float  uTouchPower;

uniform float  uRefractionPx;
uniform float  uChromaticPx;
uniform float  uBlurPx;
uniform float  uWhiteFrost;
uniform float  uSpecStrength;
uniform float  uMagnification;
uniform float  uBevelPx;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Fast 5-tap chromatic + micro-frost sampler (runs effortlessly at 120Hz)
half3 sampleWhiteCrystal(float2 pos, float2 n, float edgeCurve, float blurR, float chromPx) {
    float2 disp = n * (chromPx * edgeCurve);
    half r = content.eval(pos - disp).r;
    half g = content.eval(pos).g;
    half b = content.eval(pos + disp).b;
    half3 sharp = half3(r, g, b);

    if (blurR <= 0.25) {
        return sharp;
    }

    half3 acc = sharp * half(0.44);
    acc += content.eval(pos + float2( blurR,  blurR)).rgb * half(0.14);
    acc += content.eval(pos + float2(-blurR,  blurR)).rgb * half(0.14);
    acc += content.eval(pos + float2( blurR, -blurR)).rgb * half(0.14);
    acc += content.eval(pos + float2(-blurR, -blurR)).rgb * half(0.14);
    return acc;
}

half4 renderWhiteLiquidGlass(
    float2 fragCoord,
    float2 center,
    float2 halfSize,
    float radius,
    float refractMult,
    float magMult,
    float whiteMult,
    float rimMult
) {
    float density = max(uRadiiB.z, 1.0);
    float2 p = fragCoord - center;
    float d = sdRoundedBox(p, halfSize, radius);

    float minHalf = min(halfSize.x, halfSize.y);
    float bevel = min(minHalf * 0.95, uBevelPx);

    // 0 at outer glass border -> 1 at flat lens dome
    float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
    // Convex water-droplet profile
    float edgeCurve = pow(1.0 - t, 2.0);

    // Analytic-grade smooth SDF normal
    float epsPx = 1.4 * density;
    float2 eps = float2(epsPx, 0.0);
    float2 grad = float2(
        sdRoundedBox(p + eps.xy, halfSize, radius) - sdRoundedBox(p - eps.xy, halfSize, radius),
        sdRoundedBox(p + eps.yx, halfSize, radius) - sdRoundedBox(p - eps.yx, halfSize, radius)
    );
    float2 normal = normalize(grad + float2(0.0001, 0.0001));

    // Strong edge refraction + optical lens magnification
    float refractMag = edgeCurve * uRefractionPx * refractMult;
    float2 magOffset = p * (uMagnification * magMult);
    float2 refractedPos = fragCoord - normal * refractMag - magOffset;

    half3 rgb = sampleWhiteCrystal(
        refractedPos,
        normal,
        edgeCurve,
        uBlurPx,
        uChromaticPx * refractMult
    );

    // Boost color vibrancy so photos shimmer brightly through white Apple glass
    half luma = dot(rgb, half3(0.299, 0.587, 0.114));
    rgb = clamp(mix(half3(luma), rgb, half(1.28)), half3(0.0), half3(1.0));

    // Luminous Apple White Crystal Veil (clean milky-white Apple translucency!)
    half whiteMix = half(clamp(uWhiteFrost * whiteMult, 0.0, 0.78));
    rgb = mix(rgb, half3(0.97, 0.98, 1.0), whiteMix);

    // Upper dome caustic reflection
    float vGrad = clamp(1.0 - ((p.y + halfSize.y) / max(halfSize.y * 2.0, 1.0)), 0.0, 1.0);
    half domeGlow = half(pow(vGrad, 2.1) * 0.18 * uSpecStrength);

    // Crisp Dual Fresnel Specular Rim (signature iOS 26 / iOS 27 bright white glass rim!)
    float rimSharp = smoothstep(-2.4 * density, -0.2 * density, d);
    float rimWide = smoothstep(-9.0 * density, -0.6 * density, d);
    float lTL = dot(normal, normalize(float2(-0.55, -0.83)));
    float lBR = dot(normal, normalize(float2(0.55, 0.83)));

    float specTL = pow(max(lTL, 0.0), 1.75);
    float specBR = pow(max(lBR, 0.0), 2.4);

    float rimPower = rimSharp * (0.36 + specTL * 0.95 + specBR * 0.52)
                   + rimWide * (specTL * 0.28 + specBR * 0.14);
    half3 rimCol = half3(half(rimPower * uSpecStrength * rimMult));

    // Subtle cool-blue Apple prismatic glint along outer bevel
    half3 prismGlint = half3(
        half(rimWide * specTL * 0.04 * uSpecStrength),
        half(rimWide * specTL * 0.09 * uSpecStrength),
        half(rimWide * specTL * 0.16 * uSpecStrength)
    );

    // Finger touch luminescence
    float touchDist = length(fragCoord - uTouch);
    half touchGlow = half(exp(-touchDist / (44.0 * density)) * uTouchPower * 0.30);

    half3 outCol = rgb + half3(domeGlow) + rimCol + prismGlint + half3(touchGlow);
    return half4(clamp(outCol, half3(0.0), half3(1.0)), 1.0);
}

float softAmbientShadow(float2 fragCoord, float4 box, float radius, float density) {
    if (box.z <= 1.0 || box.w <= 1.0) return 0.0;
    float2 sp = fragCoord - (box.xy + float2(0.0, 5.0 * density));
    float d = sdRoundedBox(sp, box.zw, radius);
    if (d <= 0.0 || d > 28.0 * density) return 0.0;
    return exp(-d / (10.0 * density)) * 0.16;
}

half4 main(float2 fragCoord) {
    float density = max(uRadiiB.z, 1.0);
    float dragBoost = uRadiiB.w;

    // 1. Floating Dropdown / Right Scrubber
    if (uBox5.z > 1.0 && uBox5.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox5.xy, uBox5.zw, uRadiiB.y) <= 0.0) {
            return renderWhiteLiquidGlass(fragCoord, uBox5.xy, uBox5.zw, uRadiiB.y, 1.05, 0.70, 1.55, 1.05);
        }
    }

    // 2. Draggable Crystal Liquid Lens inside Tab Bar (pure water-droplet magnifier!)
    if (uBox1.z > 1.0 && uBox1.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox1.xy, uBox1.zw, uRadiiA.y) <= 0.0) {
            float refM = mix(1.32, 1.85, dragBoost);
            float magM = mix(1.55, 2.40, dragBoost);
            float whtM = mix(0.42, 0.14, dragBoost);
            float rimM = mix(1.22, 1.50, dragBoost);
            half4 lens = renderWhiteLiquidGlass(fragCoord, uBox1.xy, uBox1.zw, uRadiiA.y, refM, magM, whtM, rimM);
            return half4(clamp(lens.rgb + half3(half(0.06 + 0.05 * dragBoost)), half3(0.0), half3(1.0)), 1.0);
        }
    }

    // 3. Bottom Floating Tab Bar / Viewer Dock
    if (uBox0.z > 1.0 && uBox0.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox0.xy, uBox0.zw, uRadiiA.x) <= 0.0) {
            return renderWhiteLiquidGlass(fragCoord, uBox0.xy, uBox0.zw, uRadiiA.x, 1.0, 1.0, 1.0, 1.0);
        }
    }

    // 4. Detached Search Orb / Morphing Search Pill
    if (uBox2.z > 1.0 && uBox2.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox2.xy, uBox2.zw, uRadiiA.z) <= 0.0) {
            return renderWhiteLiquidGlass(fragCoord, uBox2.xy, uBox2.zw, uRadiiA.z, 1.22, 1.40, 0.92, 1.15);
        }
    }

    // 5. Top-Right Floating Pill
    if (uBox3.z > 1.0 && uBox3.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox3.xy, uBox3.zw, uRadiiA.w) <= 0.0) {
            return renderWhiteLiquidGlass(fragCoord, uBox3.xy, uBox3.zw, uRadiiA.w, 1.12, 1.20, 0.92, 1.10);
        }
    }

    // 6. Top-Left Floating Pill
    if (uBox4.z > 1.0 && uBox4.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox4.xy, uBox4.zw, uRadiiB.x) <= 0.0) {
            return renderWhiteLiquidGlass(fragCoord, uBox4.xy, uBox4.zw, uRadiiB.x, 1.12, 1.20, 0.92, 1.10);
        }
    }

    // Crisp untouched pixels outside glass + subtle Apple floating ambient shadow
    half4 base = content.eval(fragCoord);
    float sh = 0.0;
    sh = max(sh, softAmbientShadow(fragCoord, uBox0, uRadiiA.x, density));
    sh = max(sh, softAmbientShadow(fragCoord, uBox2, uRadiiA.z, density));
    sh = max(sh, softAmbientShadow(fragCoord, uBox3, uRadiiA.w, density));
    sh = max(sh, softAmbientShadow(fragCoord, uBox4, uRadiiB.x, density));
    sh = max(sh, softAmbientShadow(fragCoord, uBox5, uRadiiB.y, density));

    return half4(base.rgb * half(1.0 - sh), base.a);
}
"""

@Stable
class GlassSlotState(
    rect: Rect = Rect.Zero,
    radiusPx: Float = 0f
) {
    var rect by mutableStateOf(rect)
    var radiusPx by mutableFloatStateOf(radiusPx)

    fun clear() {
        rect = Rect.Zero
        radiusPx = 0f
    }
}

@Stable
class LiquidGlassBackdropState {
    var backdropOrigin by mutableStateOf(Offset.Zero)

    val slot0TabBar = GlassSlotState()
    val slot1Lens = GlassSlotState()
    val slot2SearchOrb = GlassSlotState()
    val slot3TopRight = GlassSlotState()
    val slot4TopLeft = GlassSlotState()
    val slot5Floating = GlassSlotState()

    var touchPosition by mutableStateOf(Offset.Zero)
    var touchPower by mutableFloatStateOf(0f)
    var lensDragBoost by mutableFloatStateOf(0f)
    var modalBlurActive by mutableStateOf(false)
}

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    return remember { LiquidGlassBackdropState() }
}

fun Modifier.registerGlassSlot(
    slot: GlassSlotState,
    cornerRadiusPx: Float? = null
): Modifier = this.onGloballyPositioned { coords ->
    val b = coords.boundsInRoot()
    slot.rect = b
    slot.radiusPx = cornerRadiusPx ?: (minOf(b.width, b.height) * 0.5f)
}

@Composable
fun Modifier.liquidGlassBackdrop(
    state: LiquidGlassBackdropState,
    config: GlassConfig
): Modifier {
    val density = LocalDensity.current.density

    val originTracker = this.onGloballyPositioned { coords ->
        state.backdropOrigin = coords.boundsInRoot().topLeft
    }

    if (!config.shaderEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return originTracker
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(LIQUID_GLASS_AGSL)
        } else null
    } ?: return originTracker

    val origin = state.backdropOrigin
    val r0 = state.slot0TabBar.rect; val rad0 = state.slot0TabBar.radiusPx
    val r1 = state.slot1Lens.rect; val rad1 = state.slot1Lens.radiusPx
    val r2 = state.slot2SearchOrb.rect; val rad2 = state.slot2SearchOrb.radiusPx
    val r3 = state.slot3TopRight.rect; val rad3 = state.slot3TopRight.radiusPx
    val r4 = state.slot4TopLeft.rect; val rad4 = state.slot4TopLeft.radiusPx
    val r5 = state.slot5Floating.rect; val rad5 = state.slot5Floating.radiusPx
    val touch = state.touchPosition
    val touchPow = state.touchPower
    val dragBoost = state.lensDragBoost
    val modalBlur = state.modalBlurActive

    return originTracker.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (modalBlur) {
                renderEffect = RenderEffect
                    .createBlurEffect(18f * density, 18f * density, android.graphics.Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
                return@graphicsLayer
            }

            fun setBox(name: String, rect: Rect) {
                if (rect.width > 2f && rect.height > 2f) {
                    val cx = rect.center.x - origin.x
                    val cy = rect.center.y - origin.y
                    shader.setFloatUniform(name, cx, cy, rect.width * 0.5f, rect.height * 0.5f)
                } else {
                    shader.setFloatUniform(name, -2000f, -2000f, 0f, 0f)
                }
            }

            setBox("uBox0", r0)
            setBox("uBox1", r1)
            setBox("uBox2", r2)
            setBox("uBox3", r3)
            setBox("uBox4", r4)
            setBox("uBox5", r5)

            shader.setFloatUniform("uRadiiA", rad0, rad1, rad2, rad3)
            shader.setFloatUniform("uRadiiB", rad4, rad5, density, dragBoost)

            shader.setFloatUniform("uTouch", touch.x - origin.x, touch.y - origin.y)
            shader.setFloatUniform("uTouchPower", touchPow)

            shader.setFloatUniform("uRefractionPx", config.refractionDp * density)
            shader.setFloatUniform("uChromaticPx", config.chromaticDp * density)
            shader.setFloatUniform("uBlurPx", config.blurDp * density)
            shader.setFloatUniform("uWhiteFrost", config.whiteFrostAlpha)
            shader.setFloatUniform("uSpecStrength", config.specularStrength)
            shader.setFloatUniform("uMagnification", config.magnification)
            shader.setFloatUniform("uBevelPx", config.bevelWidthDp * density)

            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}
