#version 150

uniform float Age;
uniform float Reveal;
uniform float Layer;
uniform float Reflect;
uniform vec3 Eye;

in vec2 wall;
in vec3 vLocalPos;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// Seamless periodic 2D value noise along cylinder circumference.
float pnoise(vec2 p, float periodX) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float x0 = mod(i.x, periodX);
    float x1 = mod(i.x + 1.0, periodX);
    float a = hash21(vec2(x0, i.y));
    float b = hash21(vec2(x1, i.y));
    float c = hash21(vec2(x0, i.y + 1.0));
    float d = hash21(vec2(x1, i.y + 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// Band-limited octave: averages smoothly to 0.5 before shrinking below ~2 pixels (zero moire).
float bandNoise(vec2 uv, float periodX, float freqY, float pxWorld, float circum) {
    float lambda = circum / periodX;
    float keep = 1.0 - smoothstep(0.45 * lambda, lambda, 2.0 * pxWorld);
    if (keep <= 0.001) return 0.5;
    return mix(0.5, pnoise(vec2(uv.x * periodX, uv.y * freqY), periodX), keep);
}

void main() {
    float localY = vLocalPos.y;
    if (Reflect > 0.5 && localY < -0.02) discard;

    float h = clamp(localY / 200.0, 0.0, 1.0);
    float t = Age * 0.013;
    float circum = 792.0 + Layer * 38.0;

    // Seam-safe screen-space footprint for anti-aliasing.
    float du = min(fwidth(wall.x), fwidth(fract(wall.x + 0.5)));
    float px = max(du * circum, fwidth(localY));

    // Proximity cloud-sea parting: when the player approaches the boundary, clouds part to both sides!
    vec2 toPix = vLocalPos.xz - Eye.xz;
    float eyeDist = length(toPix);
    float prox = (Reflect < 0.5) ? (1.0 - smoothstep(4.0, 28.0, eyeDist)) : 0.0;
    vec2 radDir = normalize(vLocalPos.xz);
    vec2 tanDir = vec2(-radDir.y, radDir.x);
    float signedSide = dot(toPix, tanDir);
    float sidePush = (signedSide >= 0.0 ? 1.0 : -1.0) * prox * prox * 0.036;
    float heightMask = 1.0 - smoothstep(10.0, 42.0, max(0.0, localY - Eye.y));
    float partFade = mix(1.0, 0.16 + 0.84 * smoothstep(2.5, 16.0, abs(signedSide)), prox * heightMask);

    float drift = (Layer == 0.0 ? 0.0038 : (Layer == 1.0 ? -0.0028 : 0.0018)) * t;
    float u = fract(wall.x + drift + Layer * 0.317 + sidePush);

    // Gentle low-frequency warp for silky aurora curtains + billowing lower cloud-sea.
    float warp = (bandNoise(vec2(u, h * 0.65 - t * 0.07), 10.0, 1.6, px, circum) - 0.5) * 0.048;
    float uw = fract(u + warp);

    // Vertical aurora curtains (blue, violet, gold — 60% macro calm starry backdrop).
    float n1 = bandNoise(vec2(uw, h * 0.42 - t * 0.04), 16.0, 1.3, px, circum);
    float n2 = bandNoise(vec2(uw + 0.14, h * 0.85 - t * 0.08), 32.0, 2.0, px, circum);
    float n3 = bandNoise(vec2(uw - 0.25, h * 1.30 + t * 0.05), 60.0, 2.8, px, circum);
    float curtain = n1 * 0.55 + n2 * 0.31 + n3 * 0.14;
    float rays = smoothstep(0.36, 0.80, curtain);
    float brightCore = pow(smoothstep(0.54, 0.88, curtain), 1.9);

    // Billowing pink-violet sunset cloud-sea (彩霞云雾) wrapping the lower-mid perimeter.
    float c1 = bandNoise(vec2(fract(u - t * 0.002), h * 2.6 + 0.1), 14.0, 2.8, px, circum);
    float c2 = bandNoise(vec2(fract(uw + 0.37), h * 4.8 - t * 0.03), 28.0, 4.5, px, circum);
    float cloudBand = smoothstep(0.46, 0.04, h) * smoothstep(-0.01, 0.05, h);
    float cloudDensity = smoothstep(0.30, 0.76, c1 * 0.62 + c2 * 0.38) * cloudBand;
    // Slight edge thickening as clouds pile up to the left & right when parted!
    float partRim = smoothstep(4.0, 14.0, abs(signedSide)) * (1.0 - smoothstep(14.0, 26.0, abs(signedSide))) * prox * heightMask;
    cloudDensity = min(1.0, cloudDensity * (1.0 + partRim * 0.55));

    // Organic wavy top fadeout.
    float topNoise = 0.72 + 0.18 * (bandNoise(vec2(u, t * 0.05), 12.0, 1.0, px, circum) - 0.5);
    float topFade = 1.0 - smoothstep(topNoise - 0.36, topNoise + 0.08, h);
    float botLift = smoothstep(-0.005, 0.07, h);

    // Soft glowing mist waterline (replaces harsh hard ring).
    float waterDist = abs(localY - 0.15);
    float waterline = (Layer < 0.5) ? exp(-waterDist * waterDist * 0.22) * 0.48 : 0.0;

    // Gentle golden-violet ribbon flowing across the mid-sky.
    float waveY = 0.30 + 0.07 * sin(wall.x * 6.2831853 * 3.0 - t * 0.45 + Layer * 2.1)
                       + 0.03 * sin(wall.x * 6.2831853 * 5.0 + t * 0.32);
    float ribbon = exp(-abs(h - waveY) * 24.0) * (0.45 + 0.55 * n1) * (Layer < 1.5 ? 0.28 : 0.12);

    // Reveal sweep from shrine around both flanks.
    float sweep = Reveal * 1.08 - 0.04;
    float open = smoothstep(abs(fract(wall.x + 0.5) - 0.5) * 2.0 - 0.04,
                            abs(fract(wall.x + 0.5) - 0.5) * 2.0 + 0.04, sweep);

    // 6:3:1 Palette: deep indigo-violet aurora + golden highlights + rose-sakura sunset clouds.
    vec3 deepBlue = vec3(0.11, 0.18, 0.62);
    vec3 violet   = vec3(0.42, 0.26, 0.84);
    vec3 goldTint = vec3(0.95, 0.74, 0.42);
    vec3 cloudPink = vec3(0.88, 0.50, 0.76);
    vec3 cloudLav  = vec3(0.56, 0.36, 0.78);

    float shift = bandNoise(vec2(fract(wall.x + 0.19), 0.25 + t * 0.025), 6.0, 1.0, px, circum);
    vec3 auroraCol = mix(violet, deepBlue, smoothstep(0.15, 0.75, h));
    auroraCol = mix(auroraCol, goldTint, smoothstep(0.58, 0.90, shift) * 0.42 + ribbon * 0.55);
    vec3 cloudCol = mix(cloudLav, cloudPink, smoothstep(0.28, 0.74, c1));
    cloudCol = mix(cloudCol, goldTint, smoothstep(0.65, 0.92, c2) * 0.32);

    float layerWeight = (Layer == 0.0 ? 0.36 : (Layer == 1.0 ? 0.25 : 0.16));
    float auroraAlpha = (rays * layerWeight + brightCore * 0.15 + ribbon * 0.32) * topFade * botLift;
    float cloudAlpha = cloudDensity * (Layer == 0.0 ? 0.46 : (Layer == 1.0 ? 0.32 : 0.18));

    float totalAlpha = (auroraAlpha + cloudAlpha + waterline) * open * partFade;
    if (Reflect > 0.5) totalAlpha *= 0.62;
    if (totalAlpha < 0.006) discard;

    vec3 rgb = mix(auroraCol, cloudCol, clamp(cloudAlpha / max(auroraAlpha + cloudAlpha, 0.001), 0.0, 1.0));
    rgb = mix(rgb, vec3(0.98, 0.90, 0.96), min(0.60, brightCore * 0.35 + waterline * 0.55));
    fragColor = vec4(rgb, min(0.84, totalAlpha));
}
