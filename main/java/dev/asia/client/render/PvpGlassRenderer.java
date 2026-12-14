package dev.asia.client.render;

import dev.asia.client.AsiaClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

// NextGen glass and dual Kawase passes adapted from BetterMyau's GlassShaders, GlassBlur,
// GlassTheme and Draw under GPL-3.0. Modified for ASID's OpenGL 3.3 renderer on 2026-11-20.
public final class PvpGlassRenderer {
    private static final String VERTEX = """
        #version 330 core
        uniform vec4 area;
        out vec2 uv;

        void main() {
            vec2 corner = vec2(gl_VertexID & 1, gl_VertexID >> 1);
            uv = area.xy + corner * area.zw;
            gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
        }
        """;

    private static final String FILTER = """
        #version 330 core
        uniform sampler2D source;
        uniform vec2 sampleStep;
        uniform bool reconstruct;
        in vec2 uv;
        out vec4 pixel;

        void main() {
            vec2 o = sampleStep;
            if (reconstruct) {
                vec3 sum = texture(source, uv + vec2(-o.x * 2.0, 0.0)).rgb;
                sum += texture(source, uv + vec2(-o.x, o.y)).rgb * 2.0;
                sum += texture(source, uv + vec2(0.0, o.y * 2.0)).rgb;
                sum += texture(source, uv + vec2(o.x, o.y)).rgb * 2.0;
                sum += texture(source, uv + vec2(o.x * 2.0, 0.0)).rgb;
                sum += texture(source, uv + vec2(o.x, -o.y)).rgb * 2.0;
                sum += texture(source, uv + vec2(0.0, -o.y * 2.0)).rgb;
                sum += texture(source, uv + vec2(-o.x, -o.y)).rgb * 2.0;
                pixel = vec4(sum / 12.0, 1.0);
            } else {
                vec3 sum = texture(source, uv).rgb * 4.0;
                sum += texture(source, uv - o).rgb;
                sum += texture(source, uv + o).rgb;
                sum += texture(source, uv + vec2(o.x, -o.y)).rgb;
                sum += texture(source, uv - vec2(o.x, -o.y)).rgb;
                pixel = vec4(sum / 8.0, 1.0);
            }
        }
        """;

