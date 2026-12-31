#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform mat4 InvVP;
uniform vec4 Shape;   // height, cloudRadius, time, strength
uniform vec4 Look;    // touchdown, gray, dust, rain
uniform vec4 Misc;    // subCount, spin, steps, flash
uniform vec4 Rad0;
uniform vec4 Rad1;
uniform vec4 BendX0;
uniform vec4 BendX1;
uniform vec4 BendZ0;
uniform vec4 BendZ1;
uniform vec4 Sub0;
uniform vec4 Sub1;
uniform vec4 SubR;    // bottom, top, отдельные воронки
uniform vec4 Lean;    // смещение верха доп. вихрей
uniform vec4 Style;   // сплющивание, ярусы, спираль
uniform vec4 Sun;     // направление на солнце/луну, число проб света
uniform vec4 SunCol;
uniform vec4 SkyCol;
uniform vec4 Haze;    // цвет тумана, плотность
uniform vec4 Bolt;    // вспышка внутри облака: позиция, яркость
in vec2 ndc;
out vec4 fragColor;

float sat(float v) { return clamp(v, 0.0, 1.0); }

// Атлас cloud.png: объём 96^3 как 96 срезов по 98x98 с рамкой в 1 пиксель.
// r: крупные клубы, g: мелкие завитки, b: мягкий шум
vec3 vol(vec3 p) {
    p = fract(p) * 96.0;
    float z = p.z - 0.5;
    float z0 = floor(z);
    float a = mod(z0 + 96.0, 96.0);
    float b = mod(a + 1.0, 96.0);
    vec2 ta = vec2(mod(a, 10.0), floor(a / 10.0 + 0.001));
    vec2 tb = vec2(mod(b, 10.0), floor(b / 10.0 + 0.001));
    vec2 q = p.xy + 1.0;
    return mix(textureLod(Sampler0, (ta * 98.0 + q) / 1024.0, 0.0).rgb,
               textureLod(Sampler0, (tb * 98.0 + q) / 1024.0, 0.0).rgb, z - z0);
}
float prof(vec4 a, vec4 b, float h) {
    float x = clamp(h, 0.0, 1.0) * 7.0;
    int i = int(min(floor(x), 6.0));
    float u = i < 4 ? a[i] : b[i - 4];
    float v = i + 1 < 4 ? a[i + 1] : b[i - 3];
    return mix(u, v, x - float(i));
}
vec2 rot(vec2 v, float a) { float c = cos(a), s = sin(a); return vec2(c * v.x - s * v.y, s * v.x + c * v.y); }

float tall() { return 58.0 + Shape.y * 0.42; }

// The deck is anchored near the top of the vortex, not at ground zero for a leaning form.
// Inflow is low on the upwind side; the anvil drifts along +X with height.
float hull(vec3 p) {
    float R = Shape.y, T = tall(), y = p.y - Shape.x, h = y / T;
    vec2 v = (p.xz - vec2(BendX1.w, BendZ1.w) * (1.0 - smoothstep(0.0,0.5,h))) / R;
    float d = length(v);
    float wall = exp(-26.0 * d * d);
    float shelf = exp(-78.0 * (d-0.62)*(d-0.62));
    float bottom = -2.0 - min(24.0,Shape.x*0.23)*wall + 13.0*d*d - 5.5*shelf + 5.0*v.y;
    float spread = smoothstep(0.50, 0.89, h);
    vec2 axis = v - vec2(0.19,-0.055) * spread;
    float cap = length(axis * vec2(0.96,1.12));
    float rad = 0.68 + 0.26*exp(-h*h*13.0) + 0.30*spread;
    float side = (rad - cap) * R * 0.86;
    float top = T*(0.94 - 0.12*cap*cap + 0.105*exp(-10.0*dot(v,v))) - y;
    return min(min(y-bottom,side),top);
}

// Same packed 3-D atlas in both passes. Erode only the exposed surface.
vec2 cloud(vec3 p, float e, bool fine) {
    float R=Shape.y, t=Shape.z, y=p.y-Shape.x, h=y/tall();
    float deck=1.0-smoothstep(0.0,0.37,h);
    vec2 v=p.xz-vec2(BendX1.w,BendZ1.w)*(1.0-smoothstep(0.0,0.5,h));
    float d=length(v)/R;
    vec2 q=rot(v, (0.64+deck*2.8)*exp(-1.85*d) - t*Misc.y*0.19);
    vec3 n=vol(vec3(q, y*(1.05+0.52*deck)-t*0.022)*0.0071);
    // Broken, sloping bands below the updraft, broad billows above it.
    float roll=0.5+0.5*sin(0.39*y+7.0*d+6.0*n.b+2.4*n.g-t*0.008);
    float lobe=(n.r-0.52)*(36.0-13.0*deck)+(n.b-0.50)*10.0;
    float v0=e+lobe+(roll-0.5)*7.5*deck;
    if (v0 < -7.0) return vec2(0.0);
    float detail=0.5;
    if(fine && v0<24.0) {
        vec3 m=vol(vec3(q+vec2(n.b,n.r)*8.0, y*1.25-t*0.042)*0.023+0.37);
        detail=m.g*0.64+m.r*0.36;
        v0+=(detail-0.56)*(13.0-3.0*deck)*(1.0-smoothstep(4.0,24.0,v0));
    }
    float relief=n.r*0.46+mix(n.b,roll,deck)*0.28+detail*0.26;
    float rho=smoothstep(-1.8,7.0,v0)*(0.50+0.50*smoothstep(1.0,19.0,v0));
    return vec2(rho,sat(relief));
}

