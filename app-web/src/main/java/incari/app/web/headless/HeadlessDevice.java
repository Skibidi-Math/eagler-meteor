package incari.app.web.headless;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.device.DeviceFeatures;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.device.DeviceType;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.device.HintsAndWorkarounds;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.SpvModule;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import incari.client.render.PipelineCompilingBackend;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * A device with no GPU behind it: textures and samplers are descriptions, buffers are plain memory
 * (so mapped writes and reads behave), pipelines "compile" at once, and commands do nothing.
 */
final class HeadlessDevice implements GpuDevice, PipelineCompilingBackend {

    /** Package-private for {@code HeadlessDeviceTest}, which checks each limit lands in its own field. */
    static final DeviceInfo INFO = new DeviceInfo(
            "Headless",
            "Incari",
            "none",
            false,
            "Headless",
            1.0F,
            // No multi-draws or indirect draws (as its features say); texel buffers are plain
            // memory, so the game's own terrain heap sizes fit (it takes the smaller of the two).
            new DeviceLimits(1, 256, 8192, 256L * 1024 * 1024, 0, 0, 1 << 27),
            new DeviceFeatures(false, false, false, false, false, false, false, false, false),
            Set.of(),
            new HintsAndWorkarounds(false, false, false, false),
            DeviceType.CPU);

    private final CommandEncoder encoder = new HeadlessEncoder();

    @Override
    public GpuSurface createSurface(long windowHandle, BooleanSupplier isIconified, boolean dxgi) {
        return new HeadlessSurface();
    }

    @Override
    public CommandEncoder createCommandEncoder() {
        return encoder;
    }

    @Override
    public GpuSampler createSampler(
            AddressMode addressModeU,
            AddressMode addressModeV,
            FilterMode minFilter,
            FilterMode magFilter,
            int maxAnisotropy,
            OptionalDouble maxLod) {
        return new HeadlessSampler(addressModeU, addressModeV, minFilter, magFilter, maxAnisotropy, maxLod);
    }

    @Override
    public GpuTexture createTexture(
            @Nullable Supplier<String> label,
            @GpuTexture.Usage int usage,
            GpuFormat format,
            int width,
            int height,
            int depthOrLayers,
            int mipLevels) {
        return createTexture(
                label == null ? null : label.get(), usage, format, width, height, depthOrLayers, mipLevels);
    }

    @Override
    public GpuTexture createTexture(
            @Nullable String label,
            @GpuTexture.Usage int usage,
            GpuFormat format,
            int width,
            int height,
            int depthOrLayers,
            int mipLevels) {
        return new HeadlessTexture(label == null ? "" : label, usage, format, width, height, depthOrLayers, mipLevels);
    }

    @Override
    public GpuTextureView createTextureView(GpuTexture texture) {
        return new HeadlessTextureView(texture, 0, texture.getMipLevels());
    }

    @Override
    public GpuTextureView createTextureView(GpuTexture texture, int baseMipLevel, int mipLevels) {
        return new HeadlessTextureView(texture, baseMipLevel, mipLevels);
    }

    @Override
    public GpuBuffer createBuffer(@Nullable Supplier<String> label, @GpuBuffer.Usage int usage, long size) {
        return new HeadlessBuffer(usage, size);
    }

    @Override
    public GpuBuffer createBuffer(@Nullable Supplier<String> label, @GpuBuffer.Usage int usage, ByteBuffer data) {
        HeadlessBuffer buffer = new HeadlessBuffer(usage, data.remaining());
        buffer.write(0, data);
        return buffer;
    }

    @Override
    public List<String> getLastDebugMessages() {
        return List.of();
    }

    @Override
    public boolean isDebuggingEnabled() {
        return false;
    }

    /** Pipelines come from {@link #compilePipeline(RenderPipeline, RenderPassLayout.Subpass, ShaderSource)}: no SPIR-V. */
    @Override
    public SpvModule createSpvModule(String name, ByteBuffer spv, ShaderType type, String entryPoint) {
        throw new UnsupportedOperationException("The headless device compiles no shaders");
    }

    @Override
    public CompiledRenderPipeline.Pending compilePipeline(CompiledRenderPipeline.CreateInfo createInfo) {
        CompiledRenderPipeline compiled = new HeadlessPipeline();
        return () -> compiled;
    }

    /** Every pipeline "compiles", without shaderc, which the browser hasn't got. */
    @Override
    public CompiledRenderPipeline.Pending compilePipeline(
            RenderPipeline pipeline, RenderPassLayout.Subpass subpass, ShaderSource shaderSource) {
        CompiledRenderPipeline compiled = new HeadlessPipeline();
        return () -> compiled;
    }

    @Override
    public void close() {}

    @Override
    public GpuQueryPool createTimestampQueryPool(int size) {
        return new HeadlessQueryPool(size);
    }

    @Override
    public DeviceInfo getDeviceInfo() {
        return INFO;
    }
}
