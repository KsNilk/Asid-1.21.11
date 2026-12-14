package dev.asia.client.betterchat;

import net.minecraft.client.texture.NativeImage;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.net.ssl.SSLException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

public final class ChatImagePreview {
    private static final Pattern URL = Pattern.compile("(?i)https?://[^\\s<>\\\"'\\p{Cntrl}]+");
    private static final int CACHE_SIZE = 12;
    private static final int MAX_DOWNLOAD_BYTES = 8 * 1024 * 1024;
    private static final long HOVER_DELAY_NANOS = 200_000_000L;
    private static final int REQUEST_TIMEOUT_MILLIS = 6000;
    private static final ExecutorService DOWNLOADS = Executors.newFixedThreadPool(2,
        Thread.ofPlatform().daemon().name("Asid chat image ", 1).factory());
    private static final LinkedHashMap<URI, Entry> CACHE = new LinkedHashMap<>(CACHE_SIZE, 0.75F, true);
    private static int nextTextureId;

    private ChatImagePreview() {
    }

    public static List<URI> links(Text component) {
        TreeMap<Integer, URI> links = new TreeMap<>();
        StringBuilder plainText = new StringBuilder();
        component.visit((style, text) -> {
            if (style.getClickEvent() instanceof ClickEvent.OpenUrl openUrl && isWebUrl(openUrl.uri())) {
                links.put(plainText.length(), openUrl.uri());
            }
            plainText.append(text);
            return Optional.empty();
        }, Style.EMPTY);
        var matcher = URL.matcher(plainText);
        while (matcher.find()) {
            String link = matcher.group();
            int end = link.length();
            while (end > 0 && ".,);]}!".indexOf(link.charAt(end - 1)) >= 0) end--;
            try {
                URI uri = URI.create(link.substring(0, end));
                if (isWebUrl(uri)) links.putIfAbsent(matcher.start(), uri);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return links.values().stream().distinct().limit(8).toList();
    }

    public static boolean render(MinecraftClient minecraft, DrawContext graphics, URI link,
                                 int mouseX, int mouseY, long hoverStarted) {
        Entry entry = CACHE.get(link);
        if (entry == null) {
            if (System.nanoTime() - hoverStarted < HOVER_DELAY_NANOS) return true;
            entry = new Entry(CompletableFuture.supplyAsync(() -> download(link), DOWNLOADS));
            CACHE.put(link, entry);
            if (CACHE.size() > CACHE_SIZE) {
                Entry evicted = CACHE.pollFirstEntry().getValue();
                if (evicted.texture != null) minecraft.getTextureManager().destroyTexture(evicted.texture);
                if (evicted.pending != null) evicted.pending.cancel(false);
            }
        }
        if (entry.pending != null) {
            if (!entry.pending.isDone()) return true;
            BufferedImage image = entry.pending.getNow(null);
            entry.pending = null;
            if (image != null) upload(minecraft, entry, image);
        }
        if (entry.texture == null) return false;

        int screenWidth = graphics.getScaledWindowWidth();
        int screenHeight = graphics.getScaledWindowHeight();
        boolean expanded = BetterChat.fullscreenImage() && minecraft.isShiftPressed();
        double fit = Math.min(screenWidth / (double) entry.width, screenHeight / (double) entry.height);
        double max = BetterChat.maxImageSize() / 100.0;
        double min = Math.min(BetterChat.minImageSize() / 100.0, max);
        double scale = expanded ? fit : MathHelper.clamp(1.0, min * fit, max * fit);
        if (scale <= 0.0) return true;
        int width = Math.max(1, (int) (entry.width * scale));
        int height = Math.max(1, (int) (entry.height * scale));
        int x = expanded ? (screenWidth - width) / 2 : MathHelper.clamp(mouseX + 12, 0, screenWidth - width);
        int y = expanded ? (screenHeight - height) / 2
            : MathHelper.clamp(mouseY >= height + 8 ? mouseY - height - 8 : mouseY + 12, 0, screenHeight - height);
        graphics.createNewRootLayer();
        graphics.fill(Math.max(0, x - 1), Math.max(0, y - 1), Math.min(screenWidth, x + width + 1),
            Math.min(screenHeight, y + height + 1), 0xE0181818);
        graphics.drawTexturedQuad(entry.texture, x, y, x + width, y + height, 0, 1, 0, 1);
        return true;
    }

    private static void upload(MinecraftClient minecraft, Entry entry, BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        NativeImage image = new NativeImage(width, height, false);
        try {
            int[] row = new int[width];
            for (int y = 0; y < height; y++) {
                source.getRGB(0, y, width, 1, row, 0, width);
                for (int x = 0; x < width; x++) image.setColorArgb(x, y, row[x]);
            }
            Identifier texture = Identifier.of("asia", "chat/image_" + nextTextureId++);
            minecraft.getTextureManager().registerTexture(texture, new NativeImageBackedTexture(texture::toString, image));
            entry.texture = texture;
            entry.width = width;
            entry.height = height;
        } catch (RuntimeException e) {
            image.close();
        }
    }

    private static BufferedImage download(URI link) {
        try {
            for (int redirects = 0; redirects <= 3; redirects++) {
                if (!isWebUrl(link)) return null;
                InetAddress address = resolvePublicHost(link.getHost());
                if (address == null) return null;
                ImageResponse response = request(link, address);
                if (response.body() != null) return decode(response.body());
                if (response.redirect() == null) return null;
                link = link.resolve(response.redirect());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | ExecutionException | TimeoutException | RuntimeException ignored) {
        }
        return null;
    }

    private static ImageResponse request(URI link, InetAddress address)
        throws InterruptedException, ExecutionException, TimeoutException {
        String host = link.getHost();
        boolean https = "https".equalsIgnoreCase(link.getScheme());
        int port = https ? 443 : 80;
        CompletableFuture<ImageResponse> result = new CompletableFuture<>();
        var connect = new Bootstrap().group(ImageHttp.GROUP).channel(NioSocketChannel.class)
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, REQUEST_TIMEOUT_MILLIS)
            .handler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel channel) {
                    if (https) channel.pipeline().addLast(ImageHttp.SSL.newHandler(channel.alloc(), host, port));
                    channel.pipeline().addLast(new HttpClientCodec(), new HttpObjectAggregator(MAX_DOWNLOAD_BYTES),
                        new SimpleChannelInboundHandler<FullHttpResponse>() {
                            @Override
                            protected void channelRead0(ChannelHandlerContext context, FullHttpResponse response) {
                                int status = response.status().code();
                                String type = response.headers().get(HttpHeaderNames.CONTENT_TYPE, "application/octet-stream")
                                    .toLowerCase(Locale.ROOT);
                                byte[] body = status == 200 && (type.startsWith("image/") || type.startsWith("application/octet-stream"))
                                    ? ByteBufUtil.getBytes(response.content()) : null;
                                String redirect = switch (status) {
                                    case 301, 302, 303, 307, 308 -> response.headers().get(HttpHeaderNames.LOCATION);
                                    default -> null;
                                };
                                result.complete(new ImageResponse(body, redirect));
                            }

                            @Override
                            public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
                                result.completeExceptionally(cause);
                                context.close();
                            }

                            @Override
                            public void channelInactive(ChannelHandlerContext context) {
                                result.completeExceptionally(new IOException("Image server closed the connection"));
                            }
                        });
                }
            }).connect(new InetSocketAddress(address, port));
        try {
            if (!connect.await(REQUEST_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS) || !connect.isSuccess()) {
                return new ImageResponse(null, null);
            }
            String path = link.getRawPath().isEmpty() ? "/" : link.getRawPath();
            if (link.getRawQuery() != null) path += "?" + link.getRawQuery();
            var request = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, path);
            request.headers().set(HttpHeaderNames.HOST, host);
            request.headers().set(HttpHeaderNames.ACCEPT, "image/*, application/octet-stream;q=0.5");
            request.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);
            connect.channel().writeAndFlush(request).addListener(write -> {
                if (!write.isSuccess()) result.completeExceptionally(write.cause());
            });
            return result.get(REQUEST_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        } finally {
            connect.channel().close();
        }
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader;
            var webp = new WebPImageReaderSpi();
            if (webp.canDecodeInput(input)) {
                reader = webp.createReaderInstance();
            } else {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) return null;
                reader = readers.next();
            }
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 8192 || height > 8192 || (long) width * height > 16_777_216) return null;
                var params = reader.getDefaultReadParam();
                int sample = Math.max(1, MathHelper.ceil(Math.max(width, height) / 1024.0F));
                params.setSourceSubsampling(sample, sample, 0, 0);
                return reader.read(0, params);
            } finally {
                reader.dispose();
            }
        }
    }

    private static boolean isWebUrl(URI link) {
        String scheme = link.getScheme();
        int port = link.getPort();
        return link.getHost() != null && link.getRawUserInfo() == null && link.toString().length() <= 2048
            && ("https".equalsIgnoreCase(scheme) && (port == -1 || port == 443)
                || "http".equalsIgnoreCase(scheme) && (port == -1 || port == 80));
    }

    private static InetAddress resolvePublicHost(String host) throws IOException {
        InetAddress[] addresses = InetAddress.getAllByName(host);
        for (InetAddress address : addresses) {
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return null;
            byte[] bytes = address.getAddress();
            int first = Byte.toUnsignedInt(bytes[0]);
            int second = Byte.toUnsignedInt(bytes[1]);
            if (bytes.length == 4) {
                if (first == 0 || first == 100 && second >= 64 && second <= 127 || first == 169
                    || first == 198 && (second == 18 || second == 19) || first >= 224) return null;
            } else if ((first & 0xE0) != 0x20 || first == 0x20 && second == 0x02) {
                return null;
            }
        }
        return addresses.length == 0 ? null : addresses[0];
    }

    private static final class Entry {
        private CompletableFuture<BufferedImage> pending;
        private Identifier texture;
        private int width;
        private int height;

        private Entry(CompletableFuture<BufferedImage> pending) {
            this.pending = pending;
        }
    }

    private record ImageResponse(byte[] body, String redirect) {
    }

    private static final class ImageHttp {
        private static final MultiThreadIoEventLoopGroup GROUP = new MultiThreadIoEventLoopGroup(1,
            Thread.ofPlatform().daemon().name("Asid chat image network").factory(), NioIoHandler.newFactory());
        private static final SslContext SSL = buildSslContext();

        private static SslContext buildSslContext() {
            try {
                return SslContextBuilder.forClient().sslProvider(SslProvider.JDK).endpointIdentificationAlgorithm("HTTPS").build();
            } catch (SSLException e) {
                throw new IllegalStateException("Cannot initialize HTTPS for chat images", e);
            }
        }
    }
}
