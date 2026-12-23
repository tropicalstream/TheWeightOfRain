// Quiets the scene behind a portrait, with no hard edge.
in vec2 vP; out vec4 o;
void main(){vec2 q=abs(vP);float m=smoothstep(1.,.72,q.x)*smoothstep(1.,.70,vP.y);o=vec4(0.,0.,0.,.94*m);}
