//EXTERNAL
// A film, whole width, already graded: it only melts into the room at its edges and takes the lettering on top.
in vec2 vP; uniform samplerExternalOES uVid; uniform sampler2D uHud; uniform mat4 uST; uniform float uFade,uBright; out vec4 o;
void main(){vec2 u=vP*.5+.5;float R=step(.5,u.x);vec2 e=vec2(fract(u.x*2.),u.y);if(u.x>=1.)e.x=1.;
 vec2 q=vec2(e.x,(e.y-.125)/.75);vec2 m=smoothstep(vec2(0.),vec2(.035,.045),q)*smoothstep(vec2(0.),vec2(.035,.045),1.-q);
 vec3 c=texture(uVid,(uST*vec4(clamp(q,0.,1.),0.,1.)).xy).rgb;c=max(c-.012,0.);c=mix(c,pow(c,vec3(.80)),uBright)*m.x*m.y*uFade;
 vec4 h=texture(uHud,vec2(e.x+(R*2.-1.)*.0022,1.-e.y));o=vec4(c*(1.-h.a)+h.rgb,1.);}
