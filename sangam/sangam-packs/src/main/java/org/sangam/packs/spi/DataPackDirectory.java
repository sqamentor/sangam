// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.spi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * SD-659 step 6: packs as data. A pack directory holds packs in the same layout as the class path
 * ({@code packs/<pack>/pack.json} plus the BPMN, DMN, forms, seed, menu and profile files the manifest names), so a
 * department's packs ship and version outside the Sangam build and the core never carries them.
 *
 * <p>Only data is read: the directory's loader serves resources and refuses every class, so a pack directory can
 * never add code. Every pack is checked before it is offered (fail closed, the message names the pack and the path):
 * {@code id} and {@code version} (MAJOR.MINOR.PATCH) set, every resource the manifest names exists, and no path
 * leaves the directory.
 */
public final class DataPackDirectory {

    static final Pattern VERSION = Pattern.compile("\\d+\\.\\d+\\.\\d+([-+][0-9A-Za-z.-]+)?");

    private DataPackDirectory() {
    }

    /** The packs under {@code root}; refused as a whole when one is invalid. */
    public static List<SangamPack> load(Path root) {
        Path dir = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(dir.resolve("packs"))) {
            throw new IllegalArgumentException("PACK_DIRECTORY_INVALID " + dir + ": no packs/ folder");
        }
        ClassLoader data = new DataOnlyLoader(dir);
        List<SangamPack> out = new ArrayList<>();
        List<Path> manifests;
        try (Stream<Path> s = Files.list(dir.resolve("packs"))) {
            manifests = s.map(p -> p.resolve("pack.json")).filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (Path m : manifests) {
            String rel = dir.relativize(m).toString().replace('\\', '/');
            ManifestPack p = ManifestPack.load(data, rel);
            check(dir, rel, p.descriptor());
            out.add(p);
        }
        return out;
    }

    static void check(Path dir, String manifest, PackDescriptor d) {
        String where = "PACK_INVALID " + manifest + ": ";
        if (d.id() == null || d.id().isBlank()) {
            throw new IllegalArgumentException(where + "id is required");
        }
        if (d.version() == null || !VERSION.matcher(d.version()).matches()) {
            throw new IllegalArgumentException(where + "version must be MAJOR.MINOR.PATCH, was " + d.version());
        }
        for (PackDescriptor.PackResource r : d.resources()) {
            Path f = dir.resolve(r.path()).normalize();
            if (!f.startsWith(dir)) {
                throw new IllegalArgumentException(where + "path leaves the pack directory: " + r.path());
            }
            if (!Files.isRegularFile(f)) {
                throw new IllegalArgumentException(where + "missing " + r.kind() + " " + r.path());
            }
        }
    }

    /** Serves files under one directory; never a class (packs are data). */
    static final class DataOnlyLoader extends ClassLoader {
        private final Path dir;

        DataOnlyLoader(Path dir) {
            super(null);
            this.dir = dir;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            throw new ClassNotFoundException("a pack directory carries no code: " + name);
        }

        @Override
        protected URL findResource(String name) {
            Path f = dir.resolve(name).normalize();
            if (!f.startsWith(dir) || !Files.isRegularFile(f)) {
                return null;
            }
            try {
                return f.toUri().toURL();
            } catch (MalformedURLException e) {
                return null;
            }
        }

        @Override
        protected Enumeration<URL> findResources(String name) {
            URL u = findResource(name);
            return java.util.Collections.enumeration(u == null ? List.of() : List.of(u));
        }
    }
}
