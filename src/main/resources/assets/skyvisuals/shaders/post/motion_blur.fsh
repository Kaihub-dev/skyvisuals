#version 330

// Exponential frame accumulation: out = mix(current, history, Weight).
uniform sampler2D CurrentSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform MotionBlurConfig {
    float Weight;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 current = texture(CurrentSampler, texCoord);
    vec4 history = texture(HistorySampler, texCoord);
    fragColor = vec4(mix(current.rgb, history.rgb, clamp(Weight, 0.0, 0.98)), 1.0);
}
