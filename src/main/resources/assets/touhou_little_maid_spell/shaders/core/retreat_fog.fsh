#version 330

uniform sampler2D Sampler0; // 不透明雾气底图
uniform sampler2D Sampler1; // 光束
uniform sampler2D Sampler2; // 雾中光点
uniform sampler2D Sampler3; // 灰度揭幕顺序图

in vec2 texCoord0;
// 红绿蓝三个通道依次是底图、光束、光点的不透明度，透明通道是揭幕进度
in vec4 vertexColor;

out vec4 fragColor;

// 先把雾气各层合成一组，再统一套用揭幕遮罩
vec4 over(vec4 under, vec4 layer, float opacity) {
    float alpha = layer.a * opacity;
    return vec4(layer.rgb * alpha, alpha) + under * (1.0 - alpha);
}

void main() {
    float reveal = vertexColor.a;
    vec4 fog = over(vec4(0.0), vec4(texture(Sampler0, texCoord0).rgb, 1.0), vertexColor.r);
    fog = over(fog, texture(Sampler1, texCoord0), vertexColor.g);
    fog = over(fog, texture(Sampler2, texCoord0), vertexColor.b);

    float radius = mix(0.018, 1.105, reveal);
    float order = texture(Sampler3, texCoord0).r;
    float band = floor(clamp((radius - order) / 0.105, 0.0, 1.0) * 4.0 + 0.5) / 4.0;
    float hole = band * smoothstep(0.0, 0.20, reveal);
    // 输出预乘透明度的颜色，离屏贴图贴回屏幕时按预乘混合
    fragColor = fog * (1.0 - hole);
}
