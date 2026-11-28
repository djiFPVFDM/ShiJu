import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** Uses the JDK compiler without triggering restricted Windows ZipFS cleanup. */
public final class CompileSources {
    public static void main(String[] args) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("A full JDK is required");
        StandardJavaFileManager manager = compiler.getStandardFileManager(null, Locale.ENGLISH, StandardCharsets.UTF_8);
        List<File> sources = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(args[2]), StandardCharsets.UTF_8)) {
            String name = line.trim();
            if (name.startsWith("\"") && name.endsWith("\"")) name = name.substring(1, name.length() - 1);
            if (!name.isEmpty()) sources.add(new File(name));
        }
        List<String> options = Arrays.asList("-encoding", "UTF-8", "-source", "8", "-target", "8",
                "-bootclasspath", args[0], "-d", args[1]);
        boolean success = compiler.getTask(null, manager, null, options, null, manager.getJavaFileObjectsFromFiles(sources)).call();
        // This short-lived process releases SDK archive handles on exit. Closing the
        // manager explicitly can fail while resolving SDK paths in restricted Windows.
        if (!success) System.exit(1);
    }
}
