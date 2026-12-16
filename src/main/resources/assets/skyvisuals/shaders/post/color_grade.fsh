#version 330

// Colour grading of the world image: tint, saturation, contrast, brightness, vignette, mixed in by Strength.
uniform sampler2D InSampler;

layout(std140) uniform ColorGradeConfig {
    vec4 Tint;      // rgb multiplier, a = strength
    vec4 Params;    // saturation, contrast, brightness, vignette
    vec4 Shadows;   // rgb added in the dark parts (split toning), a = sepia amount
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec3 src = texture(InSampler, texCoord).rgb;
    vec3 c = src * Tint.rgb;
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    vec3 sepia = vec3(dot(c, vec3(0.393, 0.769, 0.189)), dot(c, vec3(0.349, 0.686, 0.168)), dot(c, vec3(0.272, 0.534, 0.131)));
    c = mix(c, sepia, Shadows.a);
    c = mix(vec3(luma), c, Params.x);
    c = (c - 0.5) * Params.y + 0.5;
    c += Params.z;
    c += Shadows.rgb * (1.0 - smoothstep(0.0, 0.6, luma));
    vec2 d = texCoord - 0.5;
    c *= 1.0 - Params.w * smoothstep(0.25, 0.75, length(d) * 1.4);
    fragColor = vec4(mix(src, clamp(c, 0.0, 1.0), Tint.a), 1.0);
}
