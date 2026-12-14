package dev.asia.client.notification;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

final class NotificationRenderer {
    private static final String VERTEX_SHADER = """
        #version 330 core
        layout(location = 0) in vec2 position;
        layout(location = 1) in vec2 texCoord;
        uniform vec2 screenSize;
        out vec2 uv;
        void main() {
            gl_Position = vec4(position * vec2(2.0, -2.0) / screenSize + vec2(-1.0, 1.0), 0.0, 1.0);
            uv = texCoord;
        }
        """;
    private static final String FRAGMENT_SHADER = """
        #version 330 core
        uniform sampler2D image;
        uniform bool textured;
        uniform vec4 tint;
        uniform float textureOpacity;
        in vec2 uv;
        out vec4 fragColor;
        void main() {
            vec4 color = textured ? texture(image, uv) * tint : tint;
            // Match the original fixed-function alpha comparison precision.
            if (floor(color.a * 4096.0) <= floor(0.1 * 4096.0)) discard;
            fragColor = vec4(color.rgb, color.a * (textured ? textureOpacity : 1.0));
        }
        """;

    private final float[] vertices = new float[24];
    private int program;
    private int vertexArray;
    private int vertexBuffer;
    private int screenSizeUniform;
    private int texturedUniform;
    private int tintUniform;
    private int textureOpacityUniform;
    private int coverSampler;
    private State state;

    void begin(float screenWidth, float screenHeight) {
        state = State.capture();
        if (program == 0) initialize();
        GL20C.glUseProgram(program);
        GL30C.glBindVertexArray(vertexArray);
        GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, vertexBuffer);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        GL33C.glBindSampler(0, 0);
        GL11C.glDisable(GL11C.GL_DEPTH_TEST);
        GL11C.glDisable(GL11C.GL_CULL_FACE);
        GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
        GL11C.glEnable(GL11C.GL_BLEND);
        GL20C.glBlendEquationSeparate(GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
        GL14C.glBlendFuncSeparate(
            GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA,
            GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA
        );
        GL20C.glUniform2f(screenSizeUniform, screenWidth, screenHeight);
    }

    void end() {
        if (state == null) return;
        state.restore();
        state = null;
    }

