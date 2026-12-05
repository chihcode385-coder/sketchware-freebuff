package mod.hey.studios.project.androidimport;

import android.content.Context;

import com.besome.sketch.beans.ProjectFileBean;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import a.a.a.DeviceUtils;
import a.a.a.jC;
import a.a.a.lC;
import a.a.a.oB;
import a.a.a.wq;
import mod.hey.studios.project.ProjectSettings;
import mod.hey.studios.util.ProjectFile;
import pro.sketchware.utility.FileUtil;

/**
 * Imports a scanned Android project into Sketchware Pro:
 * creates the project, copies its layouts and Java sources into the project's custom file folders
 * and registers every layout as a Design screen.
 */
public class AndroidProjectImporter {

    public static class ImportResult {
        public String scId;
        public String projectName;
        public String packageName;
        public int screens;
        public int layoutsCopied;
        public int activitySourcesCopied;
        public int otherSourcesCopied;
    }

    private static final String[] THEME_COLOR_KEYS = {
            ProjectFile.COLOR_ACCENT,
            ProjectFile.COLOR_PRIMARY,
            ProjectFile.COLOR_PRIMARY_DARK,
            ProjectFile.COLOR_CONTROL_HIGHLIGHT,
            ProjectFile.COLOR_CONTROL_NORMAL
    };

    private final Context context;
    private final AndroidProjectScanner.Log log;

    public AndroidProjectImporter(Context context, AndroidProjectScanner.Log log) {
        this.context = context.getApplicationContext();
        this.log = log;
    }

    private void step(String message) {
        if (log != null) log.onStep(message);
    }

    public ImportResult importProject(AndroidProjectScanner.ScanResult scan) throws Exception {
        ImportResult result = new ImportResult();
        result.projectName = scan.projectName;
        result.packageName = scan.packageName;

        step("Creating the Sketchware project...");
        String scId = lC.b();
        result.scId = scId;
        step("  project id: " + scId);

        String projectName = scan.projectName == null || scan.projectName.trim().isEmpty()
                ? "ImportedProject" : scan.projectName.trim();
        String packageName = scan.packageName == null || scan.packageName.trim().isEmpty()
                ? "com.imported." + projectName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "")
                : scan.packageName.trim();
        result.packageName = packageName;

        HashMap<String, Object> data = new HashMap<>();
        data.put("sc_id", scId);
        data.put("my_sc_pkg_name", packageName);
        data.put("my_ws_name", projectName);
        data.put("my_app_name", projectName);
        data.put("my_sc_reg_dt", new java.text.SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
                .format(new java.util.Date()));
        data.put("custom_icon", false);
        data.put("isIconAdaptive", false);
        data.put("sc_ver_code", "1");
        data.put("sc_ver_name", "1.0");
        data.put("sketchware_ver", DeviceUtils.d(context));
        for (String key : THEME_COLOR_KEYS) {
            data.put(key, ProjectFile.getDefaultColor(key));
        }

        lC.a(scId, data);
        wq.a(context, scId);
        new oB().b(wq.b(scId));

        ProjectSettings settings = new ProjectSettings(scId);
        settings.setValue(ProjectSettings.SETTING_NEW_XML_COMMAND, ProjectSettings.SETTING_GENERIC_VALUE_TRUE);
        settings.setValue(ProjectSettings.SETTING_ENABLE_VIEWBINDING, ProjectSettings.SETTING_GENERIC_VALUE_FALSE);
        step("  project created: " + projectName + " (" + packageName + ")");

        String dataDir = wq.b(scId);
        File layoutTargetDir = new File(dataDir, "files/resource/layout");
        File javaTargetDir = new File(dataDir, "files/java");
        File extraSourceDir = new File(dataDir, "android-import/java");
        FileUtil.makeDir(layoutTargetDir.getAbsolutePath());
        FileUtil.makeDir(javaTargetDir.getAbsolutePath());
        FileUtil.makeDir(extraSourceDir.getAbsolutePath());

