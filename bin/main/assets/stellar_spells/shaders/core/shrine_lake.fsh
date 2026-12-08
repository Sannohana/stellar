#version 150

uniform float Age;
uniform float Surface;
uniform vec3 Eye;
uniform vec4 Ripple0;
uniform vec4 Ripple1;
uniform vec4 Ripple2;
uniform vec4 Ripple3;
uniform vec4 Ripple4;
uniform vec4 Ripple5;
uniform vec4 Ripple6;
uniform vec4 Ripple7;

in vec3 local;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// Band-limited smooth sky aurora (zero horizon moire).
vec3 curtains(vec3 dir, float t) {
    vec2 rawP = dir.xz / max(0.18, dir.y + 0.22);
    vec2 p = clamp(rawP, -12.0, 12.0);
    float deriv = max(length(dFdx(p)), length(dFdy(p)));
    float fineKeep = 1.0 - smoothstep(0.08, 0.45, deriv);

    float bend = 0.34 * sin(p.x * 1.4 + t * 0.11) + 0.16 * sin(p.x * 2.9 - t * 0.07);
    float d = p.y * 0.72 + p.x * 0.42 - bend;
    float rayN = vnoise(vec2(p.x * 3.8 + t * 0.08, d * 0.9));
    float fineN = mix(0.5, vnoise(vec2(p.x * 9.5 - t * 0.10, d * 1.6)), fineKeep);
    float ray = 0.45 + 0.55 * smoothstep(0.25, 0.85, rayN * 0.65 + fineN * 0.35);

    float teal   = exp(-abs(d + 0.36) * 4.8) + 0.22 * exp(-abs(d + 0.36) * 1.5);
    float violet = exp(-abs(d - 0.82) * 5.2) + 0.20 * exp(-abs(d - 0.82) * 1.7);
    float pink   = exp(-abs(d + 1.35) * 4.6) * 0.65;
    float horizon = smoothstep(0.02, 0.26, dir.y);
    return horizon * ray * (teal * vec3(0.14, 0.74, 0.68)
                          + violet * vec3(0.42, 0.26, 0.78)
                          + pink * vec3(0.84, 0.45, 0.72));
}

// Accumulate expanding concentric ripple normal offset + highlight crest.
void addRipple(vec4 rip, vec2 p, inout vec2 grad, inout float crest) {
    if (rip.w <= 0.001) return;
    float dt = Age - rip.z;
    if (dt <= 0.0 || dt > 58.0) return;
    vec2 diff = p - rip.xy;
    float dist = length(diff);
    float radius = dt * 0.24;
    float band = dist - radius;
    float env = exp(-band * band * 0.95) * (1.0 - dt / 58.0) * rip.w;
    if (env < 0.003) return;
    float phase = band * 4.2;
    float slope = cos(phase) * env * 0.14;
    vec2 dir = diff / max(dist, 0.001);
    grad += dir * slope;
    crest += max(0.0, sin(phase)) * env * 0.55;
}

