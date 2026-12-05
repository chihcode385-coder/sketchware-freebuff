package com.besome.sketch.adapters;

import android.app.Activity;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;

import androidx.annotation.DrawableRes;
import androidx.appcompat.app.AlertDialog;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.export.ExportProjectActivity;
import com.besome.sketch.lib.ui.LoadingDialog;
import com.besome.sketch.projects.MyProjectSettingActivity;
import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

import a.a.a.DB;
import a.a.a.lC;
import a.a.a.UiUtils;
import a.a.a.wq;
import a.a.a.MapUtils;
import mod.hey.studios.project.ProjectSettingsDialog;
import mod.hey.studios.project.backup.BackupRestoreManager;
import mod.hey.studios.project.folder.ProjectFolderManager.ProjectFolder;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.activities.main.fragments.projects.ProjectsFragment;
import pro.sketchware.databinding.BottomSheetFolderOptionsBinding;
import pro.sketchware.databinding.BottomSheetFolderPickerBinding;
import pro.sketchware.databinding.BottomSheetProjectOptionsBinding;
import pro.sketchware.databinding.DialogInputLayoutBinding;
import pro.sketchware.databinding.MyprojectsItemBinding;
import pro.sketchware.databinding.MyprojectsItemFolderBinding;
import pro.sketchware.utility.SketchwareUtil;

import static mod.hey.studios.project.folder.ProjectFolderManager.ROOT_ID;

