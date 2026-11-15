import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.UBJsonWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Lossless format conversion only; geometry and textures must already be export-ready. */
public final class G3dbConvert {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected input.g3dj output.g3db");
        var model = new JsonReader().parse(new FileHandle(args[0]));
        try (var writer = new UBJsonWriter(Files.newOutputStream(Path.of(args[1]),
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))) {
            writer.value(model);
        }
    }
}
