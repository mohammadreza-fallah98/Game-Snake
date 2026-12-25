#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform vec3 uRight;
uniform vec3 uUp;
uniform vec3 uForward;
uniform vec2 uTan;
uniform float uTime;
uniform vec3 uFogColor;
uniform vec3 uTop;
uniform vec3 uHorizon;
uniform vec3 uHill;
uniform vec3 uMoon;
uniform float uStars;
varying vec2 vScreen;

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
}

void main() {
    vec3 ray = normalize(uForward + uRight * vScreen.x * uTan.x + uUp * vScreen.y * uTan.y);
    float height = clamp(ray.y * 4.0, 0.0, 1.0);
    vec3 color = mix(uHorizon, uTop, sqrt(height));

    // ماه، شفق و کوه‌های دوردست
    float angle = atan(ray.x, -ray.z);
    float toMoon = dot(ray, normalize(vec3(-0.16, 0.12, -1.0)));
    color += pow(max(toMoon, 0.0), 160.0) * uMoon * 0.35;
    float moon = smoothstep(0.99915, 0.99935, toMoon);
    color = mix(color, uMoon, moon);

    float aurora = exp(-abs(ray.y - 0.15 - 0.04 * sin(angle * 4.0 + uTime * 0.5)) * 22.0);
    color += aurora * uStars * vec3(0.05, 0.30, 0.30) * (0.6 + 0.4 * sin(angle * 9.0 - uTime));

    vec3 point = ray * 90.0;
    vec3 grid = floor(point);
    float star = step(0.965, hash(grid)) * smoothstep(0.34, 0.06, length(fract(point) - 0.5));
    float twinkle = 0.6 + 0.4 * sin(uTime * 3.0 + hash(grid + 7.0) * 30.0);
    color += star * twinkle * height * 1.4 * uStars;

    float ridge = 0.046 + 0.026 * sin(angle * 5.0) + 0.015 * sin(angle * 11.0 + 1.7) + 0.008 * sin(angle * 23.0);
    if (ray.y < ridge) color = mix(uFogColor, uHill, smoothstep(0.0, 0.025, ray.y));
    gl_FragColor = vec4(color, 1.0);
}