    private static final String COMPOSITE = """
        #version 330 core
        uniform sampler2D tex;
        uniform sampler2D sharpTex;
        uniform bool drawBackdrop;
        uniform bool useLens;
        uniform float backdropAmount;
        uniform vec3 fogAndDim;
        uniform vec3 dimColor;
        uniform vec2 guiSize;
        uniform vec2 screen;
        uniform vec4 bounds;
        uniform vec4 geometry; // scaled corner radius, design scale, transition alpha, shadow lift
        uniform vec2 keyLight;
        uniform vec4 tintA;
        uniform vec4 tintB;
        uniform vec4 adapt;
        uniform vec4 shine;
        uniform vec4 style; // shadow, top sheen, top rim, bottom rim
        uniform vec2 material; // saturation, hairline opacity
        in vec2 uv;
        out vec4 pixel;

        const vec3 LUMA = vec3(0.299, 0.587, 0.114);
        const float ETA = 0.6667;
        const float RIM_START = 0.3;
        const float MAX_SLOPE = 4.0;
        const float SHININESS = 96.0;
        const float FILL_SHININESS = 24.0;
        const float TOP_LIFT = 0.03;
        const float SHEEN = 0.07;
        const float LIGHT_MIN = 0.6;
        float hash(vec2 p) {
          vec3 q = fract(vec3(p.xyx) * 0.1031);
          q += dot(q, q.yzx + 33.33);
          return fract((q.x + q.y) * q.z);
        }
        float lum(vec3 c) {
          return sqrt(dot(c * c, vec3(0.2126, 0.7152, 0.0722)));
        }
        vec2 toPixels(vec2 v, vec2 jx, vec2 jy, float aa) {
          float det = jx.x * jy.y - jy.x * jx.y;
          if (abs(det) < 0.00000001) return vec2(v.x, -v.y) / max(aa, 0.00001);
          return vec2(jy.y * v.x - jy.x * v.y, jx.x * v.y - jx.y * v.x) / det;
        }
        vec2 normalToWindow(vec2 n, vec2 jx, vec2 jy) {
          vec2 w = vec2(dot(n, jx), dot(n, jy));
          float len = length(w);
          return len > 0.00001 ? w / len : vec2(n.x, -n.y);
        }
        float aim(float l) {
          float target = l;
          float capKnee = adapt.z;
          float capSpan = max(adapt.w - capKnee, 0.001);
          if (l > capKnee) {
            float x = (l - capKnee) / capSpan;
            target = capKnee + capSpan * x / (1.0 + x);
          }
          float floorSpan = max(adapt.y - adapt.x, 0.001);
          if (l < adapt.y) {
            float x = (adapt.y - l) / floorSpan;
            target = adapt.y - floorSpan * x / (1.0 + x);
          }
          return target;
        }
        float roundedAlpha(float alpha) {
          return floor(alpha * 255.0 + 0.5) / 255.0;
        }
        float rimFraction(float d, float unit, float width, float outerCoverage) {
          float innerCoverage = clamp(0.5 - (d + width) / unit, 0.0, 1.0);
          return (outerCoverage - innerCoverage) / outerCoverage;
        }
        float shadowCoverage(vec2 p, vec2 halfSize, float radius, float offset, float feather) {
          vec2 q = abs(p - vec2(0.0, offset)) - halfSize + radius;
          float distance = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
          float coverage = 1.0 - smoothstep(-feather * 0.35, feather, distance);
          return coverage * coverage;
        }

        void main() {
          if (drawBackdrop) {
            float fog = fogAndDim.x;
            float dim = mix(fogAndDim.z, fogAndDim.y, uv.y);
            vec3 blur = texture(tex, uv).rgb;
            blur = clamp(mix(vec3(dot(blur, LUMA)), blur, 1.22), 0.0, 1.0);
            pixel = vec4(blur * fog * (1.0 - dim) + dimColor * dim, fog * (1.0 - dim) + dim);
            return;
          }

          vec2 scr = max(screen, vec2(1.0));
          vec2 sceneUv = gl_FragCoord.xy / scr;
          float scale = geometry.y;
          vec2 halfSize = bounds.zw / (2.0 * scale);
          vec2 p = (vec2(uv.x, 1.0 - uv.y) * guiSize - bounds.xy - bounds.zw * 0.5) / scale;
          vec2 pixelInUnits = guiSize / (scr * scale);
          float aa = max(pixelInUnits.x, pixelInUnits.y);
          vec2 jx = dFdx(p);
          vec2 jy = dFdy(p);
          float r = geometry.x / scale;
          vec2 q = abs(p) - halfSize + r;
          float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
          float unit = max(fwidth(d), aa);
          float a = clamp(0.5 - d / max(unit, 0.00001), 0.0, 1.0);
          float o = geometry.z;
          float lift = geometry.w;
          float farShadow = lift <= 0.0 ? 0.0
            : roundedAlpha(min(0.62, 0.34 * lift + 0.1) * style.x) * o
              * shadowCoverage(p, halfSize, r, 4.0 + 3.0 * lift, 14.0 + 10.0 * lift);
          float nearShadow = lift <= 0.0 ? 0.0
            : roundedAlpha(48.0 / 255.0 * style.x) * o * shadowCoverage(p, halfSize, r, 1.0, 4.0);
          float shadowAlpha = nearShadow + farShadow * (1.0 - nearShadow);
          float v = clamp(p.y / max(halfSize.y, 0.0001) * 0.5 + 0.5, 0.0, 1.0);

          if (a <= 0.0) {
            pixel = vec4(0.0, 0.0, 0.0, shadowAlpha);
            return;
          }
          if (!useLens) {
            vec4 paint = mix(tintA, tintB, v);
            float fillAlpha = paint.a * o;
            vec4 layer = vec4(paint.rgb * fillAlpha, fillAlpha);
            float sheen = style.y * (1.0 - v) * o;
            layer = vec4(vec3(sheen), sheen) + layer * (1.0 - sheen);
            float rim = mix(style.z, style.w, v) * rimFraction(d, unit, 0.75, a) * o;
            layer = (vec4(vec3(rim), rim) + layer * (1.0 - rim)) * a;
            pixel = vec4(layer.rgb, layer.a + shadowAlpha * (1.0 - layer.a));
            return;
          }

          float shortSide = 2.0 * min(halfSize.x, halfSize.y);
          float bevelSize = min(shortSide * 0.36, 7.0 + 7.0 * smoothstep(32.0, 96.0, shortSide));
          float width = min(max(bevelSize, aa), shortSide / 2.0);
          vec4 lens = shortSide < 14.0 ? vec4(0.0)
            : vec4(width, width * 0.6, 1.0 + smoothstep(22.0, 120.0, shortSide), 1.0);
          float zoom = shortSide < 14.0 ? 0.0 : 0.035 * smoothstep(14.0, 40.0, shortSide);
          vec4 look = vec4(0.042 * smoothstep(20.0, 34.0, shortSide), material.x,
            0.8 * (1.0 - 0.6 * backdropAmount) * mix(0.6, 1.0, smoothstep(18.0, 30.0, shortSide)), 1.5);
          float form = o * o * (3.0 - 2.0 * o);
          float depth = -d;
          float bevel = max(lens.x, 0.0001);
          float u = clamp(1.0 - depth / bevel, 0.0, 1.0);
          vec3 toLight = vec3(keyLight - gl_FragCoord.xy / scr.y, 0.40);
          vec2 shift = -p * zoom * form;
          float rim = 0.0;
          float shade = 0.0;
          float glint = 0.0;
          float mirror = 0.0;
          vec3 env = vec3(0.0);
          if (u > RIM_START && lens.x > 0.0) {
            float u2 = u * u;
            float rest = max(1.0 - u2 * u2, 0.0001);
            float root = sqrt(rest);
            float rise = sqrt(root);
            float slope = min(lens.y / bevel * u2 * u / (root * rise), MAX_SLOPE);
            float rr = max(r, bevel);
            vec2 q2 = abs(p) - halfSize + rr;
            vec2 n2 = sign(p) * normalize(max(q2, vec2(0.0)) + vec2(0.0001));
            vec3 n = normalize(vec3(n2 * slope, 1.0));
            vec3 bent = refract(vec3(0.0, 0.0, -1.0), n, ETA);
            shift += bent.xy / max(-bent.z, 0.25) * (lens.z + lens.y * rise) * lens.w * form;
            rim = smoothstep(RIM_START, 0.9, u);
            vec2 ns = normalToWindow(n2, jx, jy);
            vec3 nView = vec3(ns * sqrt(max(1.0 - n.z * n.z, 0.0)), n.z);
            vec3 h1 = normalize(normalize(toLight) + vec3(0.0, 0.0, 1.0));
            vec3 h2 = normalize(normalize(vec3(-toLight.xy, toLight.z * 1.6)) + vec3(0.0, 0.0, 1.0));
            float base1 = pow(max(h1.z, 0.0001), SHININESS);
            float base2 = pow(max(h2.z, 0.0001), FILL_SHININESS);
            float key = max(pow(max(dot(nView, h1), 0.0001), SHININESS) - base1, 0.0) / max(1.0 - base1, 0.05);
            float fill = max(pow(max(dot(nView, h2), 0.0001), FILL_SHININESS) - base2, 0.0) / max(1.0 - base2, 0.05);
            env = texture(tex, sceneUv + toPixels(n2 * (max(depth, 0.0) + 3.0), jx, jy, aa) / scr).rgb;
            float envLuma = clamp(dot(env, LUMA), 0.0, 1.0);
            float graze = 1.0 - n.z;
            mirror = graze * graze * graze * shine.z * form;
            float side = dot(ns, toLight.xy / max(length(toLight.xy), 0.0001));
            float lineWidth = max(unit * 1.25, 0.6);
            float line = clamp(1.0 - depth / lineWidth, 0.0, 1.0);
            float curve = smoothstep(RIM_START, RIM_START + 0.25, u);
            shade = shine.w * rim * rim * (0.35 + 0.65 * max(-side, 0.0)) * (1.0 - line);
            glint = (key * shine.x + fill * shine.y) * mix(LIGHT_MIN, 1.25, envLuma) * curve * form
                  + line * (0.13 + 0.30 * max(side, 0.0) + 0.14 * max(-side, 0.0)) * mix(LIGHT_MIN, 1.15, envLuma) * form;
          }
          vec2 off = toPixels(shift, jx, jy, aa) / scr;
          vec3 blurred = texture(tex, sceneUv + off).rgb;
          vec3 seen;
          if (look.x > 0.0 && rim > 0.0) {
            seen.r = texture(sharpTex, sceneUv + off * (1.0 + look.x * rim)).r;
            seen.g = texture(sharpTex, sceneUv + off).g;
            seen.b = texture(sharpTex, sceneUv + off * (1.0 - look.x * rim)).b;
          } else {
            seen = texture(sharpTex, sceneUv + off).rgb;
          }
          vec3 s = mix(blurred, seen, clamp(look.z, 0.0, 1.0));
          float back = lum(blurred);
          s = clamp(mix(vec3(dot(s, LUMA)), s, look.y), 0.0, 1.0);
          float target = aim(back);
          if (target < back) s *= target / max(back, 0.001);
          else s = mix(s, vec3(1.0), (target - back) / max(1.0 - back, 0.001));
          vec4 t = mix(tintA, tintB, v);
          s = mix(s, t.rgb, clamp(t.a, 0.0, 1.0));
          vec2 lightDir = toLight.xy / max(length(toLight.xy), 0.0001);
          float along = dot(p / max(halfSize, vec2(0.0001)), vec2(lightDir.x, -lightDir.y));
          float sheen = SHEEN * shine.x * form * smoothstep(-0.3, 1.1, along);
          s = mix(s, vec3(1.0), clamp(sheen + TOP_LIFT * (1.0 - v), 0.0, 1.0));
          s *= 1.0 - clamp(shade, 0.0, 1.0);
          s = mix(s, env, clamp(mirror, 0.0, 1.0));
          s = mix(s, vec3(1.0), clamp(glint, 0.0, 1.0));
          s += (hash(gl_FragCoord.xy) - 0.5) * look.w / 255.0;
          float line = material.y * rimFraction(d, unit, 0.6, a) * o;
          float bodyAlpha = a * o * (1.0 - line);
          float alpha = bodyAlpha + a * line;
          pixel = vec4(clamp(s, 0.0, 1.0) * bodyAlpha, alpha + shadowAlpha * (1.0 - alpha));
        }
        """;

