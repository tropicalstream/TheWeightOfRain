uniform mat4 uVP,uModel; out vec2 vD; out vec3 vW;
void main(){int i=gl_VertexID;vec2 c=vec2(i==1||i==2||i==4?1.:-1.,i==2||i==4||i==5?1.:-1.);vD=c*1.45;vec4 w=uModel*vec4(vD*109.,0.,1.);vW=w.xyz;gl_Position=uVP*w;}
