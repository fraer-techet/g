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
import com.space.gallery.data.GlassConfig

/**
 * Apple iOS 26 / iOS 27 Liquid Glass AGSL GPU Shader (Android 13+ / API 33+).
 * Renders true physical bevel refraction, RGB chromatic dispersion,
 * localized frosted blur, specular rim highlights, and touch luminescence
 * directly over live scrolling photo content in a single GPU pass.
 */
const val LIQUID_GLASS_AGSL = """
uniform shader content;

// Primary Floating Tab Bar Capsule (screen pixels)
uniform float2 uTabCenter;
uniform float2 uTabHalf;
uniform float  uTabRadius;

// Draggable Liquid Lens inside Tab Bar
uniform float2 uLensCenter;
uniform float2 uLensHalf;
uniform float  uLensRadius;

// Top Floating Header Pill
uniform float2 uTopCenter;
uniform float2 uTopHalf;
uniform float  uTopRadius;

// Interactive Touch Point & Glow Intensity
uniform float2 uTouch;
uniform float  uTouchPower;

// Real-time Optics Parameters
uniform float  uRefraction;
uniform float  uChromatic;
uniform float  uBlur;
uniform float  uTintAlpha;
uniform float  uSpecStrength;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half3 sampleFrost(float2 pos, float2 n, float edge, float blurR, float chrom) {
    float2 shift = n * (chrom * edge);
    half r = content.eval(pos - shift).r;
    half g = content.eval(pos).g;
    half b = content.eval(pos + shift).b;
    half3 centerCol = half3(r, g, b);

    if (blurR <= 0.25) {
        return centerCol;
    }

    half3 acc = centerCol * 0.28;
    acc += content.eval(pos + float2( blurR,  blurR)).rgb * 0.12;
    acc += content.eval(pos + float2(-blurR,  blurR)).rgb * 0.12;
    acc += content.eval(pos + float2( blurR, -blurR)).rgb * 0.12;
    acc += content.eval(pos + float2(-blurR, -blurR)).rgb * 0.12;
    acc += content.eval(pos + float2( blurR * 1.45, 0.0)).rgb * 0.06;
    acc += content.eval(pos + float2(-blurR * 1.45, 0.0)).rgb * 0.06;
    acc += content.eval(pos + float2(0.0,  blurR * 1.45)).rgb * 0.06;
    acc += content.eval(pos + float2(0.0, -blurR * 1.45)).rgb * 0.06;
    return acc;
}

half3 applyGlassCapsule(
    float2 fragCoord,
    float2 center,
    float2 halfSize,
    float radius,
    float refractBoost,
    float bevelWidth,
    float tintBoost
) {
    float2 p = fragCoord - center;
    float d = sdRoundedBox(p, halfSize, radius);

    float edge = smoothstep(-bevelWidth, 0.0, d);
    float2 eps = float2(1.5, 0.0);
    float2 grad = float2(
        sdRoundedBox(p + eps.xy, halfSize, radius) - sdRoundedBox(p - eps.xy, halfSize, radius),
        sdRoundedBox(p + eps.yx, halfSize, radius) - sdRoundedBox(p - eps.yx, halfSize, radius)
    );
    float2 normal = normalize(grad + float2(0.0001, 0.0001));

    // Convex lens refraction along the beveled glass edge
    float refractMag = edge * edge * uRefraction * refractBoost;
    float2 refractedPos = fragCoord - normal * refractMag;

    half3 frosted = sampleFrost(refractedPos, normal, edge, uBlur, uChromatic);

    // Subtle dark obsidian glass tint for legibility over bright photos
    half tintMix = half(clamp(uTintAlpha * tintBoost, 0.0, 0.72));
    half3 tinted = mix(frosted, half3(0.05, 0.055, 0.07), tintMix);

    // Top-left & bottom-right dual specular rim highlight (Apple Liquid Glass signature)
    float rimMask = smoothstep(-4.5, -0.4, d);
    float light1 = dot(normal, normalize(float2(-0.62, -0.78)));
    float light2 = dot(normal, normalize(float2(0.58, 0.81)));
    float spec = pow(max(light1, 0.0), 2.8) * 0.68 + pow(max(light2, 0.0), 3.6) * 0.28;
    half3 rimGlow = half3(half(rimMask * spec * uSpecStrength));

    // Internal caustic sheen near upper edge
    half topSheen = half(smoothstep(halfSize.y, -halfSize.y, p.y) * 0.055);

    // Interactive finger touch radiance
    float touchDist = length(fragCoord - uTouch);
    half touchGlow = half(exp(-touchDist / 110.0) * uTouchPower * 0.28);

    return tinted + rimGlow + half3(topSheen) + half3(touchGlow);
}

half4 main(float2 fragCoord) {
    // 1. Check Draggable Liquid Lens first (highest optical magnification)
    if (uLensHalf.x > 1.0 && uLensHalf.y > 1.0) {
        float dLens = sdRoundedBox(fragCoord - uLensCenter, uLensHalf, uLensRadius);
        if (dLens <= 0.0) {
            half3 lensCol = applyGlassCapsule(
                fragCoord, uLensCenter, uLensHalf, uLensRadius,
                1.35, 24.0, 0.55
            );
            return half4(lensCol + half3(0.045), 1.0);
        }
    }

    // 2. Check Floating Tab Bar Capsule
    if (uTabHalf.x > 1.0 && uTabHalf.y > 1.0) {
        float dTab = sdRoundedBox(fragCoord - uTabCenter, uTabHalf, uTabRadius);
        if (dTab <= 0.0) {
            half3 tabCol = applyGlassCapsule(
                fragCoord, uTabCenter, uTabHalf, uTabRadius,
                1.0, 30.0, 1.0
            );
            return half4(tabCol, 1.0);
        }
    }

    // 3. Check Top Header Floating Pill
    if (uTopHalf.x > 1.0 && uTopHalf.y > 1.0) {
        float dTop = sdRoundedBox(fragCoord - uTopCenter, uTopHalf, uTopRadius);
        if (dTop <= 0.0) {
            half3 topCol = applyGlassCapsule(
                fragCoord, uTopCenter, uTopHalf, uTopRadius,
                0.85, 24.0, 1.05
            );
            return half4(topCol, 1.0);
        }
    }

    // Outside all glass regions: crisp untouched pixels
    return content.eval(fragCoord);
}
"""

