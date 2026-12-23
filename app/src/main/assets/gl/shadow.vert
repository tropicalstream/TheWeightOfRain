layout(location=0) in vec3 aP; layout(location=1) in vec4 aN; uniform mat4 uVP,uModel,uSpin; flat out float vLayer; out vec3 vO;
void main(){vLayer=floor(aN.w*127.+.5);vO=aP;gl_Position=uVP*(uModel*(uSpin*vec4(bend(aP),1.)));}
