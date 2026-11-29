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
 * True Apple iOS 26 / iOS 27 Liquid Glass AGSL GPU Shader (Android 13+ / API 33+).
 *
 * Key upgrades over basic frosted blur:
 * 1. Density-scaled physical convex lens bevel (22-28dp optical rim on high-DPI displays).
 * 2. Snell-like edge bending + subtle center magnification so photos physically warp & flow
 *    inside every floating capsule, orb, lens, and dropdown menu.
 * 3. Bold RGB spectral chromatic dispersion along curved bevel edges.
 * 4. Crystal vibrancy & contrast boost (Apple vibrant glass) instead of muddy grey blur.
 * 5. Dual Fresnel specular rim highlights + internal caustics + floating 3D ambient shadow.
 * 6. 6 simultaneous independent glass shapes (Tab Bar, Draggable Lens, Search Orb,
 *    Top Right Pill, Top Left Pill, Dropdown / Scrubber) with exact backdrop-relative coords.
 */
const val LIQUID_GLASS_AGSL = """
uniform shader content;

// 6 glass slots: xy = center (px), zw = halfSize (px)
uniform float4 uBox0; // Floating Tab Bar (or Viewer Bottom Dock)
uniform float4 uBox1; // Draggable Magnifying Liquid Lens (highest optical priority)
uniform float4 uBox2; // Floating Search Orb / Morphing Search Bar
uniform float4 uBox3; // Top-Right Floating Pill (Menu / Optics / Grid)
uniform float4 uBox4; // Top-Left Floating Pill (Back / Category / Status)
uniform float4 uBox5; // Floating Dropdown Menu OR Right-Edge Glass Scrubber

// Corner radii (px)
uniform float4 uRadiiA; // r0, r1, r2, r3
uniform float4 uRadiiB; // r4, r5, uDensity, uLensDragBoost

// Interactive touch luminescence
uniform float2 uTouch;
uniform float  uTouchPower;

// Real-time optical uniforms (already multiplied by density where in px)
uniform float  uRefractionPx;
uniform float  uChromaticPx;
uniform float  uBlurPx;
uniform float  uTintAlpha;
uniform float  uSpecStrength;
uniform float  uMagnification;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half3 boostVibrance(half3 c, float sat) {
    half luma = dot(c, half3(0.299, 0.587, 0.114));
    return clamp(mix(half3(luma), c, half(sat)), half3(0.0), half3(1.0));
}

half3 sampleDispersedGlass(float2 pos, float2 n, float edgeCurve, float blurR, float chromPx) {
    // Spectral RGB dispersion strongest on the curved bevel edge
    float2 disp = n * (chromPx * edgeCurve);
    half r = content.eval(pos - disp).r;
    half g = content.eval(pos).g;
    half b = content.eval(pos + disp).b;
    half3 sharp = half3(r, g, b);

    if (blurR <= 0.35) {
        return sharp;
    }

    // Light crystal-clear micro-frost (preserves refracted photo shapes cleanly!)
    half3 acc = sharp * half(0.42);
    acc += content.eval(pos + float2( blurR,  blurR * 0.6)).rgb * half(0.10);
    acc += content.eval(pos + float2(-blurR,  blurR * 0.6)).rgb * half(0.10);
    acc += content.eval(pos + float2( blurR, -blurR * 0.6)).rgb * half(0.10);
    acc += content.eval(pos + float2(-blurR, -blurR * 0.6)).rgb * half(0.10);
    acc += content.eval(pos + float2(0.0,  blurR * 1.2)).rgb * half(0.09);
    acc += content.eval(pos + float2(0.0, -blurR * 1.2)).rgb * half(0.09);
    return acc;
}

half4 renderLiquidGlass(
    float2 fragCoord,
    float2 center,
    float2 halfSize,
    float radius,
    float refractMult,
    float magMult,
    float tintMult,
    float rimMult
) {
    float density = max(uRadiiB.z, 1.0);
    float2 p = fragCoord - center;
    float d = sdRoundedBox(p, halfSize, radius);

    // Physical curved bevel width (scales with DPI & pill thickness)
    float minHalf = min(halfSize.x, halfSize.y);
    float bevelPx = min(minHalf * 0.92, 24.0 * density);

    // 0.0 at outer boundary, 1.0 in inner dome
    float t = clamp(-d / max(bevelPx, 1.0), 0.0, 1.0);
    // Steep convex water-lens profile near the rim
    float edgeCurve = pow(1.0 - t, 2.15);

    // Smooth SDF surface normal
    float epsPx = 1.5 * density;
    float2 eps = float2(epsPx, 0.0);
    float2 grad = float2(
        sdRoundedBox(p + eps.xy, halfSize, radius) - sdRoundedBox(p - eps.xy, halfSize, radius),
        sdRoundedBox(p + eps.yx, halfSize, radius) - sdRoundedBox(p - eps.yx, halfSize, radius)
    );
    float2 normal = normalize(grad + float2(0.0001, 0.0001));

    // Optical refraction: strong edge bending + gentle center lens magnification
    float refractMag = edgeCurve * uRefractionPx * refractMult;
    float2 magnifiedOffset = p * (uMagnification * magMult);
    float2 refractedPos = fragCoord - normal * refractMag - magnifiedOffset;

    half3 glassRgb = sampleDispersedGlass(
        refractedPos,
        normal,
        edgeCurve,
        uBlurPx * (refractMult > 1.2 ? 0.45 : 1.0),
        uChromaticPx * refractMult
    );

    // Apple vibrant crystal saturation boost + gentle luminance lift on dark areas
    glassRgb = boostVibrance(glassRgb, 1.26);

    // Subtle dark obsidian tint so white Apple icons always stay crisp over bright photos
    half tintMix = half(clamp(uTintAlpha * tintMult, 0.0, 0.65));
    glassRgb = mix(glassRgb, half3(0.05, 0.06, 0.09), tintMix);

    // Subtle top-to-bottom internal liquid sheen
    float verticalGrad = clamp(1.0 - ((p.y + halfSize.y) / max(halfSize.y * 2.0, 1.0)), 0.0, 1.0);
    half innerSheen = half(pow(verticalGrad, 2.2) * 0.11 * uSpecStrength);

    // Dual curved Fresnel specular rim (signature iOS 26 / iOS 27 Liquid Glass edge!)
    float rimSharp = smoothstep(-2.2 * density, -0.25 * density, d);
    float rimSoft = smoothstep(-8.0 * density, -0.6 * density, d);
    float lightTL = dot(normal, normalize(float2(-0.55, -0.83)));
    float lightBR = dot(normal, normalize(float2(0.55, 0.83)));

    float specTop = pow(max(lightTL, 0.0), 1.9);
    float specBot = pow(max(lightBR, 0.0), 2.8);

    // Crisp hairline rim all around + bright curved specular arcs at TL and BR
    float rimPower = rimSharp * (0.24 + specTop * 0.88 + specBot * 0.42)
                   + rimSoft * (specTop * 0.24 + specBot * 0.10);
    half3 rimHighlight = half3(half(rimPower * uSpecStrength * rimMult));

    // Slight cool/warm prismatic tint right on the bevel caustic
    half3 prismCaustic = half3(
        half(rimSoft * specTop * 0.06 * uSpecStrength),
        half(rimSoft * specTop * 0.08 * uSpecStrength),
        half(rimSoft * specTop * 0.14 * uSpecStrength)
    );

    // Interactive finger touch glow inside the glass
    float touchDist = length(fragCoord - uTouch);
    half touchGlow = half(exp(-touchDist / (42.0 * density)) * uTouchPower * 0.34);

    half3 finalCol = glassRgb + half3(innerSheen) + rimHighlight + prismCaustic + half3(touchGlow);
    return half4(clamp(finalCol, half3(0.0), half3(1.0)), 1.0);
}

float contactShadow(float2 fragCoord, float4 box, float radius, float density) {
    if (box.z <= 1.0 || box.w <= 1.0) return 0.0;
    float2 sp = fragCoord - (box.xy + float2(0.0, 4.5 * density));
    float d = sdRoundedBox(sp, box.zw, radius);
    if (d <= 0.0) return 0.0;
    return exp(-d / (11.0 * density)) * 0.44;
}

half4 main(float2 fragCoord) {
    float density = max(uRadiiB.z, 1.0);
    float dragBoost = uRadiiB.w;

    // Priority 1: Floating Dropdown Menu / Right-Edge Scrubber (topmost optical layer)
    if (uBox5.z > 1.0 && uBox5.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox5.xy, uBox5.zw, uRadiiB.y) <= 0.0) {
            return renderLiquidGlass(fragCoord, uBox5.xy, uBox5.zw, uRadiiB.y, 1.05, 0.75, 1.35, 1.05);
        }
    }

    // Priority 2: Draggable Crystal Liquid Lens inside Tab Bar
    if (uBox1.z > 1.0 && uBox1.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox1.xy, uBox1.zw, uRadiiA.y) <= 0.0) {
            float refractM = mix(1.28, 1.72, dragBoost);
            float magM = mix(1.45, 2.25, dragBoost);
            float tintM = mix(0.45, 0.18, dragBoost);
            float rimM = mix(1.18, 1.45, dragBoost);
            half4 lens = renderLiquidGlass(fragCoord, uBox1.xy, uBox1.zw, uRadiiA.y, refractM, magM, tintM, rimM);
            return half4(clamp(lens.rgb + half3(half(0.055 + 0.04 * dragBoost)), half3(0.0), half3(1.0)), 1.0);
        }
    }

    // Priority 3: Bottom Floating Tab Bar (or Viewer Action Dock)
    if (uBox0.z > 1.0 && uBox0.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox0.xy, uBox0.zw, uRadiiA.x) <= 0.0) {
            return renderLiquidGlass(fragCoord, uBox0.xy, uBox0.zw, uRadiiA.x, 1.0, 1.0, 1.0, 1.0);
        }
    }

    // Priority 4: Detached Floating Search Orb / Morphing Search Capsule
    if (uBox2.z > 1.0 && uBox2.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox2.xy, uBox2.zw, uRadiiA.z) <= 0.0) {
            return renderLiquidGlass(fragCoord, uBox2.xy, uBox2.zw, uRadiiA.z, 1.18, 1.35, 0.90, 1.12);
        }
    }

    // Priority 5: Top-Right Floating Pill
    if (uBox3.z > 1.0 && uBox3.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox3.xy, uBox3.zw, uRadiiA.w) <= 0.0) {
            return renderLiquidGlass(fragCoord, uBox3.xy, uBox3.zw, uRadiiA.w, 1.08, 1.15, 0.92, 1.08);
        }
    }

    // Priority 6: Top-Left Floating Pill
    if (uBox4.z > 1.0 && uBox4.w > 1.0) {
        if (sdRoundedBox(fragCoord - uBox4.xy, uBox4.zw, uRadiiB.x) <= 0.0) {
            return renderLiquidGlass(fragCoord, uBox4.xy, uBox4.zw, uRadiiB.x, 1.08, 1.15, 0.92, 1.08);
        }
    }

    // Outside all glass pills: crisp untouched pixels + soft 3D floating drop shadow beneath pills
    half4 base = content.eval(fragCoord);
    float sh = 0.0;
    sh = max(sh, contactShadow(fragCoord, uBox0, uRadiiA.x, density));
    sh = max(sh, contactShadow(fragCoord, uBox2, uRadiiA.z, density));
    sh = max(sh, contactShadow(fragCoord, uBox3, uRadiiA.w, density));
    sh = max(sh, contactShadow(fragCoord, uBox4, uRadiiB.x, density));
    sh = max(sh, contactShadow(fragCoord, uBox5, uRadiiB.y, density));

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

    // Read snapshot states so graphicsLayer invalidates cleanly at 120 FPS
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
                    .createBlurEffect(22f * density, 22f * density, android.graphics.Shader.TileMode.CLAMP)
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
            shader.setFloatUniform("uTintAlpha", config.tintAlpha)
            shader.setFloatUniform("uSpecStrength", config.specularStrength)
            shader.setFloatUniform("uMagnification", config.magnification)

            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}