public class ProjectsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_PROJECT = 0;
    private static final int TYPE_FOLDER = 1;
    public static final String KEY_IS_FOLDER = "is_folder";
    public static final String KEY_FOLDER_ID = "folder_id";
    public static final String KEY_FOLDER_NAME = "folder_name";
    public static final String KEY_FOLDER_COUNT = "folder_count";

    private final ProjectsFragment projectsFragment;
    private final Activity activity;
    private final DB preference;
    private List<HashMap<String, Object>> shownItems = new ArrayList<>();
    private List<HashMap<String, Object>> allProjects;
    private List<HashMap<String, Object>> folderItems = new ArrayList<>();

    public ProjectsAdapter(ProjectsFragment projectsFragment, List<HashMap<String, Object>> allProjects) {
        this.projectsFragment = projectsFragment;
        activity = projectsFragment.requireActivity();
        this.allProjects = allProjects;
        preference = new DB(activity, "project");

    }

    public void setAllProjects(List<HashMap<String, Object>> projects) {
        allProjects = projects;
    }

    public void setFolderItems(List<HashMap<String, Object>> folders) {
        folderItems = folders;
    }

    public static boolean isFolderItem(HashMap<String, Object> item) {
        return MapUtils.a(item, KEY_IS_FOLDER);
    }

    private static String getItemKey(HashMap<String, Object> item) {
        return isFolderItem(item)
                ? "folder:" + MapUtils.c(item, KEY_FOLDER_ID)
                : "project:" + MapUtils.c(item, "sc_id");
    }

    public void filterData(String query) {
        List<HashMap<String, Object>> newItems = new ArrayList<>();
        if (query.isEmpty()) {
            newItems.addAll(folderItems);
            newItems.addAll(allProjects);
        } else {
            for (HashMap<String, Object> project : allProjects) {
                if (matchesQuery(project, query)) {
                    newItems.add(project);
                }
            }
        }

        DiffUtil.DiffResult result = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return shownItems.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return getItemKey(shownItems.get(oldItemPosition))
                        .equalsIgnoreCase(getItemKey(newItems.get(newItemPosition)));
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                HashMap<String, Object> oldMap = shownItems.get(oldItemPosition);
                HashMap<String, Object> newMap = newItems.get(newItemPosition);

                if (isFolderItem(oldMap) || isFolderItem(newMap)) {
                    return MapUtils.c(oldMap, KEY_FOLDER_NAME).equals(MapUtils.c(newMap, KEY_FOLDER_NAME))
                            && MapUtils.b(oldMap, KEY_FOLDER_COUNT) == MapUtils.b(newMap, KEY_FOLDER_COUNT);
                }

                for (String key : Arrays.asList("my_app_name", "my_ws_name", "sc_ver_name", "sc_ver_code", "my_sc_pkg_name")) {
                    if (!MapUtils.c(oldMap, key).equals(MapUtils.c(newMap, key))) {
                        return false;
                    }
                }
                boolean oldCustomIcon = MapUtils.a(oldMap, "custom_icon");
                boolean newCustomIcon = MapUtils.a(newMap, "custom_icon");
                return oldCustomIcon == newCustomIcon;
            }
        }, true);
        shownItems = newItems;
        result.dispatchUpdatesTo(this);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return shownItems.size();
    }

    @Override
    public int getItemViewType(int position) {
        return isFolderItem(shownItems.get(position)) ? TYPE_FOLDER : TYPE_PROJECT;
    }

    private boolean matchesQuery(HashMap<String, Object> projectMap, String searchQuery) {
        searchQuery = searchQuery.toLowerCase();
        for (String key : Arrays.asList("sc_id", "my_ws_name", "my_app_name", "my_sc_pkg_name")) {
            if (MapUtils.c(projectMap, key).toLowerCase().contains(searchQuery)) {
                return true;
            }
        }
        return false;
    }

    @DrawableRes
    public static <T> int getShapedBackgroundForList(List<T> list, int position) {
        if (list.size() == 1) {
            return R.drawable.project_item_shape_alone;
        } else if (position == 0) {
            return R.drawable.project_item_shape_top;
        } else if (position == list.size() - 1) {
            return R.drawable.project_item_shape_bottom;
        } else {
            return R.drawable.project_item_shape_middle;
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        HashMap<String, Object> item = shownItems.get(position);

        if (holder instanceof FolderViewHolder) {
            bindFolder((FolderViewHolder) holder, item);
            return;
        }

        bindProject((ProjectViewHolder) holder, item);
    }

    private void bindFolder(FolderViewHolder holder, HashMap<String, Object> folderMap) {
        String folderId = MapUtils.c(folderMap, KEY_FOLDER_ID);

        holder.binding.folderName.setText(MapUtils.c(folderMap, KEY_FOLDER_NAME));
        holder.binding.folderCount.setText(activity.getString(R.string.project_folder_projects_count, MapUtils.b(folderMap, KEY_FOLDER_COUNT)));
        holder.binding.getRoot().setOnClickListener(v -> projectsFragment.openFolder(folderId));
        holder.binding.getRoot().setOnLongClickListener(v -> {
            showFolderOptionsBottomSheet(folderMap);
            return true;
        });
    }

    private void showFolderOptionsBottomSheet(HashMap<String, Object> folderMap) {
        String folderId = MapUtils.c(folderMap, KEY_FOLDER_ID);
        String folderName = MapUtils.c(folderMap, KEY_FOLDER_NAME);

        BottomSheetDialog sheet = new BottomSheetDialog(activity);
        BottomSheetFolderOptionsBinding binding = BottomSheetFolderOptionsBinding.inflate(LayoutInflater.from(activity));
        sheet.setContentView(binding.getRoot());
        binding.title.setText(folderName);

        binding.renameFolder.setOnClickListener(v -> {
            sheet.dismiss();
            showRenameFolderDialog(folderId, folderName);
        });

        binding.deleteFolder.setOnClickListener(v -> {
            sheet.dismiss();
            confirmDeleteFolder(folderId, folderName);
        });

        sheet.show();
    }

    private void showRenameFolderDialog(String folderId, String folderName) {
        DialogInputLayoutBinding dialogBinding = DialogInputLayoutBinding.inflate(LayoutInflater.from(activity));
        dialogBinding.textInputLayout.setHint(R.string.common_word_folder_name);
        dialogBinding.renameOccurrencesCheckBox.setVisibility(View.GONE);
        dialogBinding.inputText.setText(folderName);
        dialogBinding.inputText.setSelection(folderName.length());

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.project_folder_rename)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_save, null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = Helper.getText(dialogBinding.inputText).trim();
            if (name.isEmpty()) {
                dialogBinding.textInputLayout.setError(activity.getString(R.string.common_word_folder_name));
                return;
            }
            if (!projectsFragment.renameFolder(folderId, name)) {
                dialogBinding.textInputLayout.setError(activity.getString(R.string.project_folder_name_taken));
                return;
            }
            dialog.dismiss();
            SketchwareUtil.toast(activity.getString(R.string.project_folder_renamed));
        });
    }

    private void confirmDeleteFolder(String folderId, String folderName) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(activity);
        dialog.setIcon(R.drawable.ic_mtrl_delete);
        dialog.setTitle(R.string.project_folder_delete);
        dialog.setMessage(activity.getString(R.string.project_folder_delete_message, folderName));
        dialog.setPositiveButton(R.string.common_word_delete, (v, which) -> {
            projectsFragment.deleteFolder(folderId);
            SketchwareUtil.toast(activity.getString(R.string.project_folder_deleted));
        });
        dialog.setNegativeButton(R.string.common_word_cancel, null);
        dialog.show();
    }

    private void bindProject(ProjectViewHolder holder, HashMap<String, Object> projectMap) {
        holder.itemView.setBackgroundResource(getShapedBackgroundForList(shownItems, holder.getAbsoluteAdapterPosition()));
        String scId = MapUtils.c(projectMap, "sc_id");

        holder.binding.imgIcon.setImageResource(R.drawable.default_icon);

        if (MapUtils.c(projectMap, "sc_ver_code").isEmpty()) {
            projectMap.put("sc_ver_code", "1");
            projectMap.put("sc_ver_name", "1.0");
            lC.b(scId, projectMap);
        }

        if (MapUtils.b(projectMap, "sketchware_ver") <= 0) {
            projectMap.put("sketchware_ver", 61);
            lC.b(scId, projectMap);
        }

        if (MapUtils.a(projectMap, "custom_icon")) {
            String iconFolder = wq.e() + File.separator + scId;
            File iconFile = new File(iconFolder, "icon.png");
            if (iconFile.exists()) {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    Glide.with(activity)
                            .load(iconFile)
                            .signature(new ObjectKey(iconFile.lastModified()))
                            .placeholder(R.drawable.default_icon)
                            .error(R.drawable.default_icon)
                            .into(holder.binding.imgIcon);
                } else {
                    holder.binding.imgIcon.setImageResource(R.drawable.default_icon);
                }
            } else {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    Glide.with(activity).clear(holder.binding.imgIcon);
                }
                holder.binding.imgIcon.setImageResource(R.drawable.default_icon);
            }
        } else {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                Glide.with(activity).clear(holder.binding.imgIcon);
            }
            holder.binding.imgIcon.setImageResource(R.drawable.default_icon);
        }

        if (isPinned(projectMap)) {
            holder.binding.imgPin.setVisibility(View.VISIBLE);
        } else {
            holder.binding.imgPin.setVisibility(View.INVISIBLE);

        }

        String version = " - " + MapUtils.c(projectMap, "sc_ver_name") + " (" + MapUtils.c(projectMap, "sc_ver_code") + ")";
        holder.binding.appName.setText(MapUtils.c(projectMap, "my_ws_name") + version);
        holder.binding.projectName.setText(MapUtils.c(projectMap, "my_app_name"));
        holder.binding.packageName.setText(MapUtils.c(projectMap, "my_sc_pkg_name"));
        holder.binding.tvPublished.setVisibility(View.VISIBLE);
        holder.binding.tvPublished.setText(scId);
        holder.itemView.setTag("custom");

        holder.binding.getRoot().setOnClickListener(v -> {
            if (!UiUtils.a()) {
                projectsFragment.toDesignActivity(scId);
            }
        });

        View.OnClickListener showProjectSettingsDialog = v -> {
            UiUtils.a(v);
            int currentPosition = holder.getAbsoluteAdapterPosition();
            if (currentPosition != RecyclerView.NO_POSITION) {
                showProjectOptionsBottomSheet(projectMap, currentPosition);
            }
        };

        holder.binding.expand.setOnClickListener(showProjectSettingsDialog);
        holder.binding.imgIcon.setOnClickListener(v -> toProjectSettingOrRequestPermission(projectMap, holder.getAbsoluteAdapterPosition()));
        holder.binding.getRoot().setOnLongClickListener(v -> {
            int currentPosition = holder.getAbsoluteAdapterPosition();
            if (currentPosition != RecyclerView.NO_POSITION) {
                showProjectOptionsBottomSheet(projectMap, currentPosition);
            }
            return true;
        });
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FOLDER) {
            return new FolderViewHolder(MyprojectsItemFolderBinding.inflate(inflater, parent, false));
        }
        return new ProjectViewHolder(MyprojectsItemBinding.inflate(inflater, parent, false));
    }

    private void deleteProject(HashMap<String, Object> projectMap, int position) {
        LoadingDialog progressDialog = new LoadingDialog(activity);
        progressDialog.show();

        String scId = MapUtils.c(projectMap, "sc_id");
        new Thread(() -> {
            lC.a(activity, scId);
            projectsFragment.onProjectDeleted(scId);
            activity.runOnUiThread(() -> {
                progressDialog.dismiss();
                if (position >= 0 && position < shownItems.size()) {
                    shownItems.remove(position);
                }
                notifyDataSetChanged();
                allProjects.remove(projectMap);
            });
        }).start();
    }

    private void toProjectSettingOrRequestPermission(HashMap<String, Object> project, int index) {
        Intent intent = new Intent(activity, MyProjectSettingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", MapUtils.c(project, "sc_id"));
        intent.putExtra("is_update", true);
        intent.putExtra("index", index);
        projectsFragment.openProjectSettings.launch(intent);
    }

    private void showProjectSettingDialog(HashMap<String, Object> project) {
        new ProjectSettingsDialog(activity, MapUtils.c(project, "sc_id")).show();
    }

    private void backupProject(HashMap<String, Object> project) {
        String scId = MapUtils.c(project, "sc_id");
        String appName = MapUtils.c(project, "my_ws_name");
        new BackupRestoreManager(activity).backup(scId, appName);
    }

    private void toExportProjectActivity(HashMap<String, Object> project) {
        Intent intent = new Intent(activity, ExportProjectActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", MapUtils.c(project, "sc_id"));
        activity.startActivity(intent);
    }

    private void changePinState(HashMap<String, Object> projectMap) {
        if (isPinned(projectMap)) {
            preference.a("pinnedProject", "-1", true);
        } else {
            preference.a("pinnedProject", MapUtils.c(projectMap, "sc_id"), true);
        }
        projectsFragment.refreshProjectsList();
    }

    private boolean isPinned(HashMap<String, Object> projectMap) {
        return Objects.equals(MapUtils.c(projectMap, "sc_id"), preference.a("pinnedProject", "-1"));
    }

    private void showProjectOptionsBottomSheet(HashMap<String, Object> projectMap, int position) {
        BottomSheetDialog projectOptionsBSD = new BottomSheetDialog(activity);
        BottomSheetProjectOptionsBinding binding = BottomSheetProjectOptionsBinding.inflate(LayoutInflater.from(activity));
        projectOptionsBSD.setContentView(binding.getRoot());

        binding.title.setText(MapUtils.c(projectMap, "my_ws_name"));
        binding.tvProjectId.setText(MapUtils.c(projectMap, "sc_id"));

        binding.projectSettings.setOnClickListener(v -> {
            toProjectSettingOrRequestPermission(projectMap, position);
            projectOptionsBSD.dismiss();
        });

        binding.projectBackup.setOnClickListener(v -> {
            backupProject(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.pinProject.setOnClickListener(v -> {
            changePinState(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.exportSign.setOnClickListener(v -> {
            toExportProjectActivity(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.moveToFolder.setOnClickListener(v -> {
            projectOptionsBSD.dismiss();
            showMoveProjectBottomSheet(projectMap);
        });

        binding.projectConfig.setOnClickListener(v -> {
            showProjectSettingDialog(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.projectDelete.setOnClickListener(v -> {
            projectOptionsBSD.dismiss();
            MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(activity);
            dialog.setIcon(R.drawable.icon_delete);
            dialog.setTitle(R.string.delete_project_dialog_title);
            dialog.setMessage(Helper.getResString(R.string.delete_project_dialog_message).replace("%1$s", MapUtils.c(projectMap, "my_app_name")));
            dialog.setPositiveButton(R.string.common_word_delete, (v1, which) -> {
                deleteProject(projectMap, position);
                v1.dismiss();
            });
            dialog.setNegativeButton(R.string.common_word_cancel, null);
            dialog.show();
        });

        if (isPinned(projectMap)) {
            binding.pinIcon.setImageResource(R.drawable.ic_mtrl_unpin);
            binding.pinText.setText(R.string.common_word_unpin_project);
        } else {
            binding.pinIcon.setImageResource(R.drawable.ic_mtrl_pin);
            binding.pinText.setText(R.string.common_word_pin_project);
        }

        projectOptionsBSD.show();
    }

    private void showMoveProjectBottomSheet(HashMap<String, Object> projectMap) {
        String scId = MapUtils.c(projectMap, "sc_id");
        String currentFolderId = projectsFragment.getFolderIdOfProject(scId);

        BottomSheetDialog sheet = new BottomSheetDialog(activity);
        BottomSheetFolderPickerBinding binding = BottomSheetFolderPickerBinding.inflate(LayoutInflater.from(activity));
        sheet.setContentView(binding.getRoot());

        RadioGroup group = binding.folderOptions;
        String[] selectedFolderId = {currentFolderId == null ? ROOT_ID : currentFolderId};

        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            View checked = radioGroup.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                selectedFolderId[0] = (String) checked.getTag();
            }
        });

        addFolderOption(group, activity.getString(R.string.project_folder_none), ROOT_ID,
                currentFolderId == null);

        // Nested folders come right after their parent, and their path tells them apart.
        for (ProjectFolder folder : projectsFragment.getAllFolders()) {
            addFolderOption(group, projectsFragment.getFolderPath(folder.getId()), folder.getId(),
                    folder.getId().equals(currentFolderId));
        }

        binding.confirmMove.setOnClickListener(v -> {
            sheet.dismiss();
            projectsFragment.moveProjectToFolder(scId, selectedFolderId[0]);
            SketchwareUtil.toast(activity.getString(R.string.project_folder_moved));
        });

        sheet.show();
    }

    private void addFolderOption(RadioGroup group, String label, String folderId, boolean checked) {
        MaterialRadioButton button = new MaterialRadioButton(activity);
        button.setId(View.generateViewId());
        button.setText(label);
        button.setTag(folderId);

        int padding = (int) (12 * activity.getResources().getDisplayMetrics().density);
        button.setPadding(padding, padding, padding, padding);

        group.addView(button, new RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (checked) button.setChecked(true);
    }

    public static class ProjectViewHolder extends RecyclerView.ViewHolder {
        final MyprojectsItemBinding binding;

        ProjectViewHolder(MyprojectsItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    public static class FolderViewHolder extends RecyclerView.ViewHolder {
        final MyprojectsItemFolderBinding binding;

        FolderViewHolder(MyprojectsItemFolderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