        List<String> screenBaseNames = new ArrayList<>();

        step("Copying layouts...");
        for (File layout : scan.layouts) {
            String fileName = layout.getName();
            String baseName = fileName.endsWith(".xml")
                    ? fileName.substring(0, fileName.length() - 4) : fileName;
            String safeName = AndroidProjectScanner.sanitize(baseName).toLowerCase(Locale.ROOT);
            if (safeName.isEmpty()) continue;
            try {
                FileUtil.copyFile(layout.getAbsolutePath(),
                        new File(layoutTargetDir, safeName + ".xml").getAbsolutePath());
                if (!screenBaseNames.contains(safeName)) screenBaseNames.add(safeName);
                result.layoutsCopied++;
                step("  layout: " + fileName + " -> " + safeName + ".xml");
            } catch (Exception e) {
                step("  layout failed: " + fileName + " (" + e.getMessage() + ")");
            }
        }

        step("Copying Java sources...");
        for (File source : scan.javaFiles) {
            String sourceName = source.getName();
            String activityJavaName = ProjectFileBean.getJavaName(stripExtension(sourceName).toLowerCase(Locale.ROOT));
            boolean belongsToScreen = false;
            for (String screen : screenBaseNames) {
                if (ProjectFileBean.getJavaName(screen).equalsIgnoreCase(activityJavaName)) {
                    belongsToScreen = true;
                    break;
                }
            }
            try {
                if (belongsToScreen) {
                    FileUtil.copyFile(source.getAbsolutePath(),
                            new File(javaTargetDir, activityJavaName).getAbsolutePath());
                    result.activitySourcesCopied++;
                    step("  activity source: " + sourceName + " -> files/java/" + activityJavaName);
                } else {
                    File target = new File(extraSourceDir, sourceName);
                    FileUtil.copyFile(source.getAbsolutePath(), target.getAbsolutePath());
                    result.otherSourcesCopied++;
                    step("  helper source: " + sourceName + " -> android-import/java/" + sourceName);
                }
            } catch (Exception e) {
                step("  source failed: " + sourceName + " (" + e.getMessage() + ")");
            }
        }
        for (File source : scan.kotlinFiles) {
            try {
                File target = new File(extraSourceDir, source.getName());
                FileUtil.copyFile(source.getAbsolutePath(), target.getAbsolutePath());
                result.otherSourcesCopied++;
                step("  kotlin source: " + source.getName() + " -> android-import/java/" + source.getName());
            } catch (Exception e) {
                step("  kotlin source failed: " + source.getName() + " (" + e.getMessage() + ")");
            }
        }

        step("Registering Design screens...");
        var projectFiles = jC.b(scId, false);
        ArrayList<ProjectFileBean> existing = projectFiles.b();
        boolean hasMain = false;
        if (existing != null) {
            for (ProjectFileBean bean : existing) {
                if ("main".equals(bean.fileName)) hasMain = true;
            }
        }
        int added = 0;
        for (String screen : screenBaseNames) {
            if (screen.equals("main")) hasMain = true;
            ProjectFileBean bean = new ProjectFileBean(ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY, screen);
            bean.keyboardSetting = ProjectFileBean.KEYBOARD_STATE_UNSPECIFIED;
            bean.orientation = ProjectFileBean.ORIENTATION_BOTH;
            projectFiles.a(bean);
            added++;
            step("  screen: " + bean.getXmlName() + " (" + bean.getJavaName() + ")");
        }
        if (!hasMain && added == 0) {
            ProjectFileBean main = new ProjectFileBean(ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY, "main");
            projectFiles.a(main);
            added++;
            step("  screen: main.xml (default, the project had no layouts)");
        }
        projectFiles.i();
        result.screens = added;

        step("Import finished: " + result.screens + " screens, "
                + result.layoutsCopied + " layouts, "
                + (result.activitySourcesCopied + result.otherSourcesCopied) + " sources");
        return result;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