// xy: extinction and safe step guide. zw: local light-facing slope and wispy relief.
// Evaluating the surface gradient here avoids marching two extra funnels per sample.
vec4 funnel(vec3 p) {
    float H=Shape.x, h=p.y/H, low=1.0-Look.x, t=Shape.z;
    if(h>1.07 || Look.x<=0.001 || h<low-0.025)
        return vec4(0.0, max(2.0, abs(p.y-clamp(p.y,low*H,H))), 0.0, 0.0);
    vec2 c=vec2(prof(BendX0,BendX1,h),prof(BendZ0,BendZ1,h));
    vec2 q=p.xz-c;
    q.y*=Style.x;
    float r=length(q);
    float tip=mix(1.0,clamp((h-low)*3.0,0.03,1.0),smoothstep(0.0,0.14,low));
    float bell=smoothstep(0.63,1.02,h);
    float R=max(prof(Rad0,Rad1,h)*tip,0.36);
    R*=1.0+1.38*bell*bell;
    if(Style.y>0.0) R*=1.0+Style.y*smoothstep(0.1,0.9,fract(h*4.0))*smoothstep(0.1,0.3,h);
    if(Style.z>0.0 && r>0.001) R*=1.0+Style.z*min(h,1.0)*sin(atan(q.y,q.x)+h*26.0-t*Misc.y*3.0);
    float gap=r-R, rho=0.0, relief=0.5;
    vec2 normal=q/max(r,0.01);
    int subs=int(Misc.x+0.5);
    if (r<1.58*R+1.0) {
        float spin=t*Misc.y;
        vec2 flow=rot(q, -spin*2.35-h*5.4-0.33*sin(8.0*h-t*0.04))/max(R,1.4);
        vec3 n=vol(vec3(flow*0.24, p.y*0.012-t*0.006));
        vec3 m=vol(vec3(flow*0.57+0.16*n.rb, p.y*0.021-t*0.010)+0.31);
        float rib=sin(14.0*flow.x+7.0*flow.y+5.2*n.b+4.5*m.g+2.0*h)*0.5+0.5;
        relief=sat(0.42*n.r+0.38*m.g+0.20*rib);
        float k=r/R-(n.r-0.50)*0.43-(m.g-0.50)*0.28-(rib-0.5)*0.09;
        float body=1.0-smoothstep(0.51,1.06,k);
        float veil=(1.0-smoothstep(0.84,1.33,k))*smoothstep(0.40,0.70,relief);
        rho=(body*0.88+veil*0.32)*(subs==4 ? 0.45 : 1.0);
        normal+=vec2(-normal.y,normal.x)*(m.b-0.5)*0.54;
    }
    for(int i=0;i<subs;i++) {
        vec2 o=i==0 ? Sub0.xy : i==1 ? Sub0.zw : i==2 ? Sub1.xy : Sub1.zw;
        float sr=max(mix(SubR.x,SubR.y,h*h)*tip,0.4);
        vec2 w=p.xz-o-Lean.xy*h*h;
        if(SubR.z>0.5) {
            w-=vec2(sin(h*6.0+t*0.03+float(i)*2.0),cos(h*5.0+float(i)*3.0))*H*0.07*sin(h*3.14159)*(1.0-step(0.5,abs(Lean.x)));
            sr*=1.0+1.38*bell*bell;
        }
        float l=length(w);
        gap=min(gap,l-sr);
        if(l<sr*1.55+1.0) {
            vec2 s=rot(w,-t*Misc.y*4.4-h*8.0)/max(sr,1.6);
            vec3 m=vol(vec3(s*0.3,p.y*0.018-t*0.009));
            float sub=1.0-smoothstep(0.57,1.14,l/sr-(m.r-0.50)*0.54);
            if(sub>rho) { rho=sub; normal=w/max(l,0.01); relief=m.r; }
        }
    }
    rho*=smoothstep(low-0.024,low+0.034,h)*(1.0-smoothstep(1.0,1.07,h));
    vec2 light=Sun.xz/max(length(Sun.xz),0.01);
    return vec4(rho,gap,dot(normal,light),relief);
}

