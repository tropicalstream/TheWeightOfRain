layout(location=0) in vec3 aP; layout(location=1) in vec4 aN; layout(location=2) in vec2 aU; layout(location=3) in vec4 aC; layout(location=4) in uvec4 aM;
uniform mat4 uVP,uModel,uSpin,uShadowM; out vec3 vW,vO,vN,vNo; out vec2 vU; out vec4 vC; flat out ivec4 vM; flat out float vLayer; out vec4 vS;
void main(){vec4 o=uSpin*vec4(bend(aP),1.);vec4 w=uModel*o;vW=w.xyz;vO=aP;vNo=aN.xyz;vN=mat3(uModel)*(mat3(uSpin)*aN.xyz);vU=aU;vC=aC;vM=ivec4(aM);vLayer=floor(aN.w*127.+.5);vS=uShadowM*w;gl_Position=uVP*w;}
