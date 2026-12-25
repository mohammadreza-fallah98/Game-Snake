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
uniform vec3 uTileA;
uniform vec3 uTileB;
uniform vec3 uLine;
uniform vec3 uEdgeA;
uniform vec3 uEdgeB;
uniform float uPattern;
varying vec2 vLocal;
varying vec2 vBoard;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 cell = floor(vBoard);
    float checker = mod(cell.x + cell.y, 2.0);
    vec3 color = mix(uTileA, uTileB, checker);
    // هر طرح دوره‌اش اندازه‌ی زمین است تا روی مرز درز نیفتد
    vec2 wrapped = mod(vBoard, uBoard);
    if (uPattern > 3.5) {
        float hue = (cell.x + cell.y) * 0.45 - uTime * 0.8;
        color = mix(color, 0.5 + 0.45 * cos(hue + vec3(0.0, 2.1, 4.2)), 0.22);
    } else if (uPattern > 2.5) {
        float dotted = step(0.90, hash(floor(wrapped * 5.0)));
        color += dotted * uLine * 0.8;
    } else if (uPattern > 1.5) {
        vec2 f = fract(vBoard);
        float seed = hash(mod(cell, uBoard));
        float crack = abs(f.y - 0.5 - (seed - 0.5) * 0.6 - sin(f.x * 6.2832) * 0.12);
        color = mix(color, uLine, step(0.62, seed) * smoothstep(0.07, 0.0, crack) * 0.9);
    } else if (uPattern > 0.5) {
        float wave = sin(vBoard.y * 6.2832 + sin(vBoard.x * 6.2832 * 3.0 / uBoard.x) * 2.5 + uTime * 0.6);
        color = mix(color, uLine, smoothstep(0.75, 1.0, wave) * 0.55);
    }

    vec2 inCell = abs(fract(vBoard) - 0.5);
    float line = smoothstep(0.455, 0.5, max(inCell.x, inCell.y));
    color = mix(color, uLine, line * 0.6);

    // خط‌های نورانی مرز برد (دروازه به سمت مقابل)
    vec2 toEdge = abs(mod(vBoard + uBoard * 0.5, uBoard) - uBoard * 0.5);
    float nearest = min(toEdge.x, toEdge.y);
    float pulse = 0.75 + 0.25 * sin(uTime * 3.0 + (vBoard.x + vBoard.y) * 0.6);
    vec3 portal = mix(uEdgeA, uEdgeB, 0.5 + 0.5 * sin((vBoard.x - vBoard.y) * 0.22 + uTime));
    color += portal * (exp(-nearest * 14.0) * 0.9 + exp(-nearest * 2.6) * 0.22) * pulse;

    // در نمای بالا بیرون از برد تیره می‌شود
    float outside = step(uBoard.x * 0.5 + 0.08, abs(vLocal.x));
    outside = max(outside, step(uBoard.y * 0.5 + 0.08, abs(vLocal.y)));
    color *= 1.0 - outside * uOutsideDim;

    float fog = smoothstep(uFog.x, uFog.y, length(vLocal));
    gl_FragColor = vec4(mix(color, uFogColor, fog), 1.0);
}
