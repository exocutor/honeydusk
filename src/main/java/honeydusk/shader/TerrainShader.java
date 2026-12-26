package honeydusk.shader;

import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import honeydusk.Platform;

public final class TerrainShader {
    private static final String PLACE = "vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;", PLACE_BY_SECTION = "vec3 pos = Position + ModelOffset;";
    // the game reads a vertex out of its face's record, where the marks and the lamp tints of render/Faces lie as well
    private static final String DECODE = "VertexData vertexData = decodeVertex(TerrainVertexBuffer, BufferStartOffsets, gl_VertexIndex);";
    private static final String FACE_COLOR = "vec4 color = vec4(unpackUnorm(colorPacked).yzw * brightness, 1.0f) ;";
    // NeoForge's own copy of the shader also takes the colour baked into the model
    private static final String FACE_COLOR_BAKED = """
        vec4 unpackedColor = unpackUnorm(colorPacked);
            vec4 color = vec4(unpackedColor.yzw * brightness, unpackedColor.x) * unpackUnorm(bakedPackedData2.y);""";
    private static final String MARKED_COLOR = """
        uint honeyduskSpared = packedData1.x >> 24u;
            float honeyduskAlpha = ((honeyduskSpared >> uint(cornerID)) & 1u) == 1u ? 1.0 : float(colorPacked & 0xFFu) / 255.0;
            uint honeyduskLost = ((cornerID < 2 ? packedData2.z : packedData2.w) >> (16u * (uint(cornerID) & 1u))) & 0xFFFFu;
            vec3 honeyduskTint = 1.0 - vec3(float(honeyduskLost >> 11u) / 31.0, float((honeyduskLost >> 5u) & 63u) / 63.0, float(honeyduskLost & 31u) / 31.0);
            vec4 color = vec4(unpackUnorm(colorPacked).yzw * brightness * honeyduskTint, honeyduskAlpha);""";
    private static final String CLOCK = """
        layout(std140) uniform Globals {
            vec2 ScreenSize;
            float GlintAlpha;
            float GameTime;
            int MenuBlurRadius;
        };

        """;
    // the line that lights a vertex, the lightmap lookup has had more than one name
    private static final Pattern LIT = Pattern.compile("vertexColor = Color \\* (\\w+)\\(Sampler2, UV2\\);");
    // the line of the pass that writes only alpha, which keeps the vertex colour as it is
    private static final String PLAIN = "vertexColor = Color;";
    private static final String MOTION = """

            // the game's time runs from 0 to 1 in a day, so everything below turns a whole number of times in it
            float honeyduskMark = (1.0 - Color.a) * 12.75;
            int honeyduskKind = int(honeyduskMark + 0.5);
            bool honeyduskMoves = honeyduskKind >= 1 && honeyduskKind <= 7 && abs(honeyduskMark - float(honeyduskKind)) < 0.05;
            float honeyduskSheen = 1.0;
            #ifndef HONEYDUSK_FAR
            // the wind shows near the viewer and dies away smoothly with distance
            float honeyduskWind = HoneyduskStrength.x;
            float honeyduskNear = 1.0 - smoothstep(20.0, 44.0, length(pos));
            if (honeyduskMoves && (honeyduskKind == 1 || honeyduskKind == 2 || honeyduskKind == 5)) {
                float honeyduskSeen = 1.0 - smoothstep(32.0, 68.0, length(pos));
                if (honeyduskSeen > 0.0) {
                    vec2 honeyduskSpot = pos.xz + HoneyduskWind.zw;
                    float honeyduskForce = length(HoneyduskWind.xy);
                    float honeyduskGust = honeyduskKind == 5 ? 0.0 : honeyduskGusts(honeyduskSpot, HoneyduskGust.xyz);
                    if (honeyduskKind == 2) {
                        float honeyduskOpen = smoothstep(0.35, 0.9, honeyduskSkyward(UV2));
                        vec2 honeyduskBow = honeyduskStem(honeyduskSpot, GameTime, HoneyduskWind.xy, honeyduskGust, honeyduskOpen) * honeyduskWind * honeyduskSeen;
                        float honeyduskDown = dot(honeyduskBow, honeyduskBow) * 0.6;
                        honeyduskTrodden(pos, honeyduskBow, honeyduskDown);
                        pos += vec3(honeyduskBow.x, -honeyduskDown, honeyduskBow.y);
                        // the bowed blades turn their pale sides up, so a gust is seen running over the land
                        honeyduskSheen += (0.24 * honeyduskGust - 0.05) * min(1.0, honeyduskForce * 2.0) * honeyduskOpen * min(1.0, honeyduskWind) * honeyduskSeen;
                    } else if (honeyduskKind == 1) {
                        pos += honeyduskLeaf(honeyduskSpot, Position.y, GameTime, HoneyduskWind.xy, honeyduskGust) * honeyduskWind * honeyduskSeen;
                        honeyduskSheen += (0.11 * honeyduskGust - 0.02) * min(1.0, honeyduskForce * 2.0) * min(1.0, honeyduskWind) * honeyduskSeen;
                    } else {
                        // what grows in water or in still air rocks slowly to and fro
                        pos.xz += vec2(sin(GameTime * 1884.9556 + dot(honeyduskSpot, vec2(0.5890, 0.3927))), cos(GameTime * 1507.9645 + dot(honeyduskSpot, vec2(0.4418, -0.6381)))) * vec2(0.085, 0.07) * honeyduskWind * honeyduskSeen;
                    }
                }
            } else if (honeyduskMoves && honeyduskKind != 7 && honeyduskNear > 0.0) {
                vec3 honeyduskPlace = Position;
                if (honeyduskKind == 4) {
                    // a hanging lantern swings from the middle of its block's top, each lantern a little out of step
                    vec3 honeyduskBlock = floor(vec3(Position.x, Position.y - 0.001, Position.z));
                    vec3 honeyduskHang = honeyduskBlock + vec3(0.5, 1.0, 0.5);
                    float honeyduskPhase = dot(honeyduskBlock, vec3(1.7, 0.9, 2.3));
                    float honeyduskTiltX = sin(GameTime * 2400.1768 + honeyduskPhase) * 0.11 * HoneyduskStrength.y * honeyduskNear;
                    float honeyduskTiltZ = cos(GameTime * 1897.5220 + honeyduskPhase * 1.3) * 0.08 * HoneyduskStrength.y * honeyduskNear;
                    vec3 honeyduskArm = Position - honeyduskHang;
                    vec3 honeyduskSwung = vec3(honeyduskArm.x, honeyduskArm.y * cos(honeyduskTiltX) - honeyduskArm.z * sin(honeyduskTiltX), honeyduskArm.y * sin(honeyduskTiltX) + honeyduskArm.z * cos(honeyduskTiltX));
                    honeyduskSwung = vec3(honeyduskSwung.x * cos(honeyduskTiltZ) - honeyduskSwung.y * sin(honeyduskTiltZ), honeyduskSwung.x * sin(honeyduskTiltZ) + honeyduskSwung.y * cos(honeyduskTiltZ), honeyduskSwung.z);
                    pos += honeyduskSwung - honeyduskArm;
                } else {
                    pos.y += (sin(GameTime * 3769.9112 + honeyduskPlace.x * 0.7853982 + honeyduskPlace.z * 0.3926991)
                            + cos(GameTime * 3015.9289 + honeyduskPlace.z * 0.7853982 - honeyduskPlace.x * 0.3926991)) * 0.035 * HoneyduskStrength.z * honeyduskNear - 0.03 * max(1.0, HoneyduskStrength.z);
                }
            }
            #endif
            if (honeyduskMoves && honeyduskKind >= 6) {
                // foam thinner than a pixel would break into dots, it sinks under the water and dims before that
                float honeyduskThick = 0.0625 * abs(pos.y) / max(dot(pos, pos), 0.01) * abs(ProjMat[1][1]) * ScreenSize.y;
                float honeyduskSunk = 1.0 - smoothstep(0.6, 1.5, honeyduskThick);
                pos.y -= 0.07 * honeyduskSunk;
                honeyduskSheen = 1.0 - 0.6 * honeyduskSunk;
            }
        """;    
    private static final String TRODDEN = """
        float honeyduskSkyward(ivec2 light) { return float(light.y) / 240.0; }

        float honeyduskSkyward(vec2 light) { return light.y * 255.0 / 240.0; }

        // a plant bends away from the feet that tread it, and rises slowly behind them
        void honeyduskTrodden(vec3 at, inout vec2 bow, inout float down) {
            if (dot(at, at) > HoneyduskGust.w) return;
            for (int i = 0; i < 8; i++) {
                vec4 foot = HoneyduskFeet[i * 2], trail = HoneyduskFeet[i * 2 + 1];
                if (trail.w <= 0.0) continue;
                vec2 way = trail.xz - foot.xz, off = at.xz - foot.xz;
                float along = clamp(dot(off, way) / max(dot(way, way), 0.0001), 0.0, 1.0);
                off -= way * along;
                float away = length(off), high = at.y - mix(foot.y, trail.y, along);
                float press = (1.0 - smoothstep(0.15, 1.0, away / foot.w)) * (1.0 - 0.8 * along) * trail.w * smoothstep(-0.5, 0.0, high) * (1.0 - smoothstep(1.1, 1.9, high));
                bow += off / max(away, 0.08) * press * 0.5;
                down += press * 0.42;
            }
        }

        """;
    private static final Pattern TEXEL = Pattern.compile("(vec4 color = [^;\\n]*?) \\* vertexColor( \\* ColorModulator)?;");
    private static final String LAVA = """
        vec4 honeyduskTexel(vec4 texel, vec4 tint) {
            if (abs(tint.a - 0.749) > 0.01) return texel * tint;
            float heat = clamp((texel.g - 0.3) / 0.62, 0.0, 1.0);
            vec3 hue = min(tint.rgb * 1.12, vec3(1.0));
            vec3 glow = heat < 0.5 ? mix(hue * 0.5, hue, heat * 2.0) : mix(hue, mix(hue, vec3(1.0, 1.0, 0.92), 0.8), (heat - 0.5) * (heat - 0.5) * 4.0);
            float own = clamp(length(hue - vec3(1.0, 0.63, 0.17)) * 3.5, 0.0, 1.0);
            return vec4(mix(texel.rgb, glow, own), texel.a);
        }

        """;
    // the haze's light and the lights carried about, as they end the game's shared block of shader values. every corner asks for the first, so they stand beside the camera's
    private static final String GLOBALS = "uniform Globals {";
    private static final String CARRIED = """
            vec4 HoneyduskAir;
            vec4 HoneyduskOpen;
            vec4 HoneyduskFog;
            vec4 HoneyduskLightCount;
            vec4 HoneyduskLights[16];
            vec4 HoneyduskSunAcross;
            vec4 HoneyduskSunUp;
            vec4 HoneyduskSunDepth;
            vec4 HoneyduskSun;
            vec4 HoneyduskSunLook;
            vec4 HoneyduskSunBodies;
            vec4 HoneyduskSunBodyEdges;
            vec4 HoneyduskWind;
            vec4 HoneyduskGust;
            vec4 HoneyduskStrength;
            vec4 HoneyduskFeet[16];
            vec4 HoneyduskPicture;
        """;
    // a carried light raises the land's block light the way a lamp would, falling a level each block away
    private static final String LIT_BY = """
        ivec2 honeyduskLit(ivec2 light, vec3 at) {
            int lights = int(HoneyduskLightCount.x + 0.5);
            // land past the furthest reach of them all needs no look at each
            if (lights == 0 || dot(at, at) > HoneyduskLightCount.y) return light;
            float block = float(light.x);
            for (int i = 0; i < lights; i++) {
                block = max(block, (HoneyduskLights[i].w - length(HoneyduskLights[i].xyz - at)) * 16.0);
            }
            return ivec2(int(min(block, 240.0)), light.y);
        }

        vec2 honeyduskLit(vec2 light, vec3 at) {
            return vec2(honeyduskLit(ivec2(light * 255.0 + 0.5), at)) / 255.0;
        }

        #ifdef HONEYDUSK_FAR
        #define honeyduskLit(light, at) (light)
        #endif

        """;
    // where the light's map of depths is drawn, only the shape of the land counts
    private static final String CAST = """
        #ifdef HONEYDUSK_SUN_MAP
        #define sample_lightmap(map, light) vec4(1.0)
        #endif

        """;
    private static final String CAST_THROUGH = """
        #ifdef HONEYDUSK_SUN_MAP
        void main() {
            #ifdef ALPHA_CUTOUT
            if (textureLod(Sampler0, texCoord0, 0.0).a < ALPHA_CUTOUT) discard;
            #endif
        }
        #else
        """;
    // a place in the shade keeps this much of the sky's light
    private static final String SHADED = """
        vec2 honeyduskShaded(vec2 light) { return vec2(light.x, min(light.y, HoneyduskSunLook.x * 16.0 / 255.0)); }

        ivec2 honeyduskShaded(ivec2 light) { return ivec2(light.x, min(light.y, int(HoneyduskSunLook.x * 16.0))); }

        """;
    // what follows is left out for land that nothing but the haze touches
    private static final String NEAR = "#ifndef " + honeydusk.render.FarLand.FLAG + "\n";
    private static final Pattern LIGHTMAP = Pattern.compile("(\\w+)\\(Sampler2, honeyduskLit\\(UV2, pos\\)\\)");
    private static final Pattern TEXTURED = Pattern.compile("texCoord0 = [^;\\n]+;");
    private static final String SHADE = """

            #ifndef HONEYDUSK_FAR
            honeyduskPlace = honeyduskStill;
            honeyduskShade = vec3(1.0);
            #ifndef OIT_ALPHA_ONLY
            // past the reach nothing asks for the shade
            if (HoneyduskSun.w > 0.0 && length(honeyduskStill) < abs(HoneyduskSunLook.w) + 2.0) {
                honeyduskShade = min(vec3(1.0), @LIGHT@(Sampler2, honeyduskShaded(honeyduskLit(UV2, pos))).rgb / max(@LIGHT@(Sampler2, honeyduskLit(UV2, pos)).rgb, vec3(0.002)));
            }
            #endif
            #ifdef HONEYDUSK_SUN_MAP
            gl_Position = ProjMat * ModelViewMat * vec4(honeyduskStill, 1.0);
            #endif
            #endif
        """;
    // what the sun or its shade makes of a colour: a face turned to the light looks for itself in the light's map, nine depths weighed so the edge is soft
    private static final String SUNLIGHT = """
        float honeyduskReached(sampler2D map, vec2 texel, float near, vec2 slope) {
            ivec2 middle = ivec2(floor(texel));
            vec2 off = fract(texel) - 0.5;
            vec3 weighX = vec3(0.5 * (0.5 - off.x) * (0.5 - off.x), 0.75 - off.x * off.x, 0.5 * (0.5 + off.x) * (0.5 + off.x));
            vec3 weighY = vec3(0.5 * (0.5 - off.y) * (0.5 - off.y), 0.75 - off.y * off.y, 0.5 * (0.5 + off.y) * (0.5 + off.y));
            vec3 acrossX = near + slope.x * (vec3(-1.0, 0.0, 1.0) - off.x), upY = slope.y * (vec3(-1.0, 0.0, 1.0) - off.y);
            #ifdef GL_ARB_texture_gather
            // each gather brings four depths: upper left, upper right, lower right, lower left
            vec2 one = 1.0 / vec2(textureSize(map, 0)), at = vec2(middle) * one;
            vec4 left = step(textureGather(map, at), acrossX.xyyx + upY.yyxx);
            vec2 right = step(textureGather(map, at + vec2(one.x, 0.0)).yz, acrossX.zz + upY.yx);
            vec2 above = step(textureGather(map, at + vec2(0.0, one.y)).xy, acrossX.xy + upY.zz);
            float corner = step(texelFetch(map, middle + 1, 0).r, acrossX.z + upY.z);
            return dot(weighX, vec3(left.w, left.z, right.y)) * weighY.x + dot(weighX, vec3(left.x, left.y, right.x)) * weighY.y + dot(weighX, vec3(above, corner)) * weighY.z;
            #else
            float lit = 0.0;
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) lit += weighX[x] * weighY[y] * step(texelFetch(map, middle + ivec2(x, y) - 1, 0).r, acrossX[x] + upY[y]);
            }
            return lit;
            #endif
        }

        // far off a texel of the map is about a pixel, so four depths do
        float honeyduskReachedFar(sampler2D map, vec2 texel, float near, vec2 slope) {
            ivec2 low = ivec2(floor(texel - 0.5));
            vec2 off = texel - vec2(low) - 0.5;
            #ifdef GL_ARB_texture_gather
            vec4 depths = textureGather(map, vec2(low + 1) / vec2(textureSize(map, 0))).wzxy;
            #else
            vec4 depths = vec4(texelFetch(map, low, 0).r, texelFetch(map, low + ivec2(1, 0), 0).r, texelFetch(map, low + ivec2(0, 1), 0).r, texelFetch(map, low + ivec2(1, 1), 0).r);
            #endif
            vec4 across = vec4(-off.x, 1.0 - off.x, -off.x, 1.0 - off.x), up = vec4(-off.y, -off.y, 1.0 - off.y, 1.0 - off.y);
            vec4 seen = step(depths, near + slope.x * across + slope.y * up);
            return mix(mix(seen.x, seen.y, off.x), mix(seen.z, seen.w, off.x), off.y);
        }

        vec3 honeyduskSunlight() {
            vec3 side = cross(dFdx(honeyduskPlace), dFdy(honeyduskPlace));
            float reach = abs(HoneyduskSunLook.w);
            float amount = HoneyduskSun.w * (1.0 - smoothstep(reach * 0.75, reach, length(honeyduskPlace)));
            float sky = 1.0 - honeyduskShade.g;
            if (amount <= 0.0 || sky < 0.004) return vec3(1.0);
            side = normalize(side);
            if (dot(side, honeyduskPlace) > 0.0) side = -side;
            vec3 flatness = abs(side);
            if (flatness.x > 0.985) side = vec3(sign(side.x), 0.0, 0.0);
            else if (flatness.y > 0.985) side = vec3(0.0, sign(side.y), 0.0);
            else if (flatness.z > 0.985) side = vec3(0.0, 0.0, sign(side.z));
            // crossed quads of plants take the light from anywhere
            bool plant = flatness.y < 0.2 && min(flatness.x, flatness.z) > 0.25;
            float facing = plant ? 1.0 : dot(side, HoneyduskSun.xyz);
            float turned = smoothstep(0.0, 0.14, facing);
            float lit = 0.0;
            if (turned > 0.0) {
                vec4 place = vec4(honeyduskPlace + (plant ? HoneyduskSun.xyz * 0.3 : vec3(0.0)), 1.0);
                vec3 spot = vec3(dot(HoneyduskSunAcross, place), dot(HoneyduskSunUp, place), dot(HoneyduskSunDepth, place));
                vec2 slope = plant ? vec2(0.0) : vec2(dot(side, HoneyduskSunAcross.xyz), dot(side, HoneyduskSunUp.xyz)) * (-HoneyduskSunBodies.w / max(facing, 0.05));
                vec2 texel = spot.xy * HoneyduskSunLook.y;
                lit = length(honeyduskPlace) < 40.0 ? honeyduskReached(HoneyduskSunMap, texel, spot.z + HoneyduskSunLook.z * 0.6, slope)
                        : honeyduskReachedFar(HoneyduskSunMap, texel, spot.z + HoneyduskSunLook.z * 0.6, slope);
                // creatures and other moving things have a finer map of their own about the camera
                float away = smoothstep(19.0, 24.0, length(honeyduskPlace));
                if (lit > 0.0 && away < 1.0 && all(greaterThan(vec4(spot.xy, HoneyduskSunBodyEdges.zw), vec4(HoneyduskSunBodyEdges.xy, spot.xy)))) {
                    float width = HoneyduskSunBodies.z * 1024.0;
                    lit = min(lit, max(away, honeyduskReached(HoneyduskBodyMap, (spot.xy - HoneyduskSunBodies.xy) * width,
                            spot.z + HoneyduskSunLook.z * 0.6, slope * HoneyduskSunLook.y / width)));
                }
            }
            // a face turned away is darkened less, the game shades its side already
            float dark = mix(0.7, 1.0 - lit, turned);
            // the lower the sun, the more golden its light, and the more a wall that faces it stands out
            vec3 warm = vec3(1.0);
            if (HoneyduskSunLook.w > 0.0) {
                warm += mix(vec3(0.17, 0.05, -0.15), vec3(0.08, 0.04, -0.04), smoothstep(0.15, 0.75, HoneyduskSun.y)) * sky;
                if (!plant) warm *= 1.0 + (0.34 * flatness.x + 0.12 * flatness.z) * smoothstep(0.15, 0.85, facing) * sky;
            }
            return mix(vec3(1.0), mix(warm, honeyduskShade * vec3(0.95, 0.98, 1.05), dark), amount);
        }

        """;
    // the game's own reading of the land's picture
    private static final String READING = "(UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, 1.0f / TextureSize) : sampleNearest(Sampler0, texCoord0, 1.0f / TextureSize))";
    // the same colours for less: the size of the picture on the screen gives one level to read at, where the game hands the card a slope
    private static final String READ = """
        vec4 honeyduskRead(sampler2D source, vec2 uv, vec2 size) {
            vec2 at = uv * size, du = dFdx(at) * HoneyduskPicture.x, dv = dFdy(at) * HoneyduskPicture.x, wide = sqrt(du * du + dv * dv);
        @SPREAD@    vec2 middle = round(at) - 0.5;
            vec2 near = (middle + clamp((at - middle - 0.5) / wide + 0.5, 0.0, 1.0)) / size;
            vec4 color = textureLod(source, near, 0.5 * log2(max(dot(du, du), dot(dv, dv))));
            return @MIXED@;
        }

        """;
    // anisotropic filtering cannot do without the slope
    private static final String READ_SLOPED = """
        vec4 honeyduskRead(sampler2D source, vec2 uv, vec2 size) {
            vec2 du = dFdx(uv) * HoneyduskPicture.x, dv = dFdy(uv) * HoneyduskPicture.x;
            return sampleNearest(source, uv, 1.0 / size, du, dv, sqrt(du * du + dv * dv));
        }

        """;
    // four soft samples, taken only where the picture is small enough for them to show
    private static final String SPREAD = """
            vec2 texel = 1.0 / size;
            float least = min(texel.x, texel.y);
            float soft = smoothstep(least, least * 2.0, max(wide.x * texel.x, wide.y * texel.y));
            vec4 spread = vec4(0.0);
            if (soft > 0.0) {
                vec2 runX = du * texel, runY = dv * texel;
                float level = max(0.0, 0.25 * log2(dot(runX, runX) * dot(runY, runY)) - log2(least));
                spread = 0.25 * (textureLod(source, uv + vec2(0.125, 0.375) * texel, level) + textureLod(source, uv - vec2(0.125, 0.375) * texel, level)
                        + textureLod(source, uv + vec2(0.375, -0.125) * texel, level) + textureLod(source, uv - vec2(0.375, -0.125) * texel, level));
                if (soft >= 1.0) return spread;
            }
        """.indent(4);
    // the fog and the fade of land that has just come into sight in one step from the fog's colour to the land's
    private static final String FOG_STEP = """
        float honeyduskFog = clamp(max((sphericalVertexDistance - FogEnvironmentalStart) / max(FogEnvironmentalEnd - FogEnvironmentalStart, 0.0001),
                    (cylindricalVertexDistance - FogRenderDistanceStart) / max(FogRenderDistanceEnd - FogRenderDistanceStart, 0.0001)), 0.0, 1.0);
            fragColor = vec4(mix(FogColor.rgb, color.rgb, @SEEN@ * (1.0 - honeyduskFog@SHARE@)), color.a);
        """;
    private static final Pattern FADED = Pattern.compile("color = mix\\(FogColor \\* vec4\\(1, 1, 1, color\\.a\\), color, (\\w+)\\);");
    private static final Pattern FOGGED = Pattern.compile("fragColor = (calculateFinalColor\\(color\\)|apply_fog\\(color, sphericalVertexDistance, cylindricalVertexDistance, [^;]*, FogColor\\));");
    // see-through land drawn in any order and fog that takes the colour of the sky behind it are left to the game
    private static final String GAME_FOG = "#if defined(OIT_ACCUMULATE) || defined(OIT_ALPHA_ONLY) || defined(IMPROVED_FOG)\n    ";
    // while the picture is gathered over the frames, solid land says in its alpha whether it moves by itself, and what is drawn over it raises that
    private static final String MARK = """

            #ifndef OIT_ACCUMULATE
            #ifdef ALPHA_CUTOUT
            if (ALPHA_CUTOUT > 0.3)
            #endif
            fragColor.a = mix(fragColor.a, @STIRS@, HoneyduskPicture.y);
            #endif
        """;
    // what stirs, for post/way.fsh: a plant tells with up to 0.04 how far up its stem a place is, leaves are 0.06, the rest cannot be followed
    private static final String STIRS = """

            #ifndef HONEYDUSK_FAR
            if (honeyduskMoves && honeyduskKind == 1) honeyduskStirs = 0.06;
            else if (honeyduskMoves && honeyduskKind == 2) honeyduskStirs = honeyduskSkyward(UV2) > 0.6 ? 0.04 : 0.0;
            else if (honeyduskMoves && honeyduskKind <= 5) honeyduskStirs = 0.6 * (1.0 - smoothstep(32.0, 68.0, length(pos)));
            #endif
        """;
    // fire and all else that glows has pictures that run by themselves
    private static final String GLOWS = """

            #ifndef HONEYDUSK_FAR
            honeyduskStirs = honeyduskGlowing(UV2) ? 0.6 : 0.0;
            #endif
        """;
    private static final String GLOWING = """
        bool honeyduskGlowing(ivec2 light) { return light.x >= 240; }

        bool honeyduskGlowing(vec2 light) { return light.x > 0.93; }

        """;
    private static volatile boolean lavaHues;

