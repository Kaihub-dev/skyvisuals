#version 330

// Built-in generated skies. Inputs (packed into the vanilla DynamicTransforms block):
//   ModelOffset.xy  cloud drift (texture units)      ModelOffset.z  preset index (see SkyPreset)
//   TextureMat[0..3].rgb  theme sky colors: zenith, upper sky, warm band, horizon (used by Sunset Clouds)
//   TextureMat[0].w  time in seconds                  ColorModulator.rgb  tint * brightness
//   TextureMat[1].w  night preset index               TextureMat[2].w  day->night fade (0 = day only)
// Sampler0 = tileable greyscale noise generated at runtime.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec3 direction;
out vec4 fragColor;

const float PI = 3.14159265358979;

float noise(vec2 p) {
    float n = texture(Sampler0, p).r * 0.6;
    n += texture(Sampler0, p * 2.13 + 0.37).r * 0.3;
    n += texture(Sampler0, p * 4.71 + 0.11).r * 0.1;
    return n;
}

float hash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float stars(vec3 d, float density, float time) {
    vec3 cell = floor(d * 240.0);
    float h = hash(cell);
    if (h < 1.0 - density) return 0.0;
    vec3 center = (cell + 0.5) / 240.0;
    float dist = length(normalize(center) - d) * 240.0;
    float twinkle = 0.65 + 0.35 * sin(time * (1.5 + h * 3.0) + h * 80.0);
    return smoothstep(0.55, 0.0, dist) * twinkle * (0.5 + 0.5 * fract(h * 37.0));
}

vec3 gradient(float h, vec3 top, vec3 mid, vec3 warm, vec3 horizon, vec3 below) {
    if (h <= 0.0) return mix(horizon, below, smoothstep(0.0, 0.35, -h));
    float t = pow(h, 0.55);
    vec3 c = mix(horizon, warm, smoothstep(0.0, 0.18, t));
    c = mix(c, mid, smoothstep(0.15, 0.55, t));
    return mix(c, top, smoothstep(0.5, 1.0, t));
}

vec2 planeUV(vec3 d, float scale) {
    return d.xz / (d.y + 0.12) * scale + ModelOffset.xy;
}

float facingSun(vec3 d, vec3 sun) {
    return max(dot(normalize(vec3(d.x, 0.0, d.z) + 1e-5), normalize(vec3(sun.x, 0.0, sun.z))), 0.0);
}

vec3 sunsetClouds(vec3 d, vec3 sun, vec3 top, vec3 mid, vec3 warmBand, vec3 horizonBand) {
    float h = d.y;
    float facing = facingSun(d, sun);
    vec3 warm = mix(warmBand * 0.9, warmBand * vec3(1.15, 0.95, 0.6), facing);
    vec3 horizon = mix(horizonBand * vec3(0.95, 0.75, 0.85), horizonBand, facing);
    vec3 sky = gradient(h, top, mid, warm, horizon, mid * 0.5);
    float sd = max(dot(d, sun), 0.0);
    sky += vec3(1.0, 0.65, 0.3) * (pow(sd, 8.0) * 0.35 + pow(sd, 300.0) * 1.2);
    if (h > 0.0) {
        float n = noise(planeUV(d, 0.22));
        float cover = smoothstep(0.50, 0.72, n) * smoothstep(0.0, 0.12, h);
        float thick = smoothstep(0.55, 0.9, n);
        vec3 shade = mix(mid * 0.95 + 0.08, mid * 1.2 + 0.12, h);
        vec3 lit = mix(warmBand * vec3(1.1, 1.0, 0.8) + 0.15, horizonBand + 0.05, pow(facing, 3.0));
        vec3 cloud = mix(lit, shade, thick * (1.0 - 0.6 * facing));
        cloud += vec3(1.0, 0.6, 0.3) * pow(sd, 6.0) * (1.0 - thick) * 0.6;
        sky = mix(sky, cloud, cover * 0.92);
    }
    return sky;
}

vec3 night(vec3 d, float time, float starDensity) {
    float h = d.y;
    vec3 sky = gradient(h, vec3(0.01, 0.015, 0.05), vec3(0.03, 0.05, 0.12), vec3(0.06, 0.08, 0.18), vec3(0.10, 0.12, 0.24), vec3(0.02, 0.02, 0.05));
    vec3 axis = normalize(vec3(0.3, 0.2, 1.0));
    float band = exp(-pow(dot(d, axis) * 4.0, 2.0));
    vec2 gp = vec2(atan(d.z, d.x) / (2.0 * PI), d.y) * 2.0;
    sky += vec3(0.10, 0.10, 0.16) * band * noise(gp + 0.3);
    if (h > -0.05) sky += vec3(stars(d, starDensity, time));
    return sky;
}

vec3 aurora(vec3 d, float time) {
    vec3 sky = night(d, time, 0.0035);
    float h = d.y;
    if (h > 0.02) {
        float az = atan(d.z, d.x) / (2.0 * PI);
        float wave = noise(vec2(az * 2.0 + time * 0.004, time * 0.01));
        float curtain = noise(vec2(az * 9.0 + wave * 1.5, time * 0.02));
        float base = 0.12 + wave * 0.18;
        float vertical = smoothstep(base, base + 0.05, h) * (1.0 - smoothstep(base + 0.05, base + 0.45, h));
        float intensity = pow(smoothstep(0.35, 0.85, curtain), 1.5) * vertical;
        vec3 col = mix(vec3(0.1, 0.95, 0.55), vec3(0.55, 0.25, 0.9), smoothstep(base + 0.1, base + 0.4, h));
        sky += col * intensity * 0.9;
    }
    return sky;
}

