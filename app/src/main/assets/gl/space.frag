in vec2 vP; uniform mat3 uCam; uniform vec2 uTan; uniform float uShift,uStars,uMilky,uImgOn; uniform sampler2D uTex,uImg; uniform vec3 uImgDir; uniform float uImgSize; layout(location=0) out vec4 o;
void main(){vec3 d=normalize(uCam*vec3((vP.x-uShift)*uTan.x,vP.y*uTan.y,-1.));vec3 c=vec3(0.);
 for(int k=0;k<2;k++){float s=k==0?95.:210.;vec3 q=d*s;vec3 id=floor(q);vec3 r=h33(id+float(k)*17.);vec3 p=id+.5+(r-.5)*.7;float dist=length(cross(d,p));float b=pow(r.x,k==0?30.:22.)*(k==0?3.2:1.1);float w=.062+.03*r.y;vec3 tint=mix(vec3(1.,.72,.5),vec3(.62,.78,1.),r.z);c+=tint*b*smoothstep(w*1.6,0.,dist)*step(.05,b);}
 c*=uStars;
 if(uMilky>0.){vec2 uv=vec2(atan(d.z,d.x)/6.2832+.5,.5-asin(clamp(d.y,-1.,1.))/3.1416);vec3 m=textureLod(uTex,uv,0.).rgb;c+=m*m*uMilky;}
 if(uImgOn>0.){vec3 f=normalize(uImgDir),r=normalize(cross(f,vec3(0.,1.,0.))),u=cross(r,f);float z=dot(d,f);if(z>.1){vec2 q=vec2(dot(d,r)/1.7778,dot(d,u))/z/uImgSize;vec2 e=smoothstep(vec2(1.),vec2(.55),abs(q));vec3 m=texture(uImg,q*vec2(.5,-.5)+.5).rgb;c+=m*m*uImgOn*e.x*e.y;}}
 o=vec4(c,1.);}
