package com.bettercontent.manufacturing;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Only the Lineage pack opts in. Recolour installed textures in memory, never bundle upstream pixels. */
@Mod.EventBusSubscriber(modid = "better_manufacturing", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WorkshopTextures extends AbstractPackResources {
    private final Map<ResourceLocation, byte[]> images;
    private static final byte[] META = "{\"pack\":{\"pack_format\":15,\"description\":\"Workshop metals\"}}".getBytes(StandardCharsets.UTF_8);

    private WorkshopTextures(String id, Map<ResourceLocation, byte[]> images) {
        super(id, true);
        this.images = images;
    }

    @SubscribeEvent
    public static void register(AddPackFindersEvent event) throws IOException {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path config = FMLPaths.GAMEDIR.get().resolve("kubejs/config/workshop_textures.json");
        if (!Files.isRegularFile(config)) return;
        Map<ResourceLocation, byte[]> images = new HashMap<>();
        var manifest = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
        for (var group : manifest.entrySet()) {
            var file = ModList.get().getModFileById(group.getKey());
            if (file == null) continue;
            for (var entry : group.getValue().getAsJsonObject().entrySet()) {
                ResourceLocation id = new ResourceLocation(group.getKey(), "textures/" + entry.getKey() + ".png");
                if (id.getPath().contains("..")) throw new IOException("Invalid texture: " + id);
                var path = file.getFile().findResource("assets", id.getNamespace(), id.getPath());
                if (!Files.isRegularFile(path)) {
                    LogUtils.getLogger().warn("Missing workshop texture {}", id);
                    continue;
                }
                try (var input = Files.newInputStream(path)) {
                    BufferedImage image = ImageIO.read(input);
                    if (image == null) throw new IOException("Invalid workshop texture: " + id);
                    var tint = entry.getValue().getAsString();
                    for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                        image.setRGB(x, y, tint(image.getRGB(x, y), tint));
                    }
                    var png = new ByteArrayOutputStream();
                    ImageIO.write(image, "png", png);
                    images.put(id, png.toByteArray());
                }
                // Keep animation frames and interpolation in step with their original metadata.
                var metadata = path.resolveSibling(path.getFileName() + ".mcmeta");
                if (Files.isRegularFile(metadata)) images.put(id.withSuffix(".mcmeta"), Files.readAllBytes(metadata));
            }
        }
        LogUtils.getLogger().info("Workshop metals: prepared {} client resources", images.size());
        event.addRepositorySource(output -> output.accept(Pack.readMetaAndCreate("better_manufacturing:metals",
                Component.literal("Workshop metals"), true, id -> new WorkshopTextures(id, images),
                PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN)));
    }

    static int tint(int argb, String metal) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        int spread = Math.max(r, Math.max(g,b)) - Math.min(r, Math.min(g,b));
        // Keep straps, painted panels, magical accents and the black silhouette.
        if (argb >>> 24 == 0 || spread > (metal.equals("dragonbronze") ? 68 : 35)) return argb;
        int light = (r * 3 + g * 6 + b) / 10;
        if (light < 14) return argb;
        int middle = switch (metal) {
            case "brass" -> 0xdca536;
            case "black_bronze" -> 0x815036;
            case "dragonbronze" -> 0xb46432;
            default -> 0xc87a3f;
        };
        int low = light < 160 ? 0x251612 : middle;
        int high = light < 160 ? middle : metal.equals("brass") ? 0xfff5bd : 0xffe7bc;
        int weight = light < 160 ? (light - 14) * 255 / 146 : (light - 160) * 255 / 95;
        int result = argb & 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            result |= (((low >> shift & 255) * (255 - weight) + (high >> shift & 255) * weight) / 255) << shift;
        }
        return result;
    }

    @Override public IoSupplier<InputStream> getRootResource(String... path) {
        return path.length == 1 && path[0].equals("pack.mcmeta") ? () -> new ByteArrayInputStream(META) : null;
    }
    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        byte[] bytes = images.get(id);
        return type == PackType.CLIENT_RESOURCES && bytes != null ? () -> new ByteArrayInputStream(bytes) : null;
    }
    @Override public void listResources(PackType type, String namespace, String prefix, ResourceOutput out) {
        if (type != PackType.CLIENT_RESOURCES) return;
        images.forEach((id, bytes) -> {
            if (id.getNamespace().equals(namespace) && id.getPath().startsWith(prefix + "/"))
                out.accept(id, () -> new ByteArrayInputStream(bytes));
        });
    }
    @Override public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? images.keySet().stream().map(ResourceLocation::getNamespace).collect(Collectors.toSet()) : Set.of();
    }
    @Override public void close() {}
}