float dust(vec3 p) {
    if (Look.x < 0.85 || p.y > 32.0 || p.y < -4.0 || Look.z <= 0.0) return 0.0;
    float R = max(Rad0.x, 4.0);
    vec2 q = p.xz - vec2(BendX0.x, BendZ0.x);
    if (SubR.z > 0.5) {
        for (int i = 0; i < int(Misc.x + 0.5); i++) {
            vec2 o = i == 0 ? Sub0.xy : i == 1 ? Sub0.zw : i == 2 ? Sub1.xy : Sub1.zw;
            if (length(p.xz - o) < length(q)) q = p.xz - o;
        }
    }
    float r = length(q) / (R * 3.4 + 7.0);
    if (r > 1.2) return 0.0;
    vec2 s = rot(q, -Shape.z * Misc.y * 2.0 + r * 3.0);
    vec3 m = vol(vec3(s * 0.021, p.y * 0.024 - Shape.z * 0.006));
    float n = m.r * 0.6 + m.g * 0.4;
    float loft=1.0+smoothstep(0.1,0.7,r)*(m.b-0.46)*0.55;
    float v = (1.0 - smoothstep(0.3, 1.1, r)) * (1.0 - smoothstep(2.0, 12.0 + R * 0.8, p.y - (n - 0.5) * 16.0));
    return sat(v * (n - 0.27) * 2.6) * Look.z * loft * smoothstep(0.85,1.0,Look.x)
        * (1.0-smoothstep(22.0,32.0,p.y));
}

float rain(vec3 p) {
    if (Look.w < 0.5 || p.y > Shape.x + 8.0) return 0.0;
    float d = length(p.xz) / Shape.y;
    if (d < 0.25 || d > 0.95) return 0.0;
    float side = smoothstep(-0.2, 0.7, dot(normalize(p.xz), vec2(0.8, 0.6)));
    if (side <= 0.0) return 0.0;
    vec3 n = vol(vec3(p.x + p.y * 0.12, p.z, p.y * 0.05 + Shape.z * 0.09) * 0.009);
    return side * smoothstep(0.3, 0.75, n.b) * smoothstep(0.25, 0.42, d) * (1.0 - smoothstep(0.7, 0.95, d));
}

float phase(float c, float g) { float k = 1.0 + g * g - 2.0 * g * c; return (1.0 - g * g) / (k * sqrt(k)); }

