package mod.hey.studios.project.folder;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import a.a.a.wq;
import pro.sketchware.utility.FileUtil;

/**
 * Stores the folders shown in the projects list.
 * <p>
 * Folders are kept in {@code .sketchware/data/folders.json}, so they are not part of a project's
 * own data and deleting a project never deletes the folder it was in.
 */
public class ProjectFolderManager {

    /** The id used for "no folder", i.e. the top level of the projects list. */
    public static final String ROOT_ID = "";

    private static final String FOLDERS_FILE_NAME = "folders.json";
    private static final String KEY_FOLDERS = "folders";
    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_PARENT_ID = "parent_id";
    private static final String KEY_PROJECTS = "projects";

    private final LinkedHashMap<String, ProjectFolder> folders = new LinkedHashMap<>();

    public ProjectFolderManager() {
        load();
    }

    private static File getFoldersFile() {
        return new File(wq.getAbsolutePathOf(".sketchware" + File.separator + "data"), FOLDERS_FILE_NAME);
    }

    public void load() {
        folders.clear();
        File file = getFoldersFile();
        if (!file.exists()) return;

        try {
            JSONObject json = new JSONObject(FileUtil.readFile(file.getAbsolutePath()));
            JSONArray array = json.optJSONArray(KEY_FOLDERS);
            if (array == null) return;

            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                ProjectFolder folder = ProjectFolder.fromJson(item);
                if (folder != null && !folder.getId().isEmpty()) {
                    folders.put(folder.getId(), folder);
                }
            }
        } catch (JSONException ignored) {
            // A broken file just means no folders; it gets rewritten on the next change.
        }
    }

    public void save() {
        JSONArray array = new JSONArray();
        for (ProjectFolder folder : folders.values()) {
            array.put(folder.toJson());
        }

        JSONObject json = new JSONObject();
        try {
            json.put(KEY_FOLDERS, array);
        } catch (JSONException ignored) {
        }

        File file = getFoldersFile();
        FileUtil.makeDir(file.getParentFile().getAbsolutePath());
        FileUtil.writeFile(file.getAbsolutePath(), json.toString());
    }

    public List<ProjectFolder> getFolders(String parentId) {
        List<ProjectFolder> result = new ArrayList<>();
        for (ProjectFolder folder : folders.values()) {
            if (folder.getParentId().equals(safeId(parentId))) {
                result.add(folder);
            }
        }
        return result;
    }

    public ProjectFolder getFolder(String folderId) {
        if (folderId == null) return null;
        return folders.get(folderId);
    }

    public String getParentId(String folderId) {
        ProjectFolder folder = getFolder(folderId);
        return folder == null ? ROOT_ID : folder.getParentId();
    }

    public boolean isNameTaken(String name, String parentId) {
        return isNameTaken(name, parentId, null);
    }

    /**
     * @param excludeId a folder to ignore, so a folder can keep its own name while being renamed
     */
    public boolean isNameTaken(String name, String parentId, String excludeId) {
        for (ProjectFolder folder : getFolders(parentId)) {
            if (excludeId != null && folder.getId().equals(excludeId)) continue;
            if (folder.getName().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    /** All folders, ordered depth first, so a nested folder always comes after its parent. */
    public List<ProjectFolder> getAllFolders() {
        List<ProjectFolder> ordered = new ArrayList<>();
        collectFolders(ROOT_ID, ordered, new HashSet<>());
        for (ProjectFolder folder : folders.values()) {
            if (!ordered.contains(folder)) ordered.add(folder);
        }
        return ordered;
    }

    private void collectFolders(String parentId, List<ProjectFolder> out, Set<String> visited) {
        List<ProjectFolder> children = getFolders(parentId);
        children.sort(Comparator.comparing(ProjectFolder::getName, String.CASE_INSENSITIVE_ORDER));
        for (ProjectFolder child : children) {
            if (!visited.add(child.getId())) continue;
            out.add(child);
            collectFolders(child.getId(), out, visited);
        }
    }

    /** The full folder path, e.g. {@code Games / Racing}. */
    public String getPath(String folderId) {
        return getPath(folderId, 0);
    }

    private String getPath(String folderId, int depth) {
        ProjectFolder folder = getFolder(folderId);
        if (folder == null || depth > 32) return "";
        String parentPath = getPath(folder.getParentId(), depth + 1);
        return parentPath.isEmpty() ? folder.getName() : parentPath + " / " + folder.getName();
    }

    public void renameFolder(String folderId, String newName) {
        ProjectFolder folder = getFolder(folderId);
        if (folder == null || newName == null || newName.isEmpty()) return;
        folder.setName(newName);
        save();
    }

    /**
     * Deletes a folder only. The projects and folders it contained are moved to its parent, so
     * nothing is lost.
     */
    public void deleteFolder(String folderId) {
        ProjectFolder folder = getFolder(folderId);
        if (folder == null) return;

        String parentId = folder.getParentId();
        for (ProjectFolder child : folders.values()) {
            if (child.getParentId().equals(folderId)) {
                child.setParentId(parentId);
            }
        }

        List<String> projectIds = new ArrayList<>(folder.getProjectIds());
        folders.remove(folderId);
        for (String scId : projectIds) {
            addProject(parentId, scId);
        }
        save();
    }

    public ProjectFolder createFolder(String name, String parentId) {
        ProjectFolder folder = new ProjectFolder(
                "folder_" + System.currentTimeMillis(),
                name,
                safeId(parentId)
        );
        folders.put(folder.getId(), folder);
        save();
        return folder;
    }

    public void addProject(String folderId, String scId) {
        if (scId == null) return;

        for (ProjectFolder other : folders.values()) {
            other.getProjectIds().remove(scId);
        }

        ProjectFolder folder = getFolder(folderId);
        if (folder == null) {
            // Moving to the top level: no folder needs to know about the project.
            save();
            return;
        }

        folder.getProjectIds().add(scId);
        save();
    }

    public void removeProject(String scId) {
        if (scId == null) return;

        boolean changed = false;
        for (ProjectFolder folder : folders.values()) {
            changed |= folder.getProjectIds().remove(scId);
        }
        if (changed) save();
    }

    public boolean isProjectInFolder(String scId) {
        return getFolderIdOfProject(scId) != null;
    }

    public String getFolderIdOfProject(String scId) {
        if (scId == null) return null;

        for (ProjectFolder folder : folders.values()) {
            if (folder.getProjectIds().contains(scId)) return folder.getId();
        }
        return null;
    }

    private static String safeId(String folderId) {
        return folderId == null ? ROOT_ID : folderId;
    }

    public static class ProjectFolder {
        private final String id;
        private String name;
        private String parentId;
        private final List<String> projectIds;

        public ProjectFolder(String id, String name, String parentId) {
            this.id = id;
            this.name = name;
            this.parentId = parentId;
            this.projectIds = new ArrayList<>();
        }

        static ProjectFolder fromJson(JSONObject json) {
            String id = json.optString(KEY_ID, "");
            String name = json.optString(KEY_NAME, "");
            if (id.isEmpty() || name.isEmpty()) return null;

            ProjectFolder folder = new ProjectFolder(id, name, json.optString(KEY_PARENT_ID, ROOT_ID));
            JSONArray projects = json.optJSONArray(KEY_PROJECTS);
            if (projects != null) {
                for (int i = 0; i < projects.length(); i++) {
                    String scId = projects.optString(i, "");
                    if (!scId.isEmpty()) folder.projectIds.add(scId);
                }
            }
            return folder;
        }

        JSONObject toJson() {
            JSONObject json = new JSONObject();
            try {
                json.put(KEY_ID, id);
                json.put(KEY_NAME, name);
                json.put(KEY_PARENT_ID, parentId);
                JSONArray projects = new JSONArray();
                for (String projectId : projectIds) {
                    projects.put(projectId);
                }
                json.put(KEY_PROJECTS, projects);
            } catch (JSONException ignored) {
            }
            return json;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getParentId() {
            return parentId;
        }

        public void setParentId(String parentId) {
            this.parentId = parentId;
        }

        public List<String> getProjectIds() {
            return projectIds;
        }
    }
}
