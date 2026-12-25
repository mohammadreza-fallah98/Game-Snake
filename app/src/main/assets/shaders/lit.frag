precision mediump float;
uniform vec3 uTint;
uniform float uGlow;
uniform vec3 uEye;
uniform vec2 uFog;
uniform vec3 uFogColor;
varying vec3 vNormal;
varying vec3 vWorld;
varying vec4 vColor;

void main() {
    vec3 n = normalize(vNormal);
    vec3 v = normalize(uEye - vWorld);
    vec3 light = normalize(vec3(0.45, 0.85, 0.35));
    vec3 albedo = mix(vColor.rgb, vColor.rgb * uTint, vColor.a);
    float diffuse = max(dot(n, light), 0.0);
    vec3 ambient = mix(vec3(0.28, 0.18, 0.40), vec3(0.50, 0.54, 0.72), 0.5 + 0.5 * n.y);
    float specular = pow(max(dot(n, normalize(light + v)), 0.0), 36.0);
    float rim = pow(1.0 - clamp(dot(n, v), 0.0, 1.0), 3.0);
    vec3 color = albedo * (ambient + diffuse * vec3(0.78, 0.72, 0.62) + uGlow)
            + specular * 0.35 + rim * vec3(0.20, 0.14, 0.38);
    float fog = smoothstep(uFog.x, uFog.y, length(vWorld.xz));
    gl_FragColor = vec4(mix(color, uFogColor, fog), 1.0);
}
