flat in float vLayer; in vec3 vO; uniform float uPeel; out vec4 o; void main(){if(uPeel-vLayer>.6)discard;o=vec4(1.);}
