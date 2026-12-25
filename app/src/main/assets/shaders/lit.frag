precision mediump float;
uniform vec3 uTint;
uniform float uGlow;
uniform vec3 uEye;
uniform vec2 uFog;
uniform vec3 uFogColor;
uniform vec3 uSkyLight;
uniform vec3 uGroundLight;
uniform vec3 uSun;
varying vec3 vNormal;
varying vec3 vWorld;
varying vec4 vColor;

void main() {
    vec3 n = normalize(vNormal);
    vec3 v = normalize(uEye - vWorld);
    vec3 light = normalize(vec3(0.45, 0.85, 0.35));
    vec3 albedo = mix(vColor.rgb, vColor.rgb * uTint, vColor.a);
    float diffuse = max(dot(n, light), 0.0);
    vec3 ambient = mix(uGroundLight, uSkyLight, 0.5 + 0.5 * n.y);
    float specular = pow(max(dot(n, normalize(light + v)), 0.0), 36.0);
    float rim = pow(1.0 - clamp(dot(n, v), 0.0, 1.0), 3.0);
    vec3 color = albedo * (ambient + diffuse * uSun + uGlow)
            + specular * 0.35 + rim * vec3(0.20, 0.14, 0.38);
    float fog = smoothstep(uFog.x, uFog.y, length(vWorld.xz));
    gl_FragColor = vec4(mix(color, uFogColor, fog), 1.0);
}
