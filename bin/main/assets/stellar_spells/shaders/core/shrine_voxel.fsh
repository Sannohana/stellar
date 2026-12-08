#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec3 Eye;
uniform float Reflect;

in vec4 vColor;
in vec2 vUV0;
in vec2 vLight;
in vec3 vLocalPos;
in vec3 vNormal;

out vec4 fragColor;

void main() {
    // Clip submerged stilt piers / rocks during the mirror-lake reflection pass.
    if (Reflect > 0.5 && vLocalPos.y < -0.05) discard;

    vec4 tex = texture(Sampler0, vUV0);
    if (tex.a < 0.15) discard;

    vec3 n = normalize(vNormal);
    if ((Reflect < 0.5) != gl_FrontFacing) n = -n;

    float blockLight = vLight.x;
    float skyLight = vLight.y;

    vec3 moonDir = normalize(vec3(-0.34, 0.64, 0.68));
    vec3 viewDir = normalize(Eye - vLocalPos);

    // 6:3:1 starry night ambient: cool indigo-violet zenith + aqua mirror-water bounce underneath.
    vec3 skyAmb = vec3(0.24, 0.24, 0.44) * (0.45 + 0.55 * skyLight);
    vec3 waterBounce = vec3(0.10, 0.23, 0.33);
    vec3 ambient = mix(waterBounce, skyAmb, clamp(n.y * 0.5 + 0.5, 0.0, 1.0));

    // Gentle moonlit directional shading to sculpt roofs, leaves, and stone terraces.
    float wrap = clamp(dot(n, moonDir) * 0.52 + 0.48, 0.0, 1.0);
    vec3 moonDiff = vec3(0.46, 0.54, 0.84) * (wrap * wrap * 0.52 * (0.35 + 0.65 * skyLight));

    // Rich warm golden-amber voxel blocklight from lanterns, froglights, and shoji windows.
    float blCurve = pow(blockLight, 1.45);
    vec3 warmGlow = vec3(1.18, 0.80, 0.42) * (blCurve * 1.12);

    // Emissive boost for light-emitting blocks themselves (lanterns, froglights, shroomlights).
    float emissive = smoothstep(0.88, 0.99, blockLight);

    vec3 base = tex.rgb * vColor.rgb;
    vec3 lit = base * (ambient + moonDiff + warmGlow);
    vec3 selfLit = base * vec3(1.16, 1.06, 0.92);
    vec3 col = mix(lit, selfLit, emissive * 0.72);

    // Submerged timber stilts & island foundations take on translucent blue-teal lake depth tint.
    if (Reflect < 0.5 && vLocalPos.y < -0.04) {
        float depth = clamp((-0.04 - vLocalPos.y) * 0.32, 0.0, 0.78);
        col = mix(col, vec3(0.03, 0.14, 0.24), depth);
    }

    // Subtle distance aerial haze matching the deep starry night horizon.
    float dist = length(Eye - vLocalPos);
    float fog = smoothstep(82.0, 240.0, dist) * 0.36;
    col = mix(col, vec3(0.11, 0.11, 0.24), fog);

    if (Reflect > 0.5) {
        col *= 0.88;
    }

    fragColor = vec4(col * ColorModulator.rgb, tex.a * ColorModulator.a);
}
