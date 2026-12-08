#version 150

in vec3 Position;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 LocalMat;

out vec4 vColor;
out vec3 vLocalPos;
out vec3 vNormal;

void main() {
    vec4 local = LocalMat * vec4(Position, 1.0);
    vLocalPos = local.xyz;
    vec3 n = mat3(LocalMat) * Normal;
    vNormal = n / max(length(n), 0.0001);
    vColor = Color;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
