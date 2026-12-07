package com.mariana;

import com.mariana.model.GameSession;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Gameplay and persistence stay in the pure-Java model: render, input and HUD call into it, never the reverse. */
public final class ModelPurityChecks {
    /** Any LibGDX or LWJGL type, or any Mariana type outside the model package. */
    private static final Pattern FOREIGN = Pattern.compile("org/lwjgl/[A-Za-z0-9_/$]+|com/(badlogic/[A-Za-z0-9_/$]+|mariana/(?!model/)[A-Za-z0-9_/$]+)");

    public static void verify() throws Exception {
        var violations = foreignReferences(modelClasses());
        if (!violations.isEmpty())
            throw new AssertionError("The model package reaches outside itself: " + String.join(", ", violations));
    }

    /** Scans compiled constant pools, so imports, static imports and fully qualified names are all caught. */
    static TreeSet<String> foreignReferences(Map<String, byte[]> classes) {
        var found = new TreeSet<String>();
        classes.forEach((name, bytes) -> {
            var matcher = FOREIGN.matcher(new String(bytes, StandardCharsets.ISO_8859_1));
            while (matcher.find()) found.add(name + " -> " + matcher.group().replace('/', '.'));
        });
        return found;
    }

    private static Map<String, byte[]> modelClasses() throws Exception {
        URI location = GameSession.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        Path root = Path.of(location);
        if (Files.isDirectory(root)) return read(root.resolve("com/mariana/model"));
        try (var jar = FileSystems.newFileSystem(root)) {
            return read(jar.getPath("/com/mariana/model"));
        }
    }

    private static Map<String, byte[]> read(Path packageDir) throws Exception {
        var classes = new java.util.TreeMap<String, byte[]>();
        try (Stream<Path> files = Files.walk(packageDir)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".class"))::iterator)
                classes.put(packageDir.relativize(file).toString(), Files.readAllBytes(file));
        }
        if (classes.size() < 10) throw new AssertionError("Found only " + classes.size() + " model classes under " + packageDir);
        return classes;
    }

    /** The scan flags each kind of leak and ignores model-internal references. */
    public static void selfTest() {
        var planted = Map.of(
            "Clean.class", "Lcom/mariana/model/GameSession;java/util/List".getBytes(StandardCharsets.ISO_8859_1),
            "Gdx.class", "Lcom/badlogic/gdx/math/Vector3;".getBytes(StandardCharsets.ISO_8859_1),
            "Render.class", "com/mariana/render/WorldRenderer".getBytes(StandardCharsets.ISO_8859_1),
            "Root.class", "Lcom/mariana/AudioDirector;".getBytes(StandardCharsets.ISO_8859_1));
        var found = foreignReferences(planted);
        if (found.size() != 3 || found.stream().anyMatch(v -> v.startsWith("Clean")))
            throw new AssertionError("Purity scan misreads planted classes: " + found);
    }
}
