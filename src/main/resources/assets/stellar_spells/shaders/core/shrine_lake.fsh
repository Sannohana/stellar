#version 150
uniform float Age;
uniform float Surface;
uniform vec3 Eye;
in vec3 local;
out vec4 fragColor;

// Project the same curtains into the night sky and into the water's rippled reflection.
vec3 curtains(vec3 dir, float t) {
    vec2 p=dir.xz/max(.14,dir.y+.19);
    float bend=.34*sin(p.x*2.2+t*.13)+.14*sin(p.x*4.9-t*.08);
    float d=p.y*.76+p.x*.46-bend;
    float fringe=.55+.45*sin(p.x*45.0+4.0*sin(p.x*6.2+t*.12)+d*3.0);
    float ray=.47+.53*fringe*fringe;
    float green=exp(-abs(d+.34)*6.1)+.20*exp(-abs(d+.34)*1.7);
    float violet=exp(-abs(d-.84)*6.8)+.17*exp(-abs(d-.84)*2.2);
    float horizon=smoothstep(.025,.25,dir.y);
    return horizon*ray*(green*vec3(.10,.71,.59)+violet*vec3(.36,.23,.70));
}

void main() {
    float t=Age*.05;
    if (Surface<.5) {
        vec3 glow=curtains(normalize(local),t);
        float alpha=clamp(max(glow.r,max(glow.g,glow.b)),0.0,.88);
        fragColor=vec4(glow/max(alpha,.001),alpha);
        return;
    }

    vec2 p=local.xz;
    vec3 view=normalize(Eye-local);
    // Filter short waves at a grazing angle to avoid crawling pixels on the horizon.
    float detail=1.0-smoothstep(.12,.9,max(length(dFdx(p)),length(dFdy(p))));
    float w=sin(dot(p,vec2(.30,.46))+t*.71+.7*sin(p.x*.15));
    float s=sin(dot(p,vec2(-.61,.34))-t*.57+.8*cos(p.y*.09));
    float ripple=sin(dot(p,vec2(.89,1.66))+1.5*w+t*1.1)*detail;
    vec3 n=normalize(vec3(.055*w+.027*ripple,1.0,.047*s-.022*ripple));
    vec3 reflected=reflect(-view,n);
    vec2 bed=p-view.xz*(2.4/max(.48,view.y))+.17*vec2(w,s);
    float shoal=.5+.5*sin(bed.x*.13+sin(bed.y*.19))*cos(bed.y*.12+bed.x*.06);
    float net=sin(bed.x*1.18+.94*sin(bed.y*.89+t*.34))+
              cos(bed.y*1.09+sin(bed.x*.97-t*.28));
    float caustic=exp(-abs(net)*8.5)*detail*(.30+.70*shoal);
    vec3 deep=mix(vec3(.021,.115,.22),vec3(.038,.29,.34),shoal*.76);
    deep+=caustic*vec3(.075,.26,.23);
    float rim=pow(1.0-max(dot(view,n),0.0),2.3);
    vec3 sheen=mix(vec3(.068,.14,.28),vec3(.22,.25,.45),rim)
              +curtains(reflected,t)*.75;
    vec3 water=mix(deep,sheen,.21+.69*rim);
    float spark=pow(max(0.0,dot(reflected,normalize(vec3(-.36,.62,.70)))),55.0);
    water+=spark*(.28+.72*detail)*vec3(.42,.54,.58);
    fragColor=vec4(water,.93-.23*rim);
}
