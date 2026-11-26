// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.spi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** SD-659 step 6: packs as data from a directory outside the build; invalid packs fail closed; no code is loaded. */
class DataPackDirectoryTest {

    static final String PACK = "packs/up02-saga/pack.json";

    @TempDir
    Path dir;

    /** Copies a shipped pack (manifest, seed, every resource) out of the class path into the data directory. */
    void copyShippedPack() throws IOException {
        ManifestPack shipped = ManifestPack.load(getClass().getClassLoader(), PACK);
        copy(PACK);
        for (PackDescriptor.PackResource r : shipped.descriptor().resources()) {
            copy(r.path());
        }
        String seed = PACK.replace("pack.json", "seed.json");
        if (getClass().getClassLoader().getResource(seed) != null) {
            copy(seed);
        }
    }

    void copy(String path) throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            Path t = dir.resolve(path);
            Files.createDirectories(t.getParent());
            Files.copy(in, t);
        }
    }

    @Test
    void aPackCopiedOutOfTheBuildLoadsAsDataWithTheSameDescriptor() throws IOException {
        copyShippedPack();
        List<SangamPack> packs = DataPackDirectory.load(dir);
        assertEquals(1, packs.size());
        PackDescriptor d = packs.get(0).descriptor();
        PackDescriptor shipped = ManifestPack.load(getClass().getClassLoader(), PACK).descriptor();
        assertEquals(shipped.id(), d.id());
        assertEquals(shipped.version(), d.version());
        assertEquals(shipped.resources(), d.resources());
        try (InputStream in = packs.get(0).open(d.resources().get(0).path())) {
            assertTrue(in.readAllBytes().length > 0, "resource served from the directory");
        }
    }

    @Test
    void aMissingResourceRefusesThePackAndNamesIt() throws IOException {
        copyShippedPack();
        PackDescriptor d = DataPackDirectory.load(dir).get(0).descriptor();
        Files.delete(dir.resolve(d.resources().get(0).path()));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DataPackDirectory.load(dir));
        assertTrue(e.getMessage().startsWith("PACK_INVALID " + PACK + ": missing"), e.getMessage());
    }

    @Test
    void aVersionThatIsNotMajorMinorPatchIsRefused() throws IOException {
        copyShippedPack();
        Path m = dir.resolve(PACK);
        String json = Files.readString(m, StandardCharsets.UTF_8).replaceFirst("\"version\": \"[^\"]*\"", "\"version\": \"latest\"");
        Files.writeString(m, json, StandardCharsets.UTF_8);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DataPackDirectory.load(dir));
        assertTrue(e.getMessage().contains("version must be MAJOR.MINOR.PATCH"), e.getMessage());
    }

    @Test
    void aPathOutsideTheDirectoryIsRefused() throws IOException {
        copyShippedPack();
        Path m = dir.resolve(PACK);
        String json = Files.readString(m, StandardCharsets.UTF_8).replaceFirst("\"path\": \"packs/", "\"path\": \"../packs/");
        Files.writeString(m, json, StandardCharsets.UTF_8);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DataPackDirectory.load(dir));
        assertTrue(e.getMessage().contains("path leaves the pack directory"), e.getMessage());
    }

    @Test
    void aDirectoryWithoutPacksIsRefusedAndNoCodeIsEverLoaded() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> DataPackDirectory.load(dir));
        Files.createDirectories(dir.resolve("x"));
        Files.write(dir.resolve("x/Evil.class"), new byte[] {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE});
        ClassLoader l = new DataPackDirectory.DataOnlyLoader(dir.toAbsolutePath().normalize());
        assertThrows(ClassNotFoundException.class, () -> l.loadClass("x.Evil"));
    }
}
