#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 LocalMat;

out vec4 vColor;
out vec2 vUV0;
out vec2 vLight;
out vec3 vLocalPos;
out vec3 vNormal;

void main() {
    vColor = Color;
    vUV0 = UV0;
    vLight = clamp(vec2(UV2) / 240.0, 0.0, 1.0);
    vLocalPos = (LocalMat * vec4(Position, 1.0)).xyz;
    vNormal = normalize(Normal);
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