    int createTexture(BufferedImage source, boolean linear) {
        int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        int textureBinding = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        int unpackBuffer = GL11C.glGetInteger(GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int unpackAlignment = GL11C.glGetInteger(GL11C.GL_UNPACK_ALIGNMENT);
        int unpackRowLength = GL11C.glGetInteger(GL11C.GL_UNPACK_ROW_LENGTH);
        int unpackSkipRows = GL11C.glGetInteger(GL11C.GL_UNPACK_SKIP_ROWS);
        int unpackSkipPixels = GL11C.glGetInteger(GL11C.GL_UNPACK_SKIP_PIXELS);
        int unpackImageHeight = GL11C.glGetInteger(GL12C.GL_UNPACK_IMAGE_HEIGHT);
        int unpackSkipImages = GL11C.glGetInteger(GL12C.GL_UNPACK_SKIP_IMAGES);
        ByteBuffer pixels = MemoryUtil.memAlloc(source.getWidth() * source.getHeight() * 4);
        try {
            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < source.getWidth(); x++) {
                    int argb = source.getRGB(x, y);
                    pixels.put((byte) (argb >> 16)).put((byte) (argb >> 8));
                    pixels.put((byte) argb).put((byte) (argb >> 24));
                }
            }
            pixels.flip();
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ALIGNMENT, 1);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_ROWS, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_PIXELS, 0);
            GL11C.glPixelStorei(GL12C.GL_UNPACK_IMAGE_HEIGHT, 0);
            GL11C.glPixelStorei(GL12C.GL_UNPACK_SKIP_IMAGES, 0);
            int texture = GL11C.glGenTextures();
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
            int filter = linear ? GL11C.GL_LINEAR : GL11C.GL_NEAREST;
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, filter);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, filter);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S, GL11C.GL_REPEAT);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T, GL11C.GL_REPEAT);
            GL11C.glTexImage2D(
                GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA8, source.getWidth(), source.getHeight(),
                0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels
            );
            return texture;
        } finally {
            MemoryUtil.memFree(pixels);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ALIGNMENT, unpackAlignment);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, unpackRowLength);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_ROWS, unpackSkipRows);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_PIXELS, unpackSkipPixels);
            GL11C.glPixelStorei(GL12C.GL_UNPACK_IMAGE_HEIGHT, unpackImageHeight);
            GL11C.glPixelStorei(GL12C.GL_UNPACK_SKIP_IMAGES, unpackSkipImages);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, textureBinding);
            GL13C.glActiveTexture(activeTexture);
        }
    }

    void deleteTexture(int texture) {
        GL11C.glDeleteTextures(texture);
    }

    void rect(float x, float y, float width, float height, Color color) {
        GL20C.glUniform1i(texturedUniform, 0);
        tint(color);
        quad(x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F);
    }

    void image(int texture, int textureWidth, int textureHeight,
               int subX, int subY, int subWidth, int subHeight,
               float x, float y, float width, float height, Color color) {
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
        GL20C.glUniform1i(texturedUniform, 1);
        tint(color);
        quad(x, y, width, height, subX / (float) textureWidth, subY / (float) textureHeight,
            (subX + subWidth) / (float) textureWidth, (subY + subHeight) / (float) textureHeight);
    }

    void image(int texture, int textureWidth, int textureHeight,
               int subX, int subY, int subWidth, int subHeight,
               float x, float y, float width, float height, Color color, float opacity) {
        if (opacity >= 1.0F) {
            image(texture, textureWidth, textureHeight, subX, subY, subWidth, subHeight, x, y, width, height, color);
            return;
        }
        GL20C.glUniform1f(textureOpacityUniform, opacity);
        try {
            image(texture, textureWidth, textureHeight, subX, subY, subWidth, subHeight, x, y, width, height, color);
        } finally {
            GL20C.glUniform1f(textureOpacityUniform, 1.0F);
        }
    }

    void cover(int texture, float x, float y, float size, float opacity) {
        if (coverSampler == 0) {
            coverSampler = GL33C.glGenSamplers();
            GL33C.glSamplerParameteri(coverSampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(coverSampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(coverSampler, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
            GL33C.glSamplerParameteri(coverSampler, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
        }
        GL33C.glBindSampler(0, coverSampler);
        try {
            image(texture, 1, 1, 0, 0, 1, 1, x, y, size, size, Color.WHITE, opacity);
        } finally {
            GL33C.glBindSampler(0, 0);
        }
    }

    private void tint(Color color) {
        GL20C.glUniform4f(tintUniform, color.getRed() / 255.0F, color.getGreen() / 255.0F,
            color.getBlue() / 255.0F, color.getAlpha() / 255.0F);
    }

    private void quad(float x, float y, float width, float height,
                      float u0, float v0, float u1, float v1) {
        float right = x + width;
        float bottom = y + height;
        vertex(0, right, y, u1, v0);
        vertex(4, x, y, u0, v0);
        vertex(8, x, bottom, u0, v1);
        vertex(12, x, bottom, u0, v1);
        vertex(16, right, bottom, u1, v1);
        vertex(20, right, y, u1, v0);
        GL15C.glBufferSubData(GL15C.GL_ARRAY_BUFFER, 0L, vertices);
        GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 6);
    }

    private void vertex(int offset, float x, float y, float u, float v) {
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = u;
        vertices[offset + 3] = v;
    }

    private void initialize() {
        int vertexShader = compile(GL20C.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fragmentShader = compile(GL20C.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        int linkedProgram = GL20C.glCreateProgram();
        try {
            GL20C.glAttachShader(linkedProgram, vertexShader);
            GL20C.glAttachShader(linkedProgram, fragmentShader);
            GL20C.glLinkProgram(linkedProgram);
            if (GL20C.glGetProgrami(linkedProgram, GL20C.GL_LINK_STATUS) == GL11C.GL_FALSE) {
                String message = GL20C.glGetProgramInfoLog(linkedProgram);
                GL20C.glDeleteProgram(linkedProgram);
                throw new IllegalStateException("Could not link notification renderer: " + message);
            }
        } finally {
            GL20C.glDeleteShader(vertexShader);
            GL20C.glDeleteShader(fragmentShader);
        }
        program = linkedProgram;
        screenSizeUniform = GL20C.glGetUniformLocation(program, "screenSize");
        texturedUniform = GL20C.glGetUniformLocation(program, "textured");
        tintUniform = GL20C.glGetUniformLocation(program, "tint");
        textureOpacityUniform = GL20C.glGetUniformLocation(program, "textureOpacity");
        GL20C.glUseProgram(program);
        GL20C.glUniform1f(textureOpacityUniform, 1.0F);
        GL20C.glUniform1i(GL20C.glGetUniformLocation(program, "image"), 0);
        vertexArray = GL30C.glGenVertexArrays();
        vertexBuffer = GL15C.glGenBuffers();
        GL30C.glBindVertexArray(vertexArray);
        GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, vertexBuffer);
        GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, 24L * Float.BYTES, GL15C.GL_STREAM_DRAW);
        GL20C.glVertexAttribPointer(0, 2, GL11C.GL_FLOAT, false, 4 * Float.BYTES, 0L);
        GL20C.glVertexAttribPointer(1, 2, GL11C.GL_FLOAT, false, 4 * Float.BYTES, 2L * Float.BYTES);
        GL20C.glEnableVertexAttribArray(0);
        GL20C.glEnableVertexAttribArray(1);
    }

    private static int compile(int type, String source) {
        int shader = GL20C.glCreateShader(type);
        GL20C.glShaderSource(shader, source);
        GL20C.glCompileShader(shader);
        if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) == GL11C.GL_FALSE) {
            String message = GL20C.glGetShaderInfoLog(shader);
            GL20C.glDeleteShader(shader);
            throw new IllegalStateException("Could not compile notification renderer: " + message);
        }
        return shader;
    }

    private record State(int program, int vertexArray, int arrayBuffer, int activeTexture,
                         int texture, int sampler, int sourceRgb, int destinationRgb,
                         int sourceAlpha, int destinationAlpha, int equationRgb, int equationAlpha,
                         boolean blend, boolean depth, boolean cull, boolean scissor) {
        private static State capture() {
            int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            int texture = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
            GL13C.glActiveTexture(activeTexture);
            return new State(
                GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM),
                GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING),
                GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING),
                activeTexture, texture, GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 0),
                GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB), GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB),
                GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA), GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA),
                GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_RGB), GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_ALPHA),
                GL11C.glIsEnabled(GL11C.GL_BLEND), GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST),
                GL11C.glIsEnabled(GL11C.GL_CULL_FACE), GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST)
            );
        }

        private void restore() {
            GL20C.glUseProgram(program);
            GL30C.glBindVertexArray(vertexArray);
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, arrayBuffer);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
            GL33C.glBindSampler(0, sampler);
            GL13C.glActiveTexture(activeTexture);
            GL14C.glBlendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
            GL20C.glBlendEquationSeparate(equationRgb, equationAlpha);
            enabled(GL11C.GL_BLEND, blend);
            enabled(GL11C.GL_DEPTH_TEST, depth);
            enabled(GL11C.GL_CULL_FACE, cull);
            enabled(GL11C.GL_SCISSOR_TEST, scissor);
        }

        private static void enabled(int capability, boolean enabled) {
            if (enabled) GL11C.glEnable(capability);
            else GL11C.glDisable(capability);
        }
    }
}