void main() {
    vec4 a = InvVP * vec4(ndc, -1.0, 1.0);
    vec4 b = InvVP * vec4(ndc, 0.0, 1.0);
    vec3 ro = a.xyz / a.w;
    vec3 rd = normalize(b.xyz / b.w - ro);
    float H = Shape.x, R = Shape.y * 1.36, T = tall();
    vec3 inv = 1.0 / mix(rd,vec3(0.000001),lessThan(abs(rd),vec3(0.000001)));
    vec3 t0 = (vec3(-R, -6.0, -R) - ro) * inv, t1 = (vec3(R, H + T + 26.0, R) - ro) * inv;
    vec3 mn = min(t0, t1), mx = max(t0, t1);
    float tn = max(max(max(mn.x, mn.y), mn.z), 0.0);
    float tf = min(min(mx.x, mx.y), mx.z);
    if (tf <= tn) discard;

    float scene = texture(Sampler1, ndc * 0.5 + 0.5).r;
    if (scene < 1.0) {
        vec4 s = InvVP * vec4(ndc, scene * 2.0 - 1.0, 1.0);
        tf = min(tf, length(s.xyz / s.w - ro));
        if (tf <= tn) discard;
    }

    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    int steps = int(Misc.z), taps = int(Sun.w);
    float grain = 118.0 / float(steps);
    float t = tn + jitter * 0.95 * grain;
    float mu = dot(rd, Sun.xyz);
    float ph = 0.62 + 0.30 * phase(mu, 0.55) * 0.6 + 0.12 * phase(mu, -0.25);
    vec3 sum = vec3(0.0);
    float trans = 1.0, depthSum = 0.0;

    for (int i = 0; i < steps; i++) {
        if (t >= tf || trans < 0.015) break;
        vec3 p = ro + rd * t;
        float e = p.y < H-54.0 ? p.y-H+26.0 : hull(p);
        vec2 cd = e > -30.0 ? cloud(p, e, true) : vec2(0.0);
        float cl = cd.x;
        vec4 f = funnel(p);
        float du = dust(p);
        float ra = rain(p);

        // Skip clear air but resolve thin ropes and the last segment against terrain.
        float dt=clamp((1.45+t*0.005)*grain,1.15,8.0);
        if (cl<=0.0) dt=max(dt,min((-e-24.0)*0.65,64.0));
        if (p.y<H*1.07 && Look.x>0.001) {
            float safety=0.46/(1.0+0.9*abs(rd.y));
            float bottom=H*(1.0-Look.x-0.025);
            if(p.y>=bottom) dt=min(dt,max(0.55+0.001*t,abs(f.y)*safety));
            else if(rd.y>0.0) dt=min(dt,max(0.6,(bottom-p.y)/rd.y));
        }
        if (ra>0.0) dt=min(dt,8.0);
        if (du>0.0) dt=min(dt,2.4*grain);
        dt=min(dt,tf-t+0.001);

        float cs=cl*0.154, fs=f.x*0.48, ds=du*0.155, rs=ra*0.005;
        float total = cs + fs + ds + rs;
        if (total > 0.0004) {
            vec3 col = vec3(0.0);
            float hh = sat((p.y - H + 20.0) / (T + 20.0));
            if (cs > 0.0) {
                float od = 0.0, prev = 0.0;
                for (int j = 0; j < taps; j++) {
                    float k = float(j + 1) / float(taps), l = 80.0 * k * k;
                    vec3 s = p + Sun.xyz * mix(prev, l, 0.75);
                    float se = hull(s);
                    if (se > -22.0) od += cloud(s, se, false).x * (l - prev) * 0.82;
                    if(od>56.0) break;
                    prev = l;
                }
                // ослабление света + «многократное рассеяние»: тени остаются мягкими
                float direct = exp(-od*0.102)*ph + 0.28*exp(-od*0.032) + 0.046;
                float powder = 0.55 + 0.45 * sat(1.0 - exp(-max(e + 14.0, 0.0) * 0.09));
                float open = sat(1.0 - e / 38.0);
                float amb=(0.32+0.59*hh)*(0.47+0.53*open);
                vec3 c = SunCol.rgb * direct * powder + SkyCol.rgb * amb;
                // зеленоватый свет града и просвет под краем полки
                float rim = smoothstep(0.35, 1.0, length(p.xz) / Shape.y) * (1.0 - hh);
                c += SkyCol.rgb * vec3(0.72, 1.0, 0.90) * rim * 0.42 * open;
                float carve = smoothstep(0.22, 0.78, cd.y);
                c *= mix(0.48+0.94*carve,0.74+0.40*carve,sat(hh*1.6));
                // Cool occlusion beneath the shelf and a thin forward-scattered silver lining.
                c *= mix(vec3(0.82,0.93,1.01),vec3(1.0),smoothstep(0.04,0.53,hh));
                c += SunCol.rgb*0.22*open*(1.0-cl)*exp(-od*0.12)*smoothstep(0.3,0.98,mu);
                c *= mix(0.55 + 0.38 * Look.y, 1.0, hh);
                vec3 bd = p - Bolt.xyz;
                float fl = Bolt.w * exp(-dot(bd, bd) / 1500.0) + Misc.w * 0.35;
                c += vec3(0.72, 0.80, 1.0) * fl;
                col += c * cs;
            }
            if (fs > 0.0) {
                float facing=smoothstep(-0.88,0.97,f.z+(f.w-0.5)*0.52);
                float under=1.0-0.54*smoothstep(0.44,1.01,p.y/H);
                float grooves=0.67+0.62*smoothstep(0.23,0.76,f.w);
                float silver=(1.0-sat(f.x))*smoothstep(-0.2,0.82,mu)*0.30;
                vec3 c=SkyCol.rgb*vec3(0.42,0.46,0.51)+SunCol.rgb*(0.075+0.41*facing+silver);
                c*=under*grooves*(0.29+0.64*Look.y);
                c+=vec3(0.65,0.76,1.0)*(Bolt.w*0.12*smoothstep(0.3,1.0,p.y/H)+Misc.w*0.18);
                col+=c*fs;
            }
            vec3 day = SunCol.rgb * 0.5 + SkyCol.rgb * 0.7;
            col += mix(vec3(0.39,0.29,0.20),vec3(0.57,0.52,0.46),smoothstep(0.0,18.0,p.y)) * day * ds + vec3(0.60, 0.66, 0.70) * day * rs;
            col = mix(Haze.rgb, col / total, exp(-t * Haze.w));
            float op = 1.0 - exp(-total * dt);
            sum += trans * op * col;
            depthSum += trans * op;
            trans *= 1.0 - op;
        }
        t += dt;
    }
    if (depthSum < 0.003) discard;
    // мягкий предел яркости вместо резкого пересвета
    vec3 c = sum / depthSum;
    c = c * (1.0 + c * 0.12) / (1.0 + c * 0.34);
    float alpha = depthSum * Shape.w;
    fragColor = vec4(c * alpha, alpha);
}
