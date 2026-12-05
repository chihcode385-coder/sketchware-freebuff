package mod.hey.studios.project.androidimport;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an Android Studio / Gradle project folder so it can be imported into Sketchware Pro.
 * Every step is reported through {@link Log} so the import bottom sheet can show a real log.
 */
public class AndroidProjectScanner {

    public interface Log {
        void onStep(String message);
    }

    public static class ScanResult {
        public File root;
        public File moduleDir;
        public String projectName = "ImportedProject";
        public String packageName = "";
        public final List<String> activities = new ArrayList<>();
        public final List<File> layouts = new ArrayList<>();
        public final List<File> javaFiles = new ArrayList<>();
        public final List<File> kotlinFiles = new ArrayList<>();
        public boolean hasManifest;
        public boolean hasGradle;

        public int sourceFileCount() {
            return javaFiles.size() + kotlinFiles.size();
        }
    }

    private static final int MAX_DEPTH = 10;

    private static final Pattern SETTINGS_NAME =
            Pattern.compile("rootProject\\.name\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern MANIFEST_PACKAGE =
            Pattern.compile("<manifest[^>]*?package\\s*=\\s*\"([^\"]+)\"", Pattern.DOTALL);
    private static final Pattern APPLICATION_ID =
            Pattern.compile("applicationId\\s*=?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern NAMESPACE =
            Pattern.compile("namespace\\s*=?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ACTIVITY_NAME =
            Pattern.compile("<activity[^>]*?android:name\\s*=\\s*\"([^\"]+)\"", Pattern.DOTALL);

    private final File root;
    private final Log log;

    public AndroidProjectScanner(File root, Log log) {
        this.root = root;
        this.log = log;
    }

    private void step(String message) {
        if (log != null) log.onStep(message);
    }

    public ScanResult scan() {
        ScanResult result = new ScanResult();
        result.root = root;

        step("Project folder: " + root.getAbsolutePath());
        if (!root.isDirectory()) {
            step("ERROR: the selected path is not a folder");
            return result;
        }

        result.moduleDir = findModule(root);
        if (result.moduleDir != null) {
            step("Android module: " + relative(result.moduleDir));
        } else {
            step("WARNING: no module with src/main was found, using the selected folder");
            result.moduleDir = root;
        }

        String settingsGradle = readIfExists(new File(root, "settings.gradle"));
        if (settingsGradle.isEmpty()) settingsGradle = readIfExists(new File(root, "settings.gradle.kts"));
        Matcher nameMatcher = SETTINGS_NAME.matcher(settingsGradle);
        if (nameMatcher.find()) {
            result.projectName = nameMatcher.group(1).trim();
            step("settings.gradle: rootProject.name = " + result.projectName);
        } else {
            result.projectName = root.getName();
            step("settings.gradle: not found, using the folder name (" + result.projectName + ")");
        }

        File moduleBuildGradle = new File(result.moduleDir, "build.gradle");
        if (!moduleBuildGradle.exists()) moduleBuildGradle = new File(result.moduleDir, "build.gradle.kts");
        String moduleGradle = readIfExists(moduleBuildGradle);
        result.hasGradle = !moduleGradle.isEmpty();

        File manifest = new File(result.moduleDir, "src/main/AndroidManifest.xml");
        String manifestContent = readIfExists(manifest);
        result.hasManifest = !manifestContent.isEmpty();
        if (result.hasManifest) {
            step("AndroidManifest.xml: found at " + relative(manifest));
        } else {
            step("AndroidManifest.xml: not found, the package will be read from Gradle");
        }

        Matcher packageMatcher = MANIFEST_PACKAGE.matcher(manifestContent);
        if (packageMatcher.find()) {
            result.packageName = packageMatcher.group(1).trim();
            step("Package name (manifest): " + result.packageName);
        } else {
            Matcher idMatcher = APPLICATION_ID.matcher(moduleGradle);
            if (idMatcher.find()) {
                result.packageName = idMatcher.group(1).trim();
                step("Package name (applicationId): " + result.packageName);
            } else {
                Matcher nsMatcher = NAMESPACE.matcher(moduleGradle);
                if (nsMatcher.find()) {
                    result.packageName = nsMatcher.group(1).trim();
                    step("Package name (namespace): " + result.packageName);
                } else {
                    result.packageName = "com.imported." + sanitize(result.projectName).toLowerCase();
                    step("Package name: not found, using " + result.packageName);
                }
            }
        }

        Matcher activityMatcher = ACTIVITY_NAME.matcher(manifestContent);
        while (activityMatcher.find()) {
            String name = activityMatcher.group(1).trim();
            if (name.startsWith(".")) name = result.packageName + name;
            if (!result.activities.contains(name)) result.activities.add(name);
        }
        step("Activities in the manifest: " + result.activities.size());
        for (String activity : result.activities) {
            step("  activity: " + activity);
        }

        File resLayout = new File(result.moduleDir, "src/main/res/layout");
        collectFiles(resLayout, result.layouts, "xml", 2);
        step("Layouts in res/layout: " + result.layouts.size());
        for (File layout : result.layouts) {
            step("  layout: " + layout.getName());
        }

        collectSources(new File(result.moduleDir, "src/main/java"), result.javaFiles);
        collectSources(new File(result.moduleDir, "src/main/kotlin"), result.kotlinFiles);
        step("Java files: " + result.javaFiles.size() + ", Kotlin files: " + result.kotlinFiles.size());
        File[] otherSources = new File(result.moduleDir, "src/main").listFiles();
        if (otherSources != null && result.sourceFileCount() == 0) {
            step("WARNING: no sources found in src/main/java or src/main/kotlin");
        }

        step("Scan finished");
        return result;
    }

    private static File findModule(File root) {
        File app = new File(root, "app");
        if (new File(app, "src/main/AndroidManifest.xml").exists()
                || new File(app, "src/main").isDirectory()) {
            return app;
        }
        File[] children = root.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory() && new File(child, "src/main").isDirectory()) {
                    return child;
                }
            }
        }
        return null;
    }

    private static void collectFiles(File directory, List<File> out, String extension, int depth) {
        if (directory == null || !directory.isDirectory() || depth < 0) return;
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isFile() && child.getName().toLowerCase().endsWith("." + extension)) {
                out.add(child);
            }
        }
    }

    private static void collectSources(File directory, List<File> out) {
        if (directory == null || !directory.isDirectory()) return;
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) {
                collectSources(child, out);
            } else {
                String name = child.getName().toLowerCase();
                if (name.endsWith(".java") || name.endsWith(".kt")) out.add(child);
            }
        }
    }

    private String relative(File file) {
        String base = root.getAbsolutePath();
        String path = file.getAbsolutePath();
        if (path.startsWith(base)) {
            path = path.substring(base.length());
            if (path.startsWith(File.separator)) path = path.substring(1);
        }
        return path;
    }

    private static String readIfExists(File file) {
        if (file == null || !file.isFile()) return "";
        try {
            return new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static String sanitize(String name) {
        StringBuilder builder = new StringBuilder();
        for (char c : name.toCharArray()) {
            builder.append(Character.isLetterOrDigit(c) ? c : '_');
        }
        return builder.toString();
    }
}