@Stable
class LiquidGlassBackdropState {
    var tabBarRect by mutableStateOf(Rect.Zero)
    var lensRect by mutableStateOf(Rect.Zero)
    var topBarRect by mutableStateOf(Rect.Zero)
    var touchPosition by mutableStateOf(Offset.Zero)
    var touchPower by mutableFloatStateOf(0f)
    var activeOverlay by mutableStateOf(false)
}

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    return remember { LiquidGlassBackdropState() }
}

/**
 * Applies the real-time AGSL Liquid Glass refraction shader directly onto the
 * underlying content layer on Android 13+ (API 33+).
 */
@Composable
fun Modifier.liquidGlassBackdrop(
    state: LiquidGlassBackdropState,
    config: GlassConfig
): Modifier {
    if (!config.shaderEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(LIQUID_GLASS_AGSL)
        } else null
    } ?: return this

    val tabRect = state.tabBarRect
    val lensRect = state.lensRect
    val topRect = state.topBarRect
    val touch = state.touchPosition
    val touchPow = state.touchPower
    val overlayOpen = state.activeOverlay

    return this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (overlayOpen) {
                renderEffect = RenderEffect
                    .createBlurEffect(28f, 28f, android.graphics.Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
                return@graphicsLayer
            }

            if (tabRect.width > 2f && tabRect.height > 2f) {
                shader.setFloatUniform("uTabCenter", tabRect.center.x, tabRect.center.y)
                shader.setFloatUniform("uTabHalf", tabRect.width * 0.5f, tabRect.height * 0.5f)
                shader.setFloatUniform("uTabRadius", tabRect.height * 0.5f)
            } else {
                shader.setFloatUniform("uTabCenter", -1000f, -1000f)
                shader.setFloatUniform("uTabHalf", 0f, 0f)
                shader.setFloatUniform("uTabRadius", 0f)
            }

            if (lensRect.width > 2f && lensRect.height > 2f) {
                shader.setFloatUniform("uLensCenter", lensRect.center.x, lensRect.center.y)
                shader.setFloatUniform("uLensHalf", lensRect.width * 0.5f, lensRect.height * 0.5f)
                shader.setFloatUniform("uLensRadius", lensRect.height * 0.5f)
            } else {
                shader.setFloatUniform("uLensCenter", -1000f, -1000f)
                shader.setFloatUniform("uLensHalf", 0f, 0f)
                shader.setFloatUniform("uLensRadius", 0f)
            }

            if (topRect.width > 2f && topRect.height > 2f) {
                shader.setFloatUniform("uTopCenter", topRect.center.x, topRect.center.y)
                shader.setFloatUniform("uTopHalf", topRect.width * 0.5f, topRect.height * 0.5f)
                shader.setFloatUniform("uTopRadius", topRect.height * 0.5f)
            } else {
                shader.setFloatUniform("uTopCenter", -1000f, -1000f)
                shader.setFloatUniform("uTopHalf", 0f, 0f)
                shader.setFloatUniform("uTopRadius", 0f)
            }

            shader.setFloatUniform("uTouch", touch.x, touch.y)
            shader.setFloatUniform("uTouchPower", touchPow)
            shader.setFloatUniform("uRefraction", config.refraction)
            shader.setFloatUniform("uChromatic", config.chromatic)
            shader.setFloatUniform("uBlur", config.blurAmount)
            shader.setFloatUniform("uTintAlpha", config.tintAlpha)
            shader.setFloatUniform("uSpecStrength", config.specularStrength)

            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}
