// Grade for a see-through display: true black stays black, highlights roll off, edges melt into the room.
in vec2 vP; uniform sampler2D uTex,uB1,uB2,uHud,uMeter; uniform float uKeyV,uExp,uFade,uBright,uMono,uWideK; uniform vec3 uWarm; out vec4 o;
void main(){vec2 u=vP*.5+.5;float R=step(.5,u.x);vec2 e=vec2(fract(u.x*2.),u.y);if(u.x>=1.)e.x=1.;if(uMono>.5){R=.5;e=u;}vec3 c=texture(uTex,u).rgb+texture(uB1,u).rgb*.42+texture(uB2,u).rgb*.38;float lum=dot(texture(uMeter,vec2(.5)).rgb,vec3(.3,.5,.2));c*=uExp*uFade*uWarm*clamp(pow(uKeyV/max(lum,1e-4),.8),.10,1.35);
 c=(c*(2.51*c+.03))/(c*(2.43*c+.59)+.14);c=pow(clamp(c,0.,1.),vec3(1./2.2));c=mix(c,smoothstep(0.,1.,c),.28);c=max(c-.012,0.);c=mix(c,pow(c,vec3(.80)),uBright);
 vec2 m=smoothstep(vec2(0.),vec2(.085,.09),e)*smoothstep(vec2(0.),vec2(.085,.09),1.-e);c*=uMono>.5?1.-.22*dot(vP*vec2(.8,.7),vP*vec2(.8,.7)):m.x*m.y;c+=(h21(gl_FragCoord.xy+fract(uTime)*91.)-.5)*.012*smoothstep(0.,.15,dot(c,vec3(.33)));
 if(uMono>.5)e.x=(e.x-.5)*uWideK+.5;vec4 h=texture(uHud,vec2(e.x+(R*2.-1.)*.0022,1.-e.y))*step(0.,e.x)*step(e.x,1.);c=c*(1.-h.a)+h.rgb;o=vec4(c,1.);}
