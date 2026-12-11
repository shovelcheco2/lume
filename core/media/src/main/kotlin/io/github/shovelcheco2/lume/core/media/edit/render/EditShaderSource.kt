package io.github.shovelcheco2.lume.core.media.edit.render

/**
 * The AGSL program. Order: neighborhood (noise reduction, sharpening, definition), filter look blended by intensity,
 * white balance and exposure in linear light, the tone curve (with brilliance reading the local mean), saturation,
 * vibrance, vignette. tone() and applyLuma() mirror [ToneParams]; lookColor() and the color steps mirror [EditPixel].
 */
internal const val EDIT_SHADER_SOURCE = """
uniform shader content;
uniform shader detailBase;
uniform shader toneBase;

uniform float2 iSize;
uniform float2 detailScale;
uniform float2 toneScale;
// sharpen, definition, noise, hasBase
uniform float4 spatial;
uniform float smallRadius;
uniform float3 wbR;
uniform float3 wbG;
uniform float3 wbB;
uniform float exposure;
// brilliance, highlights, shadows, contrast
uniform float4 toneA;
// brightness, blackPoint
uniform float2 toneB;
// saturation, vibrance
uniform float2 colorAdj;
uniform float vignette;
uniform float4 lookToneA;
uniform float2 lookToneB;
uniform float3 lookGain;
// saturation, mono, amount
uniform float3 lookColor;
uniform float3 lookMonoMix;
uniform float3 lookTint;
uniform float3 lookShadowTint;

const float3 W = float3(0.2126, 0.7152, 0.0722);

float luma(float3 c) { return dot(c, W); }

float3 fetch(float2 p) {
    half4 c = content.eval(p);
    return float3(c.rgb) / max(float(c.a), 0.0001);
}

float tone(float L, float Lm, float4 a, float2 b) {
    float y = L;
    float br = a.x;
    if (br != 0.0) {
        float dark = 1.0 - smoothstep(0.0, 0.55, Lm);
        float bright = smoothstep(0.45, 1.0, Lm);
        float c = clamp(y, 0.0, 1.0);
        y += br * (dark * (br > 0.0 ? 0.35 * sqrt(c) * (1.0 - c) : 0.28 * c) - 0.18 * bright * (br > 0.0 ? y : 1.0 - y));
        y += 0.2 * br * (L - Lm);
    }
    float hl = a.y;
    if (hl != 0.0) {
        float w = smoothstep(0.4, 1.0, y);
        y += hl * 0.32 * w * (hl < 0.0 ? y : 1.0 - y);
    }
    float sh = a.z;
    if (sh != 0.0) {
        float w = 1.0 - smoothstep(0.0, 0.6, y);
        float c = clamp(y, 0.0, 1.0);
        y += sh * 0.45 * w * (sh > 0.0 ? sqrt(c) * (1.0 - c) : c);
    }
    y = clamp(y, 0.0, 1.0);
    float co = a.w;
    if (co > 0.0) {
        y += (y * y * (3.0 - 2.0 * y) - y) * 0.75 * co;
    } else if (co < 0.0) {
        y += ((0.5 + (y - 0.5) * 0.65) - y) * -co;
    }
    if (b.x != 0.0) y = pow(clamp(y, 0.0, 1.0), exp2(-0.7 * b.x));
    if (b.y > 0.0) {
        float k = 0.15 * b.y;
        y = max(y - k, 0.0) / (1.0 - k);
    } else if (b.y < 0.0) {
        float k = 0.1 * -b.y;
        y = k + y * (1.0 - k);
    }
    return y;
}

float3 applyLuma(float3 c, float from, float to) {
    float k = smoothstep(0.0, 0.04, from);
    float3 add = c + (to - from);
    float3 r = mix(add, c * (to / max(from, 0.0001)), k);
    if (to >= 1.0) return float3(1.0);
    float m = max(r.r, max(r.g, r.b));
    if (m > 1.0) r = to + (r - to) * ((1.0 - to) / (m - to));
    return r;
}

float shoulder(float x) {
    return x <= 0.8 ? x : 0.8 + 0.2 * (1.0 - exp(-(x - 0.8) / 0.2));
}

half4 main(float2 p) {
    half4 src = content.eval(p);
    float alpha = float(src.a);
    float3 c = float3(src.rgb) / max(alpha, 0.0001);
    float L0 = luma(c);

    if (spatial.x > 0.0 || spatial.z > 0.0) {
        float3 blur = c * 4.0;
        float wsum = 4.0;
        float3 bil = c * 4.0;
        float bsum = 4.0;
        for (int i = 0; i < 8; i++) {
            float ang = float(i) * 0.7853982;
            float2 o = floor(float2(cos(ang), sin(ang)) * 1.4142 + 0.5);
            float w = 2.0 - abs(o.x * o.y);
            float3 s = fetch(p + o * smallRadius);
            blur += s * w;
            wsum += w;
            float3 d = s - c;
            float wb = w * exp(-dot(d, d) * 78.0);
            bil += s * wb;
            bsum += wb;
        }
        blur /= wsum;
        c = mix(c, bil / bsum, spatial.z);
        float detail = clamp(luma(c) - luma(blur), -0.15, 0.15);
        c += spatial.x * detail;
    }

    if (spatial.y > 0.0 && spatial.w > 0.0) {
        float Lm = float(detailBase.eval(p * detailScale).r);
        float L = luma(c);
        float mid = 4.0 * L * (1.0 - L) + 0.25;
        c = applyLuma(c, L, clamp(L + spatial.y * mid * (L - Lm), 0.0, 1.0));
    }

    if (lookColor.z > 0.0) {
        float3 f = c * lookGain;
        if (lookColor.y > 0.0) f = float3(dot(f, lookMonoMix));
        float lf = luma(f);
        float lt = tone(lf, lf, lookToneA, lookToneB);
        f = applyLuma(f, lf, lt);
        f = lt + (f - lt) * lookColor.x;
        float dark = 1.0 - lt;
        f += lookTint * smoothstep(0.0, 0.4, lt) + lookShadowTint * (dark * dark * dark);
        c = mix(c, clamp(f, 0.0, 1.0), lookColor.z);
    }

    // Skipped when neutral: the half-precision round trip through linear would cost a little banding.
    if (exposure != 1.0 || wbR.x != 1.0 || wbG.y != 1.0 || wbB.z != 1.0) {
        float3 lin = float3(toLinearSrgb(half3(clamp(c, 0.0, 1.0))));
        lin = float3(dot(wbR, lin), dot(wbG, lin), dot(wbB, lin)) * exposure;
        if (exposure > 1.0) {
            float3 s = float3(shoulder(lin.r), shoulder(lin.g), shoulder(lin.b));
            lin = mix(lin, s, clamp((exposure - 1.0) * 4.0, 0.0, 1.0));
        }
        c = float3(fromLinearSrgb(half3(clamp(lin, 0.0, 1.0))));
    }

    float L1 = luma(c);
    float Lm = L1;
    if (spatial.w > 0.0 && toneA.x != 0.0) Lm = clamp(float(toneBase.eval(p * toneScale).r) + (L1 - L0), 0.0, 1.0);
    c = applyLuma(c, L1, tone(L1, Lm, toneA, toneB));

    float L = luma(c);
    c = L + (c - L) * colorAdj.x;
    if (colorAdj.y != 0.0) {
        float hi = max(c.r, max(c.g, c.b));
        float lo = min(c.r, min(c.g, c.b));
        float sat = hi - lo;
        float skin = 0.0;
        if (c.r >= c.g && c.g >= c.b && sat > 0.0) {
            float h = (c.g - c.b) / sat;
            skin = clamp(1.0 - abs(h - 0.5) * 2.0, 0.0, 1.0);
        }
        float amt = colorAdj.y > 0.0
            ? 1.2 * colorAdj.y * (1.0 - sat) * (1.0 - sat) * (1.0 - 0.7 * skin)
            : 0.8 * colorAdj.y * (1.0 - 0.5 * sat);
        L = luma(c);
        c = L + (c - L) * (1.0 + amt);
    }

    if (vignette != 0.0) {
        float r = length((p / iSize - 0.5) * 2.0) * 0.7071;
        float f = smoothstep(0.25, 1.0, r);
        if (vignette > 0.0) c *= 1.0 - 0.8 * vignette * f;
        else c = mix(c, float3(1.0), -vignette * 0.55 * f);
    }

    c = clamp(c, 0.0, 1.0);
    return half4(half3(c * alpha), half(alpha));
}
"""