    private TerrainShader() {}

    public static boolean lavaHues() { return lavaHues; }

    private static String fragment(String shader, String source) {
        var texel = TEXEL.matcher(source);
        boolean fits = HoneyduskOptions.tintsWritten() && source.contains("void main() {") && texel.find();
        lavaHues = fits;
        if (!fits) return source;
        Honeydusk.LOG.info("Terrain shader {}: lava hues", shader);
        String tail = texel.group(2) == null ? "" : texel.group(2);
        return texel.replaceFirst("$1;\n    color = honeyduskTexel(color, vertexColor)" + tail + ";").replace("void main() {", LAVA + "void main() {");
    }

    // a change of the filtering loads the shaders anew, so each needs only the one way
    private static String read(String source) {
        var filtering = Minecraft.getInstance().options.textureFiltering().get();
        if (!source.contains(READING) || !source.contains("void main() {")) return source;
        boolean soft = filtering == TextureFilteringMethod.RGSS;
        String read = filtering == TextureFilteringMethod.ANISOTROPIC ? READ_SLOPED : READ.replace("@SPREAD@", soft ? SPREAD : "").replace("@MIXED@", soft ? "mix(color, spread, soft)" : "color");
        return source.replace(READING, "honeyduskRead(Sampler0, texCoord0, vec2(TextureSize))").replace("void main() {", read + "void main() {");
    }

