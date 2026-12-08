#version 150

uniform vec4 ColorModulator;
uniform vec3 Eye;
uniform float Reflect;
uniform vec3 Light0;
uniform vec3 Light1;
uniform vec3 Light2;
uniform vec3 Light3;
uniform vec3 Light4;
uniform vec3 Light5;
uniform vec3 Light6;
uniform vec3 Light7;

in vec4 vColor;
in vec3 vLocalPos;
in vec3 vNormal;

out vec4 fragColor;

vec3 lanternContrib(vec3 lightPos, vec3 pos, vec3 n) {
    if (lightPos.y < -500.0) return vec3(0.0);
    vec3 diff = lightPos - pos;
    float d2 = dot(diff, diff);
    if (d2 > 520.0) return vec3(0.0);
    float d = sqrt(max(d2, 0.001));
    vec3 l = diff / d;
    float ndl = max(0.22, dot(n, l) * 0.72 + 0.28);
    float atten = 1.0 / (1.0 + 0.020 * d2);
    float edge = smoothstep(25.0, 12.0, d);
    return vec3(1.0, 0.72, 0.36) * (ndl * atten * edge * 1.32);
}

void main() {
    // Clip submerged geometry during the underwater reflection pass so piers don't poke up.
    if (Reflect > 0.5 && vLocalPos.y < -0.05) discard;

    vec3 n = normalize(vNormal);
    if ((Reflect < 0.5) != gl_FrontFacing) n = -n;

    vec3 base = vColor.rgb;
    float tag = vColor.a;
    // Emissive encoding in vertex alpha: <=0.96 full emissive, 0.96..0.99 gilded trim, >=0.99 standard lit.
    float fullEmissive = 1.0 - smoothstep(0.955, 0.968, tag);
    float gilt = (1.0 - smoothstep(0.982, 0.992, tag)) * (1.0 - fullEmissive);

    vec3 moonDir = normalize(vec3(-0.36, 0.62, 0.70));
    vec3 viewDir = normalize(Eye - vLocalPos);

    // 6:3:1 restrained deep night ambient so warm wood/lanterns & focal glows pop without washout.
    vec3 skyAmb = vec3(0.18, 0.17, 0.35);
    vec3 waterBounce = vec3(0.08, 0.19, 0.27);
    vec3 ambient = mix(waterBounce, skyAmb, clamp(n.y * 0.5 + 0.5, 0.0, 1.0));

    // Half-Lambert moonlight diffuse so shaded eaves keep sculptural volume.
    float wrap = clamp(dot(n, moonDir) * 0.55 + 0.45, 0.0, 1.0);
    vec3 moonDiff = vec3(0.50, 0.58, 0.88) * (wrap * wrap * 0.66);

    // Subtle specular sheen for moonlight on curved tiles and gilded metal.
    vec3 halfVec = normalize(moonDir + viewDir);
    float shininess = mix(18.0, 44.0, gilt);
    float spec = pow(max(dot(n, halfVec), 0.0), shininess) * mix(0.11, 0.42, gilt);

    // Warm point lights from nearby bridge and shrine lanterns.
    vec3 warm = vec3(0.0);
    warm += lanternContrib(Light0, vLocalPos, n);
    warm += lanternContrib(Light1, vLocalPos, n);
    warm += lanternContrib(Light2, vLocalPos, n);
    warm += lanternContrib(Light3, vLocalPos, n);
    warm += lanternContrib(Light4, vLocalPos, n);
    warm += lanternContrib(Light5, vLocalPos, n);
    warm += lanternContrib(Light6, vLocalPos, n);
    warm += lanternContrib(Light7, vLocalPos, n);

    vec3 lit = base * (ambient + moonDiff + warm) + vec3(0.68, 0.76, 1.0) * spec;
    // Slight subtle boost for underwater submerged piers (tinted blue-teal below y=-0.04).
    if (Reflect < 0.5 && vLocalPos.y < -0.04) {
        float depth = clamp((-0.04 - vLocalPos.y) * 0.38, 0.0, 0.75);
        lit = mix(lit, vec3(0.04, 0.16, 0.26), depth);
    }

    vec3 emissiveCol = base * mix(1.08, 1.22, fullEmissive);
    vec3 col = mix(lit, emissiveCol, max(fullEmissive, gilt * 0.48));

    // Gentle distance aerial perspective into deep starry night indigo.
    float dist = length(Eye - vLocalPos);
    float fog = smoothstep(70.0, 235.0, dist) * 0.42;
    col = mix(col, vec3(0.11, 0.11, 0.24), fog);

    if (Reflect > 0.5) {
        col *= 0.88;
    }

    fragColor = vec4(col * ColorModulator.rgb, ColorModulator.a);
}
