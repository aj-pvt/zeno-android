package com.zeno.assistant.core.organism

/** AGSL port of docs/zeno-reference.html. The only data-layout adaptation is flat B[32] (Android's supported float[] uniform). */
object LiquidShader {
    const val DEFAULT_MARCH_STEPS = 80
    const val SOURCE = """
uniform vec2 R;
uniform float B[32];
uniform vec3 AC;
uniform float T,wob,hi,cr,gw,sceneScale;
uniform int marchSteps;
float smin(float a,float b,float k){float h=clamp(.5+.5*(b-a)/k,0.,1.);return mix(b,a,h)-k*h*(1.-h);}
float map(vec3 p){float d=9.;for(int i=0;i<8;i++){int j=i*4;vec4 b=vec4(B[j],B[j+1],B[j+2],B[j+3]);d=smin(d,length(p-b.xyz)-b.w,.24);}
vec3 q=p-vec3(B[0],B[1],B[2]);
if(cr>.01){float o=(abs(q.x)+abs(q.y)+abs(q.z)-B[3]*1.6)*.577;d=mix(d,o,clamp(cr,0.,1.));}
d-=wob*sin(7.*q.x+T*6.)*sin(7.*q.y+T*5.)*sin(7.*q.z+T*4.);
vec3 n=normalize(q+vec3(.0001));
d-=max(hi,0.)*pow(abs(sin(8.*n.x+T)*sin(8.*n.y)*sin(8.*n.z-T)),.5)*smoothstep(.5,0.,d);return d;}
vec4 main(vec2 fragCoord){vec2 uv=(vec2(fragCoord.x,R.y-fragCoord.y)*2.-R)/R.y;
vec3 ro=vec3(0.,0.,3.),rd=normalize(vec3((uv+vec2(0.,.45))*1.2/sceneScale,-2.6));
float t=1.4,m=9.;bool hit=false;
for(int i=0;i<80;i++){if(i>=marchSteps)break;float d=map(ro+rd*t);m=min(m,d);if(d<.0025){hit=true;break;}t+=d*.6;if(t>5.)break;}
if(hit){vec3 p=ro+rd*t;vec2 e=vec2(1.,-1.)*.004;
vec3 n=normalize(e.xyy*map(p+e.xyy)+e.yyx*map(p+e.yyx)+e.yxy*map(p+e.yxy)+e.xxx*map(p+e.xxx));
vec3 r=reflect(rd,n);
float k=smoothstep(.5,.62,r.y)*smoothstep(.93,.7,r.y)+.6*smoothstep(.7,.82,-r.x)+.3*smoothstep(.85,.98,r.x);
float f=pow(1.-max(0.,dot(n,-rd)),3.);
vec3 col=vec3(.016,.018,.022)+mix(vec3(.93,.91,.86),AC,.3)*k+mix(vec3(.45,.47,.52),AC,.7*gw)*f;
col+=AC*max(gw,0.)*smoothstep(.2,-.9,n.y)*(.16+f*.7);return vec4(clamp(col,0.,1.),1.);}
float halo=.3*gw*exp(-m*11.);return vec4(AC*halo,halo);}
"""
}