    private static final float FULL_OFFSET = 1.6f;
    private static final Optics GLASS_OPTICS = new Optics(1.298f, .10f, .16f, .38f, .60f, .70f, .18f, .30f, .06f);
    private static final Optics FROSTED_OPTICS = new Optics(1.158f, .55f, .75f, 1, 1, .30f, .10f, .30f, .04f);
    private static final Palette[] PALETTES = {
        new Palette(0x0b23272f, 0x1515181d, 0x05070a, .28f, .52f,
            new PanelStyle(1, 24, 88, 20, 0), GLASS_OPTICS),
        new Palette(0x55f7f8fb, 0x6eeef1f6, 0x0a0d12, .18f, .34f,
            new PanelStyle(.7f, 48, 176, 48, 36), FROSTED_OPTICS),
        new Palette(0x0b17203a, 0x150a1024, 0x030614, .32f, .56f,
            new PanelStyle(1, 24, 88, 20, 0), GLASS_OPTICS),
        new Palette(0xff25272e, 0xff1b1d23, 0, .40f, .58f,
            new PanelStyle(1, 12, 52, 16, 0), null),
        new Palette(0xff000000, 0xff000000, 0, .55f, .70f,
            new PanelStyle(0, 0, 60, 38, 0), null)
    };
    private static Filter filter;
    private static Composite composite;
    private static Palette palette = PALETTES[0];
    private static Target sharp;
    private static Target[] pyramid = new Target[0];
    private static Target[] partialPyramid = new Target[0];
    private static int vertexArray;
    private static int linearSampler;
    private static int sceneFramebuffer;
    private static int sceneTexture;
    private static int pixelWidth;
    private static int pixelHeight;
    private static int guiWidth;
    private static int guiHeight;
    private static float backdropAmount;
    private static float lightX;
    private static float lightY;
    private static Entity lastView;
    private static float lastYaw;
    private static float lastPitch;
    private static float turnX;
    private static float turnY;
    private static long lastCameraTime;
    private static long lastLightTime;
    private static boolean unavailable;