void main() {
    float t = Age * 0.05;
    if (Surface < 0.5) {
        vec3 glow = curtains(normalize(local), t);
        float alpha = clamp(max(glow.r, max(glow.g, glow.b)), 0.0, 0.86);
        fragColor = vec4(glow / max(alpha, 0.001), alpha);
        return;
    }

    vec2 p = local.xz;
    vec3 view = normalize(Eye - local);
    float detail = 1.0 - smoothstep(0.10, 0.75, max(length(dFdx(p)), length(dFdy(p))));

    // Calm starlit mirror waves (gentler so reflections read crisply).
    float w = sin(dot(p, vec2(0.24, 0.38)) + t * 0.58 + 0.6 * sin(p.x * 0.11));
    float s = sin(dot(p, vec2(-0.48, 0.27)) - t * 0.46 + 0.7 * cos(p.y * 0.08));
    float ripple = sin(dot(p, vec2(0.75, 1.32)) + 1.2 * w + t * 0.88) * detail;

    vec2 ripGrad = vec2(0.0);
    float ripCrest = 0.0;
    addRipple(Ripple0, p, ripGrad, ripCrest);
    addRipple(Ripple1, p, ripGrad, ripCrest);
    addRipple(Ripple2, p, ripGrad, ripCrest);
    addRipple(Ripple3, p, ripGrad, ripCrest);
    addRipple(Ripple4, p, ripGrad, ripCrest);
    addRipple(Ripple5, p, ripGrad, ripCrest);
    addRipple(Ripple6, p, ripGrad, ripCrest);
    addRipple(Ripple7, p, ripGrad, ripCrest);

    vec3 n = normalize(vec3(0.028 * w + 0.015 * ripple + ripGrad.x, 1.0, 0.024 * s - 0.013 * ripple + ripGrad.y));
    vec3 reflected = reflect(-view, n);

    // Depth tint: shallower luminous aqua-teal near bridge & shrine island, deep sapphire outward.
    float bridgeDist = length(vec2(max(0.0, abs(p.x) - 5.5), max(0.0, max(-p.y, p.y - 84.0))));
    float shrineDist = max(0.0, length((p - vec2(0.0, 104.0)) * vec2(0.82, 1.0)) - 26.0);
    float shallow = max(exp(-bridgeDist * 0.075), exp(-shrineDist * 0.055));

    vec2 bed = p - view.xz * (2.2 / max(0.45, view.y)) + 0.14 * vec2(w, s);
    float shoal = 0.5 + 0.5 * sin(bed.x * 0.11 + sin(bed.y * 0.16)) * cos(bed.y * 0.10 + bed.x * 0.05);
    float net = sin(bed.x * 0.96 + 0.85 * sin(bed.y * 0.78 + t * 0.28))
              + cos(bed.y * 0.92 + sin(bed.x * 0.84 - t * 0.24));
    float caustic = exp(-abs(net) * 7.5) * detail * (0.28 + 0.72 * max(shoal, shallow));

    vec3 outerDeep = vec3(0.010, 0.024, 0.078);
    vec3 innerTeal = vec3(0.022, 0.145, 0.235);
    vec3 deep = mix(outerDeep, innerTeal, clamp(shallow * 0.72 + shoal * 0.26, 0.0, 1.0));
    deep += caustic * vec3(0.065, 0.20, 0.24);

    // Warm lantern glow pools on the water along bridge edges and shrine front.
    float bridgeWarm = exp(-pow(abs(p.x) - 5.2, 2.0) * 0.09)
                     * smoothstep(-4.0, 4.0, p.y) * smoothstep(84.0, 74.0, p.y)
                     * (0.55 + 0.45 * cos(p.y * 0.3927));
    float shrineWarm = exp(-length(p - vec2(0.0, 88.0)) * 0.065);
    deep += (bridgeWarm * 0.17 + shrineWarm * 0.19) * vec3(1.0, 0.68, 0.30);

    // Soft rose-violet cloud waterline glow at boundary (r ≈ 126) & shoreline halo.
    float rad = length(p);
    float wallRing = exp(-pow(rad - 126.0, 2.0) * 0.08) * (0.55 + 0.45 * sin(Age * 0.03 + atan(p.y, p.x) * 5.0));
    float shoreRing = exp(-pow(shrineDist - 1.5, 2.0) * 0.42) * 0.30;

    // Fresnel: steep downward view reveals underwater counter-rotating golden gears & koi; grazing becomes crisp mirror.
    float rim = pow(1.0 - max(dot(view, n), 0.0), 2.5);
    vec3 sheen = mix(vec3(0.025, 0.055, 0.15), vec3(0.14, 0.16, 0.34), rim)
               + curtains(reflected, t) * 0.72;
    vec3 water = mix(deep, sheen, 0.16 + 0.68 * rim);

    // Blue-gold wave sparkle + interactive ripple crests.
    float spark = pow(max(0.0, dot(reflected, normalize(vec3(-0.36, 0.62, 0.70)))), 60.0);
    float goldFleck = pow(max(0.0, dot(reflected, normalize(vec3(0.18, 0.78, 0.60)))), 96.0);
    water += spark * (0.28 + 0.72 * detail) * vec3(0.46, 0.68, 0.92);
    water += goldFleck * (0.35 + 0.65 * detail) * vec3(1.0, 0.80, 0.44) * 0.85;
    water += ripCrest * vec3(0.62, 0.86, 1.0);
    water += wallRing * vec3(0.84, 0.52, 0.82) * 0.48 + shoreRing * vec3(0.45, 0.78, 0.88);

    // Subtle sunset-violet mist hugging the far perimeter.
    float mistDist = smoothstep(58.0, 148.0, rad);
    float mistNoise = vnoise(p * 0.030 + vec2(t * 0.04, -t * 0.025));
    water = mix(water, vec3(0.14, 0.12, 0.26), mistDist * (0.24 + 0.26 * mistNoise));

    // Inverted Fresnel alpha: ~0.62 looking straight down (shows underwater gears & koi!), ~0.12 grazing mirror!
    float alpha = clamp(0.62 - 0.50 * rim + wallRing * 0.18 + ripCrest * 0.18, 0.12, 0.84);
    fragColor = vec4(water, alpha);
}