    // every shader that knows the shared block of values knows the carried lights at its end
    public static String globals(String source) {
        int open = source.indexOf(GLOBALS);
        if (open < 0) return source;
        int close = source.indexOf("};", open);
        return close < 0 ? source : source.substring(0, close) + CARRIED + source.substring(close);
    }

    private static String lit(String source) {
        boolean known = source.contains("HoneyduskLightCount") || source.contains("globals.glsl");
        if (!known || !source.contains("(Sampler2, UV2)") || !source.contains("void main() {")) return source;
        return source.replace("(Sampler2, UV2)", "(Sampler2, honeyduskLit(UV2, pos))").replace("void main() {", LIT_BY + "void main() {");
    }

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        boolean terrain = !Platform.SODIUM && name.contains("core/terrain");
        if (terrain && name.contains("fragment")) return fogged(read(fragment(shader, sunlit(shader, globals(source)))));
        String shaped = globals(source);
        return terrain && name.contains("vertex") ? shaded(shader, lit(moved(shader, decoded(shader, shaped)))) : shaped;
    }

    private static String fogged(String source) {
        if (!FOGGED.matcher(source).find()) return source;
        var faded = FADED.matcher(source);
        boolean fades = faded.find();
        String step = FOG_STEP.replace("@SEEN@", fades ? faded.group(1) : "chunkVisibility").replace("@SHARE@", fades ? " * FogColor.a" : "");
        if (fades) source = faded.replaceFirst(GAME_FOG + "$0\n    #else\n    color.a *= mix(FogColor.a, 1.0, $1);\n    #endif");
        boolean stirs = source.contains("void main() {");
        if (stirs) source = source.replace("void main() {", NEAR + varying(source, "in", "float honeyduskStirs", 8) + "#else\n#define honeyduskStirs 0.0\n#endif\nvoid main() {");
        return FOGGED.matcher(source).replaceFirst(GAME_FOG + "$0\n    #else\n    " + step + "    #endif" + MARK.replace("@STIRS@", stirs ? "honeyduskStirs" : "0.0"));
    }

    // a varying as this shader writes its own, with a place named or without
    private static String varying(String source, String way, String declared, int place) {
        return (source.contains("layout(location = 4) " + way) ? "layout(location = " + place + ") " : "") + way + " " + declared + ";\n";
    }

    // hands each corner's place and what the shade would leave of its light on to the fragments
    private static String shaded(String shader, String source) {
        if (!HoneyduskOptions.sunShadowsWritten()) return source;
        var light = LIGHTMAP.matcher(source);
        var textured = TEXTURED.matcher(source);
        String place = source.contains(PLACE) ? PLACE : PLACE_BY_SECTION;
        String passed = NEAR + varying(source, "out", "vec3 honeyduskPlace", 5) + varying(source, "out", "vec3 honeyduskShade", 6) + "#endif\n";
        if (!source.contains(place) || !light.find() || !textured.find() || !source.contains("void main() {")) {
            Honeydusk.LOG.warn("The terrain shader has an unexpected form; the sun casts no shadows");
            return source.replace("void main() {", passed + "\nvoid main() {\n    " + NEAR + "    honeyduskPlace = vec3(0.0);\n    honeyduskShade = vec3(1.0);\n    #endif\n");
        }
        String shade = SHADE.replace("@LIGHT@", light.group(1));
        return new StringBuilder(source).insert(textured.end(), shade).toString().replace(place, place + "\n    vec3 honeyduskStill = pos;")
                .replace("void main() {", passed + "\n" + SHADED + CAST
                        + "void main() {");
    }

    private static String sunlit(String shader, String source) {
        if (!HoneyduskOptions.sunShadowsWritten()) return source;
        var texel = TEXEL.matcher(source);
        if (!texel.find() || !source.contains("void main() {")) return source;
        Honeydusk.LOG.info("Terrain shader {}: sun shadows", shader);
        return new StringBuilder(source).insert(texel.end(), "\n    #if !defined(OIT_ALPHA_ONLY) && !defined(HONEYDUSK_FAR)\n    color.rgb *= honeyduskSunlight();\n    #endif").toString()
                .replace("void main() {", NEAR + "uniform sampler2D HoneyduskSunMap;\nuniform sampler2D HoneyduskBodyMap;\n" + varying(source, "in", "vec3 honeyduskPlace", 5)
                        + varying(source, "in", "vec3 honeyduskShade", 6) + "\n" + SUNLIGHT + "#endif\n" + CAST_THROUGH + "void main() {")
                .replaceFirst("(#version [^\\n]*\\n)", "$1#extension GL_ARB_texture_gather : enable\n") + "\n#endif\n";
    }

    // names a vertex's parts the way the rest of the code here knows them, and lets the marks and tints through
    private static String decoded(String shader, String source) {
        if (!source.contains(DECODE)) return source;
        boolean baked = source.contains(FACE_COLOR_BAKED);
        if (!baked && !source.contains(FACE_COLOR)) {
            Honeydusk.LOG.warn("The terrain shader {} packs its faces in an unexpected way; lamps lend the land no colour", shader);
            return source;
        }
        return source.replace(baked ? FACE_COLOR_BAKED : FACE_COLOR, baked ? MARKED_COLOR + "\n    color *= unpackUnorm(bakedPackedData2.y);" : MARKED_COLOR).replace("vertexData.position", "Position").replace("vertexData.color", "Color")
                .replace("vertexData.UV2", "UV2")
                .replace(DECODE, DECODE + "\n    vec3 Position = vertexData.position;\n    vec4 Color = vertexData.color;\n    vec2 UV2 = vertexData.UV2;");
    }

    private static String moved(String shader, String source) {
        var lit = LIT.matcher(source);
        String place = source.contains(PLACE) ? PLACE : PLACE_BY_SECTION, stirs = NEAR + varying(source, "out", "float honeyduskStirs", 8) + "#endif\n";
        if (!HoneyduskOptions.motionWritten() && source.contains(place)) return source.replace(place, place + GLOWS).replace("void main() {", stirs + GLOWING + "void main() {");
        if (!source.contains(place) || !lit.find() || !source.contains("void main() {")) {
            Honeydusk.LOG.warn("The terrain shader has an unexpected form; plants, leaves and water will not move");
            return source.replace("void main() {", stirs + "void main() {\n    " + NEAR + "    honeyduskStirs = 0.0;\n    #endif\n");
        }
        Honeydusk.LOG.info("Terrain shader {}: wind and waves", shader);
        String moved = lit.replaceFirst("vertexColor = vec4(Color.rgb * honeyduskSheen, honeyduskMoves ? 1.0 : Color.a) * $1(Sampler2, UV2);")
                .replace(PLAIN, "vertexColor = vec4(Color.rgb * honeyduskSheen, honeyduskMoves ? 1.0 : Color.a);")
                .replace(place, place + MOTION + GLOWS + STIRS);
        String known = source.contains("GameTime") || source.contains("globals.glsl") ? "" : globals(CLOCK);
        return moved.replace("void main() {", known + stirs + AirShader.read("sway.glsl") + "\n" + TRODDEN + GLOWING + "void main() {");
    }
}