    private PvpGlassRenderer() {
    }

    public static boolean capture(int framebufferId, int framebufferWidth, int framebufferHeight, int scaledWidth, int scaledHeight) {
        sceneFramebuffer = 0;
        if (unavailable || framebufferId <= 0 || framebufferWidth <= 0 || framebufferHeight <= 0
            || scaledWidth <= 0 || scaledHeight <= 0) {
            return false;
        }

        try (State ignored = State.capture()) {
            GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, framebufferId);
            int type = GL30C.glGetFramebufferAttachmentParameteri(GL30C.GL_READ_FRAMEBUFFER,
                GL30C.GL_COLOR_ATTACHMENT0, GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
            if (type != GL11C.GL_TEXTURE) return false;
            int color = GL30C.glGetFramebufferAttachmentParameteri(GL30C.GL_READ_FRAMEBUFFER,
                GL30C.GL_COLOR_ATTACHMENT0, GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
            if (color == 0) return false;

            if (filter == null) initialize();
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            if (framebufferWidth != pixelWidth || framebufferHeight != pixelHeight) {
                resize(framebufferWidth, framebufferHeight);
            }
            sceneTexture = color;
            filterScene(pyramid, sharp, pyramid.length, FULL_OFFSET);
            sceneFramebuffer = framebufferId;
            guiWidth = scaledWidth;
            guiHeight = scaledHeight;
            backdropAmount = 0;
            return true;
        } catch (RuntimeException error) {
            unavailable = true;
            release();
            AsiaClient.LOGGER.warn("PvP GUI glass is unavailable", error);
            return false;
        }
    }

    public static void trackCamera(Entity view) {
        long now = System.nanoTime();
        float elapsed = Math.min(.05F, (now - lastCameraTime) / 1_000_000_000F);
        lastCameraTime = now;
        if (view == null) {
            lastView = null;
            turnX = turnY = 0;
            return;
        }
        float yaw = view.getYaw();
        float pitch = view.getPitch();
        if (view == lastView) {
            float horizontal = MathHelper.wrapDegrees(yaw - lastYaw);
            float vertical = pitch - lastPitch;
            if (Math.abs(horizontal) < 45 && Math.abs(vertical) < 45) {
                turnX -= horizontal * .004F;
                turnY += vertical * .004F;
            }
        }
        lastView = view;
        lastYaw = yaw;
        lastPitch = pitch;
        float decay = (float) Math.exp(-5 * elapsed);
        turnX = Math.clamp(turnX * decay, -.35F, .35F);
        turnY = Math.clamp(turnY * decay, -.35F, .35F);
    }

    public static void lightAt(float mouseX, float mouseY) {
        if (sceneFramebuffer == 0) return;
        long now = System.nanoTime();
        float elapsed = (now - lastLightTime) / 1_000_000_000f;
        lastLightTime = now;
        if (elapsed > 0.5f) {
            lightX = 0;
            lightY = 0;
            elapsed = 1 / 60f;
        }
        float follow = 1 - (float) Math.exp(-7 * elapsed);
        float aimX = (2 * Math.clamp(mouseX / guiWidth, 0, 1) - 1) * 0.22f;
        float aimY = (1 - 2 * Math.clamp(mouseY / guiHeight, 0, 1)) * 0.22f;
        lightX += (aimX - lightX) * follow;
        lightY += (aimY - lightY) * follow;
    }

    public static void selectTheme(int index) {
        palette = PALETTES[Math.clamp(index, 0, PALETTES.length - 1)];
    }

    public static void backdrop(float opacity) {
        if (sceneFramebuffer == 0) return;
        float amount = Math.clamp(opacity, 0, 1);
        if (amount <= 0) return;
        backdropAmount = palette.optics() == null ? 0 : amount;

        try (State ignored = State.capture()) {
            int blurTexture = pyramid[0].texture();
            if (backdropAmount > 0 && backdropAmount < .995f) {
                float span = Math.round(amount * 64) * pyramid.length / 64f;
                int levels = Math.max(1, (int) Math.ceil(span));
                float progress = Math.max(0, span - (levels - 1));
                float start = levels == 1 ? .35f : .8f;
                filterScene(partialPyramid, partialPyramid[0], levels, start + (FULL_OFFSET - start) * progress);
                blurTexture = partialPyramid[0].texture();
            }

            prepareComposite(blurTexture);
            GL20C.glUniform1i(composite.drawBackdrop(), 1);
            GL20C.glUniform4f(composite.area(), 0, 0, 1, 1);
            GL20C.glUniform3f(composite.fogAndDim(), (int) (.72f * backdropAmount * 255) / 255f,
                Math.round(palette.dimTop() * amount * 255) / 255f,
                Math.round(palette.dimBottom() * amount * 255) / 255f);
            int dim = palette.dimColor();
            GL20C.glUniform3f(composite.dimColor(), channel(dim, 16), channel(dim, 8), channel(dim, 0));
            drawQuad();
        }
    }

    public static void panel(float x, float y, float width, float height, float radius, float designScale,
                             float opacity, float lift) {
        if (sceneFramebuffer == 0 || width <= 0 || height <= 0 || designScale <= 0 || opacity <= .003f) return;

        try (State ignored = State.capture()) {
            prepareComposite(pyramid[0].texture());
            GL20C.glUniform1i(composite.drawBackdrop(), 0);
            GL20C.glUniform2f(composite.guiSize(), guiWidth, guiHeight);
            GL20C.glUniform2f(composite.screen(), pixelWidth, pixelHeight);
            GL20C.glUniform4f(composite.bounds(), x, y, width, height);
            GL20C.glUniform4f(composite.geometry(), Math.clamp(radius, 0, Math.min(width, height) * .5f), designScale,
                Math.clamp(opacity, 0, 1), lift);
            float aspect = pixelWidth / (float) pixelHeight;
            GL20C.glUniform2f(composite.keyLight(), (0.20f + lightX) * aspect + turnX, 1.25f + lightY + turnY);
            applyPalette();

            float margin = Math.max(1, 18 + 13 * lift) * designScale;
            GL20C.glUniform4f(composite.area(), (x - margin) / guiWidth, 1 - (y + height + margin) / guiHeight,
                (width + margin * 2) / guiWidth, (height + margin * 2) / guiHeight);
            drawQuad();
        }
    }

    public static void release() {
        releaseTargets();
        if (filter != null) GL20C.glDeleteProgram(filter.id());
        if (composite != null) GL20C.glDeleteProgram(composite.id());
        if (linearSampler != 0) GL33C.glDeleteSamplers(linearSampler);
        if (vertexArray != 0) GL30C.glDeleteVertexArrays(vertexArray);
        filter = null;
        composite = null;
        linearSampler = 0;
        vertexArray = 0;
        sceneFramebuffer = 0;
    }

    private static void resize(int width, int height) {
        releaseTargets();
        int unpackBuffer = GL11C.glGetInteger(GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
        try {
            sharp = Target.create(Math.max(1, width / 2), Math.max(1, height / 2));
            int levels = height >= 1300 ? 4 : 3;
            pyramid = new Target[levels];
            partialPyramid = new Target[levels];
            for (int level = 0; level < pyramid.length; level++) {
                int levelWidth = Math.max(1, width >> (level + 1));
                int levelHeight = Math.max(1, height >> (level + 1));
                pyramid[level] = Target.create(levelWidth, levelHeight);
                partialPyramid[level] = Target.create(levelWidth, levelHeight);
            }
            pixelWidth = width;
            pixelHeight = height;
        } finally {
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
        }
    }

    private static void releaseTargets() {
        if (sharp != null) sharp.delete();
        for (Target target : pyramid) {
            if (target != null) target.delete();
        }
        for (Target target : partialPyramid) {
            if (target != null) target.delete();
        }
        sharp = null;
        pyramid = new Target[0];
        partialPyramid = new Target[0];
        pixelWidth = 0;
        pixelHeight = 0;
    }

    private static void prepareDraw() {
        GL30C.glBindVertexArray(vertexArray);
        GL33C.glBindSampler(0, linearSampler);
        GL11C.glDisable(GL11C.GL_DEPTH_TEST);
        GL11C.glDisable(GL11C.GL_CULL_FACE);
        GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
        GL11C.glDisable(GL11C.GL_STENCIL_TEST);
        GL30C.glColorMaski(0, true, true, true, true);
    }

    private static void prepareComposite(int blurTexture) {
        prepareDraw();
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, sceneFramebuffer);
        GL11C.glViewport(0, 0, pixelWidth, pixelHeight);
        GL11C.glEnable(GL11C.GL_BLEND);
        GL20C.glBlendEquationSeparate(GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
        GL14C.glBlendFuncSeparate(GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ZERO, GL11C.GL_ONE);
        GL20C.glUseProgram(composite.id());
        GL20C.glUniform1f(composite.backdropAmount(), backdropAmount);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, blurTexture);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, sharp.texture());
        GL33C.glBindSampler(1, linearSampler);
    }