vec3 storm(vec3 d, float time) {
    float h = d.y;
    vec3 sky = gradient(h, vec3(0.18, 0.19, 0.22), vec3(0.26, 0.27, 0.30), vec3(0.32, 0.33, 0.36), vec3(0.40, 0.41, 0.43), vec3(0.15, 0.15, 0.17));
    if (h > -0.02) {
        float n = noise(planeUV(d, 0.35) * 1.3 + vec2(time * 0.01, 0.0));
        float dark = smoothstep(0.35, 0.8, n);
        sky = mix(sky, vec3(0.11, 0.12, 0.14), dark * smoothstep(-0.02, 0.15, h) * 0.85);
    }
    float slot = floor(time * 1.5);
    float strike = step(0.93, fract(sin(slot * 91.7) * 43758.5));
    float flicker = strike * max(0.0, sin(fract(time * 1.5) * PI * 6.0)) * (1.0 - fract(time * 1.5));
    sky += vec3(0.55, 0.58, 0.7) * flicker * smoothstep(-0.1, 0.4, h);
    return sky;
}

vec3 desertDusk(vec3 d, vec3 sun) {
    float h = d.y;
    float facing = facingSun(d, sun);
    vec3 sky = gradient(h, vec3(0.20, 0.18, 0.38), vec3(0.55, 0.32, 0.42), mix(vec3(0.85, 0.45, 0.35), vec3(0.95, 0.55, 0.25), facing),
        mix(vec3(0.92, 0.70, 0.52), vec3(1.0, 0.82, 0.55), facing), vec3(0.45, 0.30, 0.25));
    sky = mix(sky, vec3(0.95, 0.75, 0.55), exp(-abs(h) * 12.0) * 0.45);
    float sd = max(dot(d, sun), 0.0);
    sky += vec3(1.0, 0.6, 0.25) * (pow(sd, 4.0) * 0.35 + pow(sd, 400.0) * 1.0);
    if (h > 0.0) {
        vec2 p = planeUV(d, 0.12);
        float n = noise(vec2(p.x * 0.4, p.y * 3.0));
        float streak = smoothstep(0.55, 0.8, n) * smoothstep(0.02, 0.2, h);
        sky = mix(sky, mix(vec3(0.95, 0.65, 0.55), vec3(1.0, 0.85, 0.65), facing), streak * 0.6);
    }
    return sky;
}

vec3 morningMist(vec3 d) {
    float h = d.y;
    vec3 sun = normalize(vec3(1.0, 0.12, 0.0));
    vec3 sky = gradient(h, vec3(0.42, 0.62, 0.88), vec3(0.58, 0.74, 0.92), vec3(0.80, 0.86, 0.92), vec3(0.96, 0.93, 0.86), vec3(0.85, 0.87, 0.88));
    float sd = max(dot(d, sun), 0.0);
    sky += vec3(1.0, 0.9, 0.7) * (pow(sd, 6.0) * 0.3 + pow(sd, 500.0));
    if (h > 0.0) {
        float n = noise(planeUV(d, 0.2));
        float cover = smoothstep(0.55, 0.8, n) * smoothstep(0.0, 0.2, h);
        sky = mix(sky, vec3(1.0, 0.98, 0.95), cover * 0.7);
    }
    float mist = exp(-abs(h - 0.02) * 9.0);
    float drift = noise(vec2(atan(d.z, d.x) / (2.0 * PI) * 3.0 + ModelOffset.x, 0.5));
    return mix(sky, vec3(0.95, 0.95, 0.94), mist * (0.6 + 0.3 * drift));
}

vec3 nebula(vec3 d, float time) {
    vec3 sky = vec3(0.01, 0.01, 0.03);
    vec2 uv = vec2(atan(d.z, d.x) / (2.0 * PI), acos(clamp(d.y, -1.0, 1.0)) / PI);
    float n1 = noise(uv * vec2(2.0, 1.0) + ModelOffset.xy * 0.2);
    float n2 = noise(uv * vec2(3.0, 1.5) + 0.5 - ModelOffset.yx * 0.15);
    float cloud = smoothstep(0.42, 0.85, n1);
    vec3 col = mix(vec3(0.85, 0.20, 0.65), vec3(0.15, 0.65, 0.95), smoothstep(0.3, 0.75, n2));
    sky += col * cloud * 0.75;
    sky += vec3(0.6, 0.4, 0.9) * pow(smoothstep(0.6, 0.95, n1 * n2 * 1.6), 2.0) * 0.5;
    sky += vec3(stars(d, 0.006, time));
    return sky;
}

vec3 presetSky(int preset, vec3 d, float time) {
    vec3 sunsetSun = normalize(vec3(-1.0, 0.06, 0.0));
    if (preset == 1) return night(d, time, 0.006);
    if (preset == 2) return aurora(d, time);
    if (preset == 3) return storm(d, time);
    if (preset == 4) return desertDusk(d, sunsetSun);
    if (preset == 5) return morningMist(d);
    if (preset == 6) return nebula(d, time);
    return sunsetClouds(d, sunsetSun, TextureMat[0].rgb, TextureMat[1].rgb, TextureMat[2].rgb, TextureMat[3].rgb);
}

void main() {
    vec3 d = normalize(direction);
    float time = TextureMat[0].w;
    int preset = int(ModelOffset.z + 0.5);
    float fade = clamp(TextureMat[2].w, 0.0, 1.0);
    vec3 sky = presetSky(preset, d, time);
    if (fade > 0.001) {
        int nightPreset = int(TextureMat[1].w + 0.5);
        sky = mix(sky, presetSky(nightPreset, d, time), smoothstep(0.0, 1.0, fade));
    }
    fragColor = vec4(sky * ColorModulator.rgb, 1.0);
}
