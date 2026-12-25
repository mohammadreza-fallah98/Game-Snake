#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform float uTime;
uniform float uOutsideDim;
uniform vec2 uBoard;
uniform vec2 uFog;
uniform vec3 uFogColor;
varying vec2 vLocal;
varying vec2 vBoard;

void main() {
    vec2 cell = floor(vBoard);
    float checker = mod(cell.x + cell.y, 2.0);
    vec3 color = mix(vec3(0.085, 0.055, 0.19), vec3(0.115, 0.075, 0.245), checker);

    vec2 inCell = abs(fract(vBoard) - 0.5);
    float line = smoothstep(0.455, 0.5, max(inCell.x, inCell.y));
    color += line * vec3(0.10, 0.08, 0.20);

    // خط‌های نورانی مرز برد (دروازه به سمت مقابل)
    vec2 toEdge = abs(mod(vBoard + uBoard * 0.5, uBoard) - uBoard * 0.5);
    float nearest = min(toEdge.x, toEdge.y);
    float pulse = 0.75 + 0.25 * sin(uTime * 3.0 + (vBoard.x + vBoard.y) * 0.6);
    vec3 portal = mix(vec3(0.30, 0.85, 1.0), vec3(0.90, 0.40, 1.0), 0.5 + 0.5 * sin((vBoard.x - vBoard.y) * 0.22 + uTime));
    color += portal * (exp(-nearest * 14.0) * 0.9 + exp(-nearest * 2.6) * 0.22) * pulse;

    // در نمای بالا بیرون از برد تیره می‌شود
    float outside = step(uBoard.x * 0.5 + 0.08, abs(vLocal.x));
    outside = max(outside, step(uBoard.y * 0.5 + 0.08, abs(vLocal.y)));
    color *= 1.0 - outside * uOutsideDim;

    float fog = smoothstep(uFog.x, uFog.y, length(vLocal));
    gl_FragColor = vec4(mix(color, uFogColor, fog), 1.0);
}
