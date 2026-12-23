#version 300 es
precision highp float; precision highp int; precision highp sampler3D; precision highp sampler2DShadow;
uniform float uTime; uniform sampler3D uNoise;
float h11(float p){p=fract(p*.1031);p*=p+33.33;p*=p+p;return fract(p);}
float h21(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
vec3 h33(vec3 p){p=fract(p*vec3(.1031,.1030,.0973));p+=dot(p,p.yxz+33.33);return fract((p.xxy+p.yxx)*p.zyx);}
float n3(vec3 p){return texture(uNoise,p).r;}
vec3 nv(vec3 p){return texture(uNoise,p).gba-.5;}
float fbm(vec3 p){return n3(p)*.5+n3(p*2.03+.31)*.27+n3(p*4.1+.17)*.15+n3(p*8.3+.7)*.08;}
float nz(vec3 p){return texture(uNoise,p*.3).r;}
float fz(vec3 p){return fbm(p*.3);}
