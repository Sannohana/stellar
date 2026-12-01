#version 150
uniform float Age;
uniform float Reveal;
in vec2 wall;
out vec4 fragColor;
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
void main() {
    float a = wall.x * 6.2831853;
    float h = wall.y;
    float fold = a + .035 * sin(13.0*a + h*4.0 + Age*.018) + .013*sin(31.0*a - h*2.0);
    float curtain = pow(.5+.5*cos(104.0*fold + Age*.026), 3.0);
    float top = .91 + .05*sin(19.0*fold + Age*.013) + .035*cos(37.0*fold);
    float taper = 1.0 - smoothstep(top-.28, top, h);
    float stream = abs(h - (.36 + .06*sin(7.0*a-Age*.014) + .035*sin(13.0*a+Age*.008)));
    float ribbon = exp(-stream*112.0);
    vec2 cell = vec2(wall.x*768.0+Age*.024, h*92.0-Age*.012);
    vec2 id = floor(cell);
    float star = smoothstep(.84,1.0,hash(id)) * exp(-length(fract(cell)-.5)*9.0)
               * (.72+.28*sin(Age*.06+hash(id)*80.0));
    float sweep = Reveal * 1.08 - .04;
    float open = smoothstep(abs(fract(wall.x+.5)-.5)*2.0-.04,
                            abs(fract(wall.x+.5)-.5)*2.0+.04, sweep);
    vec3 pink = vec3(.98,.70,.81), blue = vec3(.13,.19,.99);
    vec3 rgb = mix(pink, blue, smoothstep(.08,.86,h));
    rgb = mix(rgb, vec3(.95,.91,1.0), min(.85,star*2.6+ribbon*.37));
    float alpha = (.055+.34*curtain+.40*ribbon+star*1.5)*taper*open;
    if(alpha<.007) discard;
    fragColor = vec4(rgb, min(.94,alpha));
}
