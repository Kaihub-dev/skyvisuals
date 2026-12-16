#version 330

// Image sky. ModelOffset.xy = UV scroll (texture widths), ModelOffset.z = blend Sampler0 -> Sampler1.
// ColorModulator.rgb = tint * brightness. TextureMat[0].w = 1 for the resource-pack 3x2 face grid, 0 for a 2:1
// equirectangular panorama. In grid mode ModelOffset.x turns the sky around the vertical axis (1 = full turn).
//
// 3x2 grid (OptiFine / MCPatcher / FabricSkyBoxes layout):
//   row 0: bottom (north at its top edge) | top (north at its bottom edge) | south
//   row 1: west | north | east            (side faces upright, sky at the top of the cell)
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec3 direction;
out vec4 fragColor;

const float PI = 3.14159265358979;

// Face-local uv (0..1, v down) for a side face looking along f with r to the right.
vec2 side(vec3 d, vec3 f, vec3 r) {
    float k = dot(d, f);
    return vec2(0.5 + 0.5 * dot(d, r) / k, 0.5 - 0.5 * d.y / k);
}

vec2 gridUv(vec3 d, vec2 size) {
    vec3 a = abs(d);
    vec2 cell;
    vec2 uv;
    if (a.y >= a.x && a.y >= a.z) {
        if (d.y > 0.0) {   // top: north at the bottom edge, east to the right
            cell = vec2(1.0, 0.0);
            uv = vec2(0.5 + 0.5 * d.x / d.y, 0.5 - 0.5 * d.z / d.y);
        } else {           // bottom: north at the top edge, east to the right
            cell = vec2(0.0, 0.0);
            uv = vec2(0.5 + 0.5 * d.x / -d.y, 0.5 + 0.5 * d.z / -d.y);
        }
    } else if (a.x >= a.z) {
        if (d.x > 0.0) { cell = vec2(2.0, 1.0); uv = side(d, vec3(1, 0, 0), vec3(0, 0, 1)); }   // east
        else           { cell = vec2(0.0, 1.0); uv = side(d, vec3(-1, 0, 0), vec3(0, 0, -1)); } // west
    } else {
        if (d.z < 0.0) { cell = vec2(1.0, 1.0); uv = side(d, vec3(0, 0, -1), vec3(1, 0, 0)); }  // north
        else           { cell = vec2(2.0, 0.0); uv = side(d, vec3(0, 0, 1), vec3(-1, 0, 0)); }  // south
    }
    // Keep half a texel inside the cell so linear filtering never reads the neighbouring face.
    vec2 cellSize = size / vec2(3.0, 2.0);
    vec2 inset = 0.5 / cellSize;
    uv = clamp(uv, inset, 1.0 - inset);
    return (cell + uv) / vec2(3.0, 2.0);
}

void main() {
    vec3 d = normalize(direction);
    if (TextureMat[0].w > 0.5) {
        float turn = ModelOffset.x * 2.0 * PI;
        float c = cos(turn);
        float s = sin(turn);
        d = vec3(c * d.x - s * d.z, d.y, s * d.x + c * d.z);
        vec4 a = textureLod(Sampler0, gridUv(d, vec2(textureSize(Sampler0, 0))), 0.0);
        vec4 b = textureLod(Sampler1, gridUv(d, vec2(textureSize(Sampler1, 0))), 0.0);
        fragColor = vec4(mix(a.rgb, b.rgb, clamp(ModelOffset.z, 0.0, 1.0)) * ColorModulator.rgb, 1.0);
        return;
    }
    float u = atan(d.z, d.x) / (2.0 * PI) + 0.5;
    float v = acos(clamp(d.y, -1.0, 1.0)) / PI;
    vec2 uv = vec2(u, v) + ModelOffset.xy;

    // Derivatives from a seam-free longitude so the u wrap does not pick the smallest mip / show a line.
    vec2 gx = dFdx(uv);
    vec2 gy = dFdy(uv);
    if (abs(gx.x) > 0.5) gx.x -= sign(gx.x);
    if (abs(gy.x) > 0.5) gy.x -= sign(gy.x);

    vec4 a = textureGrad(Sampler0, uv, gx, gy);
    vec4 b = textureGrad(Sampler1, uv, gx, gy);
    vec3 c = mix(a.rgb, b.rgb, clamp(ModelOffset.z, 0.0, 1.0));
    fragColor = vec4(c * ColorModulator.rgb, 1.0);
}