    private static void filterScene(Target[] levels, Target first, int depth, float offset) {
        prepareDraw();
        GL11C.glDisable(GL11C.GL_BLEND);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        GL20C.glUseProgram(filter.id());
        GL20C.glUniform4f(filter.area(), 0, 0, 1, 1);
        GL20C.glUniform1i(filter.reconstruct(), 0);
        float sampleStep = offset * .5f;
        filter(sceneTexture, pixelWidth, pixelHeight, first, sampleStep);
        Target input = first;
        for (int index = 1; index < depth; index++) {
            Target next = levels[index];
            filter(input.texture(), input.width(), input.height(), next, sampleStep);
            input = next;
        }
        GL20C.glUniform1i(filter.reconstruct(), 1);
        for (int index = depth - 2; index >= 0; index--) {
            Target next = levels[index];
            filter(input.texture(), input.width(), input.height(), next, sampleStep);
            input = next;
        }
    }

    private static void filter(int texture, int width, int height, Target target, float sampleStep) {
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, target.framebuffer());
        GL11C.glViewport(0, 0, target.width(), target.height());
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
        GL20C.glUniform2f(filter.sampleStep(), sampleStep / width, sampleStep / height);
        drawQuad();
    }

    private static void applyPalette() {
        color(composite.tintA(), palette.tintA());
        color(composite.tintB(), palette.tintB());
        PanelStyle style = palette.style();
        GL20C.glUniform4f(composite.style(), style.shadow(), style.sheen() / 255f, style.rimTop() / 255f,
            style.rimBottom() / 255f);
        Optics optics = palette.optics();
        GL20C.glUniform1i(composite.useLens(), optics != null ? 1 : 0);
        if (optics != null) {
            GL20C.glUniform4f(composite.adapt(), optics.floor(), optics.floorKnee(), optics.capKnee(), optics.cap());
            GL20C.glUniform4f(composite.shine(), optics.key(), optics.fill(), optics.reflection(), optics.innerShadow());
            GL20C.glUniform2f(composite.material(), optics.saturation(), style.hairline() / 255f);
        }
    }

    private static void color(int uniform, int argb) {
        GL20C.glUniform4f(uniform, channel(argb, 16), channel(argb, 8), channel(argb, 0), channel(argb, 24));
    }

    private static float channel(int color, int shift) {
        return (color >>> shift & 255) / 255f;
    }

    private static void drawQuad() {
        GL11C.glDrawArrays(GL11C.GL_TRIANGLE_STRIP, 0, 4);
    }

    private static void initialize() {
        int quad = compile(GL20C.GL_VERTEX_SHADER, VERTEX);
        try {
            int program = link(quad, FILTER);
            filter = new Filter(program, location(program, "area"), location(program, "sampleStep"), location(program, "reconstruct"));
            GL20C.glUseProgram(program);
            GL20C.glUniform1i(location(program, "source"), 0);

            program = link(quad, COMPOSITE);
            composite = new Composite(program, location(program, "area"), location(program, "drawBackdrop"),
                location(program, "useLens"), location(program, "backdropAmount"), location(program, "fogAndDim"),
                location(program, "dimColor"), location(program, "guiSize"), location(program, "screen"),
                location(program, "bounds"), location(program, "geometry"), location(program, "keyLight"),
                location(program, "tintA"), location(program, "tintB"), location(program, "adapt"),
                location(program, "shine"), location(program, "style"), location(program, "material"));
            GL20C.glUseProgram(program);
            GL20C.glUniform1i(location(program, "tex"), 0);
            GL20C.glUniform1i(location(program, "sharpTex"), 1);
        } finally {
            GL20C.glDeleteShader(quad);
        }

        vertexArray = GL30C.glGenVertexArrays();
        linearSampler = GL33C.glGenSamplers();
        GL33C.glSamplerParameteri(linearSampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
        GL33C.glSamplerParameteri(linearSampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
        GL33C.glSamplerParameteri(linearSampler, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
        GL33C.glSamplerParameteri(linearSampler, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
    }

    private static int location(int program, String name) {
        return GL20C.glGetUniformLocation(program, name);
    }

    private static int compile(int type, String source) {
        int shader = GL20C.glCreateShader(type);
        GL20C.glShaderSource(shader, source);
        GL20C.glCompileShader(shader);
        if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) != GL11C.GL_FALSE) return shader;
        String log = GL20C.glGetShaderInfoLog(shader);
        GL20C.glDeleteShader(shader);
        throw new IllegalStateException("Could not compile glass shader: " + log);
    }

    private static int link(int vertex, String fragmentSource) {
        int fragment = compile(GL20C.GL_FRAGMENT_SHADER, fragmentSource);
        int program = GL20C.glCreateProgram();
        try {
            GL20C.glAttachShader(program, vertex);
            GL20C.glAttachShader(program, fragment);
            GL20C.glLinkProgram(program);
            if (GL20C.glGetProgrami(program, GL20C.GL_LINK_STATUS) != GL11C.GL_FALSE) return program;
            String log = GL20C.glGetProgramInfoLog(program);
            GL20C.glDeleteProgram(program);
            throw new IllegalStateException("Could not link glass shader: " + log);
        } finally {
            GL20C.glDeleteShader(fragment);
        }
    }

    private record Filter(int id, int area, int sampleStep, int reconstruct) {
    }

    private record Composite(int id, int area, int drawBackdrop, int useLens, int backdropAmount,
                             int fogAndDim, int dimColor, int guiSize, int screen, int bounds, int geometry,
                             int keyLight, int tintA, int tintB, int adapt, int shine, int style, int material) {
    }

    private record Palette(int tintA, int tintB, int dimColor, float dimTop, float dimBottom,
                           PanelStyle style, Optics optics) {
    }

    private record PanelStyle(float shadow, int sheen, int rimTop, int rimBottom, int hairline) {
    }

    private record Optics(float saturation, float floor, float floorKnee, float capKnee, float cap,
                          float key, float fill, float reflection, float innerShadow) {
    }

    private record Target(int framebuffer, int texture, int width, int height) {
        private static Target create(int width, int height) {
            int texture = GL11C.glGenTextures();
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
            GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA8, width, height, 0, GL11C.GL_RGBA,
                GL11C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
            int framebuffer = GL30C.glGenFramebuffers();
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, framebuffer);
            GL30C.glFramebufferTexture2D(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                GL11C.GL_TEXTURE_2D, texture, 0);
            int status = GL30C.glCheckFramebufferStatus(GL30C.GL_DRAW_FRAMEBUFFER);
            if (status == GL30C.GL_FRAMEBUFFER_COMPLETE) return new Target(framebuffer, texture, width, height);
            GL30C.glDeleteFramebuffers(framebuffer);
            GL11C.glDeleteTextures(texture);
            throw new IllegalStateException("Incomplete glass framebuffer: " + status);
        }

        private void delete() {
            GL30C.glDeleteFramebuffers(framebuffer);
            GL11C.glDeleteTextures(texture);
        }
    }

    private record State(int readFramebuffer, int drawFramebuffer, int viewportX, int viewportY, int viewportWidth,
                         int viewportHeight, int vertexArray, int program, int activeTexture, int texture0,
                         int texture1, int sampler0, int sampler1, boolean blend, boolean depth, boolean cull,
                         boolean scissor, boolean stencil, int equationRgb, int equationAlpha, int sourceRgb,
                         int sourceAlpha, int destinationRgb, int destinationAlpha, int colorMask) implements AutoCloseable {
        private static State capture() {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer viewport = stack.mallocInt(4);
                ByteBuffer mask = stack.malloc(4);
                GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
                GL30C.glGetBooleani_v(GL11C.GL_COLOR_WRITEMASK, 0, mask);
                int bits = (mask.get(0) != 0 ? 1 : 0) | (mask.get(1) != 0 ? 2 : 0)
                    | (mask.get(2) != 0 ? 4 : 0) | (mask.get(3) != 0 ? 8 : 0);

                int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
                GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
                int texture0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
                GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
                int texture1 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
                GL13C.glActiveTexture(activeTexture);

                return new State(GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING),
                    GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING), viewport.get(0), viewport.get(1),
                    viewport.get(2), viewport.get(3), GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING),
                    GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM), activeTexture, texture0, texture1,
                    GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 0), GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 1),
                    GL11C.glIsEnabled(GL11C.GL_BLEND), GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST),
                    GL11C.glIsEnabled(GL11C.GL_CULL_FACE), GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST),
                    GL11C.glIsEnabled(GL11C.GL_STENCIL_TEST), GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_RGB),
                    GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_ALPHA), GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB),
                    GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA), GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB),
                    GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA), bits);
            }
        }

        @Override
        public void close() {
            GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GL11C.glViewport(viewportX, viewportY, viewportWidth, viewportHeight);
            GL30C.glBindVertexArray(vertexArray);
            GL20C.glUseProgram(program);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture0);
            GL33C.glBindSampler(0, sampler0);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture1);
            GL33C.glBindSampler(1, sampler1);
            GL13C.glActiveTexture(activeTexture);
            GL30C.glColorMaski(0, (colorMask & 1) != 0, (colorMask & 2) != 0, (colorMask & 4) != 0, (colorMask & 8) != 0);
            GL20C.glBlendEquationSeparate(equationRgb, equationAlpha);
            GL14C.glBlendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
            restoreFlag(GL11C.GL_BLEND, blend);
            restoreFlag(GL11C.GL_DEPTH_TEST, depth);
            restoreFlag(GL11C.GL_CULL_FACE, cull);
            restoreFlag(GL11C.GL_SCISSOR_TEST, scissor);
            restoreFlag(GL11C.GL_STENCIL_TEST, stencil);
        }

        private static void restoreFlag(int flag, boolean enabled) {
            if (enabled) GL11C.glEnable(flag);
            else GL11C.glDisable(flag);
        }
    }
}
