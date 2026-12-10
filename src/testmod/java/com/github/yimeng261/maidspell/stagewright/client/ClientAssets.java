package com.github.yimeng261.maidspell.stagewright.client;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.TouhouLittleMaidModelPackInstaller;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * 客户端资源读取：经资源管理器读的只能在客户端线程上调用。
 */
public final class ClientAssets {
    /** 星之魔女内置模型包的资源根（嵌在模组资源里，不经过资源管理器）。 */
    public static final String WITCH_PACK = TouhouLittleMaidModelPackInstaller.RESOURCE_ROOT
            + "assets/touhou_little_maid_spell/";

    private ClientAssets() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, path);
    }

    public static JsonObject witchJson(String path) {
        try (Reader reader = new InputStreamReader(classpath(WITCH_PACK + path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static BufferedImage witchImage(String path) {
        try (InputStream stream = classpath(WITCH_PACK + path)) {
            return ImageIO.read(stream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static byte[] bytes(Identifier file) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(file)) {
            return stream.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static JsonObject json(Identifier file) {
        return JsonParser.parseString(new String(bytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    public static BufferedImage image(Identifier file) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(file)) {
            return ImageIO.read(stream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStream classpath(String path) {
        InputStream stream = MaidSpellMod.class.getResourceAsStream(path);
        if (stream == null) {
            throw new IllegalStateException("找不到资源 " + path);
        }
        return stream;
    }
}
