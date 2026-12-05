package pro.sketchware.activities.main.fragments.projects;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SearchView;
import androidx.core.view.MenuProvider;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.besome.sketch.adapters.ProjectsAdapter;
import com.besome.sketch.design.DesignActivity;
import com.besome.sketch.editor.manage.library.ProjectComparator;
import com.besome.sketch.projects.MyProjectSettingActivity;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.transition.MaterialFadeThrough;
import pro.sketchware.utility.AnalyticsHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import a.a.a.DA;
import a.a.a.DB;
import a.a.a.MapUtils;
import a.a.a.lC;
import dev.chrisbanes.insetter.Insetter;
import dev.pranav.filepicker.FilePickerCallback;
import dev.pranav.filepicker.FilePickerDialogFragment;
import dev.pranav.filepicker.FilePickerOptions;
import dev.pranav.filepicker.SelectionMode;
import mod.hey.studios.project.ProjectTracker;
import mod.hey.studios.project.androidimport.AndroidProjectImporter;
import mod.hey.studios.project.androidimport.AndroidProjectScanner;
import mod.hey.studios.project.backup.BackupFactory;
import mod.hey.studios.project.backup.BackupRestoreManager;
import mod.hey.studios.project.folder.ProjectFolderManager;
import mod.hey.studios.project.folder.ProjectFolderManager.ProjectFolder;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.activities.main.activities.MainActivity;
import pro.sketchware.databinding.BottomSheetAndroidImportLogBinding;
import pro.sketchware.databinding.BottomSheetImportProjectBinding;
import pro.sketchware.databinding.BottomSheetNewProjectBinding;
import pro.sketchware.databinding.DialogInputLayoutBinding;
import pro.sketchware.databinding.MyprojectsBinding;
import pro.sketchware.databinding.SortProjectDialogBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.UI;

import static mod.hey.studios.project.folder.ProjectFolderManager.ROOT_ID;

public class ProjectsFragment extends DA {
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final List<HashMap<String, Object>> projectsList = new ArrayList<>();
    private final ProjectFolderManager folderManager = new ProjectFolderManager();
    private MyprojectsBinding binding;
    private ProjectsAdapter projectsAdapter;
    private ExtendedFloatingActionButton fab;
    private OnBackPressedCallback folderBackCallback;
    private String currentFolderId = ROOT_ID;
    private String pendingProjectFolderId = ROOT_ID;
    public final ActivityResultLauncher<Intent> openProjectSettings = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == Activity.RESULT_OK) {
            Intent data = result.getData();
            if (data != null) {
                String sc_id = data.getStringExtra("sc_id");
                if (data.getBooleanExtra("is_new", false)) {
                    if (!pendingProjectFolderId.isEmpty()) {
                        folderManager.addProject(pendingProjectFolderId, sc_id);
                    }
                    pendingProjectFolderId = ROOT_ID;
                    toDesignActivity(sc_id);
                    refreshProjectsList();
                } else {
                    updateProject(sc_id);
                }
            }
        }
    });
    private DB preference;
    private SearchView projectsSearchView;
    private MenuProvider menuProvider;
    private BackupRestoreManager backupRestoreManager;
    private int refreshGeneration;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setEnterTransition(new MaterialFadeThrough());
        setReturnTransition(new MaterialFadeThrough());
        setExitTransition(new MaterialFadeThrough());
        setReenterTransition(new MaterialFadeThrough());
    }

    @Override
    public void b(int requestCode) {
    }

    public void toDesignActivity(String sc_id) {
        Intent intent = new Intent(requireContext(), DesignActivity.class);
        ProjectTracker.setScId(sc_id);
        intent.putExtra("sc_id", sc_id);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        requireActivity().startActivity(intent);
    }

    @Override
    public void c(int requestCode) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + requireContext().getPackageName()));
        startActivity(intent);
    }

    @Override
    public void d() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).s();
        }
    }

    @Override
    public void e() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).s();
        }
    }

    public void toProjectSettingsActivity() {
        Intent intent = new Intent(getActivity(), MyProjectSettingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        openProjectSettings.launch(intent);
    }

    public void restoreProject() {
        getBackupRestoreManager().restore();
    }

    private BackupRestoreManager getBackupRestoreManager() {
        if (backupRestoreManager == null) {
            backupRestoreManager = new BackupRestoreManager(getActivity(), this);
        }
        return backupRestoreManager;
    }

    private void showImportBottomSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        BottomSheetImportProjectBinding sheetBinding = BottomSheetImportProjectBinding.inflate(LayoutInflater.from(requireContext()));
        sheet.setContentView(sheetBinding.getRoot());

        sheetBinding.importSwbFolder.setOnClickListener(v -> {
            sheet.dismiss();
            importSwbProjectsFolder();
        });

        sheetBinding.importProject.setOnClickListener(v -> {
            sheet.dismiss();
            restoreProject();
        });

        sheetBinding.importAndroidProject.setOnClickListener(v -> {
            sheet.dismiss();
            importAndroidProject();
        });

        sheet.show();
    }

    private void importAndroidProject() {
        FilePickerOptions options = new FilePickerOptions();
        options.setSelectionMode(SelectionMode.FOLDER);
        options.setTitle(getString(R.string.project_import_android_select_folder));

        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFileSelected(@NonNull File folder) {
                if (folder == null) return;
                showAndroidImportLog(folder);
            }
        };

        new FilePickerDialogFragment(options, callback).show(getChildFragmentManager(), "importAndroidProjectPicker");
    }

    /** Shows a live configuration log while the Android project is scanned and imported. */
    private void showAndroidImportLog(File folder) {
        Activity activity = getActivity();
        if (activity == null || activity.isFinishing()) return;

        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        BottomSheetAndroidImportLogBinding logBinding = BottomSheetAndroidImportLogBinding.inflate(LayoutInflater.from(requireContext()));
        sheet.setContentView(logBinding.getRoot());
        sheet.setCancelable(false);
        sheet.show();

        Context appContext = requireContext().getApplicationContext();
        StringBuilder logText = new StringBuilder();

        AndroidProjectScanner.Log logger = message -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                logText.append(message).append('\n');
                logBinding.log.setText(logText.toString());
                logBinding.scroll.post(() -> logBinding.scroll.fullScroll(View.FOCUS_DOWN));
            });
        };

        executorService.execute(() -> {
            String summary;
            String failure = null;
            try {
                AndroidProjectScanner.ScanResult scan = new AndroidProjectScanner(folder, logger).scan();
                AndroidProjectImporter.ImportResult result =
                        new AndroidProjectImporter(appContext, logger).importProject(scan);
                summary = getString(R.string.project_android_import_summary, result.projectName, result.screens);
            } catch (Exception e) {
                summary = getString(R.string.project_android_import_failed, String.valueOf(e.getMessage()));
                failure = String.valueOf(e.getMessage());
            }

            final String finalSummary = summary;
            final boolean failed = failure != null;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                logBinding.progress.setIndeterminate(false);
                logBinding.progress.setProgress(100);
                logBinding.status.setText(finalSummary);
                logBinding.close.setEnabled(true);
                if (!failed) refreshProjectsList();
            });
        });

        logBinding.close.setOnClickListener(v -> sheet.dismiss());
    }

    private void importSwbProjectsFolder() {
        FilePickerOptions options = new FilePickerOptions();
        options.setSelectionMode(SelectionMode.FOLDER);
        options.setTitle(getString(R.string.project_import_select_folder));

        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFileSelected(@NonNull File folder) {
                if (folder == null) return;
                executorService.execute(() -> {
                    List<File> backups = new ArrayList<>();
                    collectSwbFiles(folder, backups, 0);
                    backups.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

                    Activity activity = getActivity();
                    if (activity == null || activity.isFinishing()) return;
                    activity.runOnUiThread(() -> {
                        if (backups.isEmpty()) {
                            SketchwareUtil.toast(getString(R.string.project_import_no_backups));
                            return;
                        }
                        SketchwareUtil.toast(getString(R.string.project_import_queued, backups.size()));
                        restoreBackupsOneByOne(backups, 0);
                    });
                });
            }
        };

        new FilePickerDialogFragment(options, callback).show(getChildFragmentManager(), "importSwbFolderPicker");
    }

    /** Restores the backups one after another, so each project is finished before the next starts. */
    private void restoreBackupsOneByOne(List<File> backups, int index) {
        if (index >= backups.size()) {
            refreshProjectsList();
            return;
        }
        getBackupRestoreManager().doRestore(backups.get(index).getAbsolutePath(), false,
                () -> restoreBackupsOneByOne(backups, index + 1));
    }

    private static void collectSwbFiles(File directory, List<File> out, int depth) {
        if (directory == null || depth > 8) return;
        File[] children = directory.listFiles();
        if (children == null) return;

        for (File child : children) {
            if (child.isDirectory()) {
                collectSwbFiles(child, out, depth + 1);
            } else if (child.getName().toLowerCase(Locale.ENGLISH).endsWith("." + BackupFactory.EXTENSION)) {
                out.add(child);
            }
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
        binding = MyprojectsBinding.inflate(inflater, parent, false);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null; // avoid memory leaks
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        preference = new DB(requireContext(), "project");

        fab = requireActivity().findViewById(R.id.create_new_project);
        fab.setOnClickListener((v) -> showCreateBottomSheet());
        Insetter.builder().margin(WindowInsetsCompat.Type.navigationBars()).applyToView(fab);

        binding.swipeRefresh.setOnRefreshListener(this::refreshProjectsList);

        projectsAdapter = new ProjectsAdapter(this, projectsList);
        binding.myprojects.setAdapter(projectsAdapter);
        binding.myprojects.setHasFixedSize(true);

        binding.myprojects.post(this::refreshProjectsList); // wait for RecyclerView to be ready
        UI.addSystemWindowInsetToPadding(binding.specialActionContainer, true, false, true, false);
        UI.addSystemWindowInsetToPadding(binding.loadingContainer, true, false, true, true);
        UI.addSystemWindowInsetToPadding(binding.titleContainer, true, false, true, false);
        UI.addSystemWindowInsetToPadding(binding.myprojects, true, false, true, true);

        binding.nestedScroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            if (scrollY > oldScrollY) {
                fab.shrink();
            } else if (scrollY < oldScrollY) {
                fab.extend();
            }
        });

        binding.iconSort.setOnClickListener(v -> showProjectSortingDialog());
        binding.specialAction.getRoot().setOnClickListener(v -> showImportBottomSheet());
        binding.folderBack.setOnClickListener(v -> navigateToParentFolder());

        folderBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                navigateToParentFolder();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), folderBackCallback);

        updateFolderUi();

        menuProvider = new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.projects_fragment_menu, menu);
                projectsSearchView = (SearchView) menu.findItem(R.id.searchProjects).getActionView();
                if (projectsSearchView != null) {
                    projectsSearchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                        @Override
                        public boolean onQueryTextChange(String s) {
                            projectsAdapter.filterData(s);
                            return false;
                        }

                        @Override
                        public boolean onQueryTextSubmit(String s) {
                            if (s != null && !s.trim().isEmpty()) {
                                AnalyticsHelper.logFeatureSearch(getContext(), s, "projects");
                            }
                            return false;
                        }
                    });
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                return false;
            }
        };

        requireActivity().addMenuProvider(menuProvider);
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (getActivity() == null) return;
        if (hidden) {
            requireActivity().removeMenuProvider(menuProvider);
        } else {
            requireActivity().addMenuProvider(menuProvider);
        }
        if (folderBackCallback != null) {
            folderBackCallback.setEnabled(!hidden && !currentFolderId.isEmpty());
        }
    }

    public void openFolder(String folderId) {
        if (folderId == null || folderId.isEmpty()) return;
        currentFolderId = folderId;
        updateFolderUi();
        clearSearchQuery();
        refreshProjectsList();
    }

    private void navigateToParentFolder() {
        if (currentFolderId.isEmpty()) return;
        currentFolderId = folderManager.getParentId(currentFolderId);
        updateFolderUi();
        clearSearchQuery();
        refreshProjectsList();
    }

    private void clearSearchQuery() {
        if (projectsSearchView != null && !projectsSearchView.getQuery().toString().isEmpty()) {
            projectsSearchView.setQuery("", false);
        }
        if (binding != null) {
            binding.myprojects.scrollToPosition(0);
        }
    }

    private void updateFolderUi() {
        if (binding == null) return;

        boolean insideFolder = !currentFolderId.isEmpty();
        ProjectFolder folder = insideFolder ? folderManager.getFolder(currentFolderId) : null;

        binding.folderBack.setVisibility(insideFolder ? View.VISIBLE : View.GONE);
        binding.title.setText(folder != null ? folder.getName() : getString(R.string.common_word_projects));
        binding.specialActionContainer.setVisibility(insideFolder ? View.GONE : View.VISIBLE);

        if (fab != null) {
            fab.setText(insideFolder ? R.string.common_word_new : R.string.common_word_new_project);
        }
        if (folderBackCallback != null) {
            folderBackCallback.setEnabled(insideFolder && !isHidden());
        }
    }

    public void onProjectDeleted(String scId) {
        folderManager.removeProject(scId);
    }

    /** Every folder, ordered so a nested folder comes right after its parent. */
    public List<ProjectFolder> getAllFolders() {
        return folderManager.getAllFolders();
    }

    public String getFolderIdOfProject(String scId) {
        return folderManager.getFolderIdOfProject(scId);
    }

    /** The full folder path, e.g. {@code Games / Racing}. */
    public String getFolderPath(String folderId) {
        return folderManager.getPath(folderId);
    }

    public void moveProjectToFolder(String scId, String folderId) {
        folderManager.addProject(folderId, scId);
        refreshProjectsList();
    }

    /**
     * @return false if another folder in the same parent already uses that name
     */
    public boolean renameFolder(String folderId, String newName) {
        String parentId = folderManager.getParentId(folderId);
        if (folderManager.isNameTaken(newName, parentId, folderId)) {
            return false;
        }
        folderManager.renameFolder(folderId, newName);
        if (currentFolderId.equals(folderId)) {
            updateFolderUi();
        }
        refreshProjectsList();
        return true;
    }

    public void deleteFolder(String folderId) {
        boolean wasOpen = currentFolderId.equals(folderId);
        folderManager.deleteFolder(folderId);
        if (wasOpen) {
            currentFolderId = ROOT_ID;
            updateFolderUi();
        }
        refreshProjectsList();
    }

    private void showCreateBottomSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        BottomSheetNewProjectBinding sheetBinding = BottomSheetNewProjectBinding.inflate(LayoutInflater.from(requireContext()));
        sheet.setContentView(sheetBinding.getRoot());

        sheetBinding.newProject.setOnClickListener(v -> {
            pendingProjectFolderId = currentFolderId;
            sheet.dismiss();
            toProjectSettingsActivity();
        });

        sheetBinding.newFolder.setOnClickListener(v -> {
            sheet.dismiss();
            showCreateFolderDialog();
        });

        sheet.show();
    }

    private void showCreateFolderDialog() {
        DialogInputLayoutBinding dialogBinding = DialogInputLayoutBinding.inflate(getLayoutInflater());
        dialogBinding.textInputLayout.setHint(R.string.common_word_folder_name);
        dialogBinding.renameOccurrencesCheckBox.setVisibility(View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireActivity())
                .setTitle(R.string.common_word_new_folder)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_create, null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = Helper.getText(dialogBinding.inputText).trim();
            if (name.isEmpty()) {
                dialogBinding.textInputLayout.setError(getString(R.string.common_word_folder_name));
                return;
            }
            if (folderManager.isNameTaken(name, currentFolderId)) {
                dialogBinding.textInputLayout.setError(getString(R.string.project_folder_name_taken));
                return;
            }

            folderManager.createFolder(name, currentFolderId);
            dialog.dismiss();
            SketchwareUtil.toast(getString(R.string.project_folder_created));
            refreshProjectsList();
        });
    }

    public void refreshProjectsList() {
        // Check if the fragment is still attached to the activity
        if (!isAdded()) return;

        // Don't load project list without having permissions
        if (!c()) {
            if (binding.swipeRefresh.isRefreshing()) binding.swipeRefresh.setRefreshing(false);
            ((MainActivity) requireActivity()).s(); // ask for permissions
            return;
        }

        final int generation = ++refreshGeneration;
        final String folderId = currentFolderId;
        executorService.execute(() -> {
            folderManager.load();
            List<HashMap<String, Object>> loadedProjects = lC.a();
            loadedProjects.sort(new ProjectComparator(preference.d("sortBy"), preference.a("pinnedProject", "-1")));

            Set<String> existingProjectIds = new HashSet<>();
            for (HashMap<String, Object> project : loadedProjects) {
                existingProjectIds.add(MapUtils.c(project, "sc_id"));
            }

            List<HashMap<String, Object>> visibleProjects = new ArrayList<>();
            if (folderId.isEmpty()) {
                for (HashMap<String, Object> project : loadedProjects) {
                    if (!folderManager.isProjectInFolder(MapUtils.c(project, "sc_id"))) {
                        visibleProjects.add(project);
                    }
                }
            } else {
                ProjectFolder folder = folderManager.getFolder(folderId);
                List<String> projectIds = folder == null ? new ArrayList<>() : folder.getProjectIds();
                for (HashMap<String, Object> project : loadedProjects) {
                    if (projectIds.contains(MapUtils.c(project, "sc_id"))) {
                        visibleProjects.add(project);
                    }
                }
            }

            List<ProjectFolder> folders = folderManager.getFolders(folderId);
            folders.sort(Comparator.comparing(ProjectFolder::getName, String.CASE_INSENSITIVE_ORDER));

            List<HashMap<String, Object>> folderItems = new ArrayList<>();
            for (ProjectFolder folder : folders) {
                int projectCount = 0;
                for (String projectId : folder.getProjectIds()) {
                    if (existingProjectIds.contains(projectId)) projectCount++;
                }

                HashMap<String, Object> folderItem = new HashMap<>();
                folderItem.put(ProjectsAdapter.KEY_IS_FOLDER, true);
                folderItem.put(ProjectsAdapter.KEY_FOLDER_ID, folder.getId());
                folderItem.put(ProjectsAdapter.KEY_FOLDER_NAME, folder.getName());
                folderItem.put(ProjectsAdapter.KEY_FOLDER_COUNT, projectCount);
                folderItems.add(folderItem);
            }

            Activity activity = getActivity();
            if (activity != null && !activity.isFinishing()) {
                activity.runOnUiThread(() -> {
                    if (binding != null && generation == refreshGeneration) {
                        if (binding.swipeRefresh.isRefreshing()) binding.swipeRefresh.setRefreshing(false);
                        if (binding.loadingContainer.getVisibility() == View.VISIBLE) {
                            binding.loadingContainer.setVisibility(View.GONE);
                            binding.myprojects.setVisibility(View.VISIBLE);
                        }
                        projectsList.clear();
                        projectsList.addAll(visibleProjects);
                        projectsAdapter.setAllProjects(projectsList);
                        projectsAdapter.setFolderItems(folderItems);
                        if (projectsSearchView != null) {
                            projectsAdapter.filterData(projectsSearchView.getQuery().toString());
                        } else {
                            projectsAdapter.filterData("");
                        }
                    }
                });
            }
        });
    }

    private void updateProject(String sc_id) {
        executorService.execute(() -> {
            HashMap<String, Object> updatedProject = lC.b(sc_id);
            if (updatedProject != null) {
                Activity activity = getActivity();
                if (activity != null && !activity.isFinishing()) {
                    activity.runOnUiThread(() -> {
                        if (binding != null) {
                            refreshProjectsList();
                        }
                    });
                }
            }
        });
    }

    private void showProjectSortingDialog() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(requireActivity());
        dialog.setTitle(R.string.logic_sort_menu);

        SortProjectDialogBinding dialogBinding = SortProjectDialogBinding.inflate(LayoutInflater.from(requireActivity()));
        RadioButton sortByName = dialogBinding.sortByName;
        RadioButton sortByID = dialogBinding.sortByID;
        RadioButton sortOrderAsc = dialogBinding.sortOrderAsc;
        RadioButton sortOrderDesc = dialogBinding.sortOrderDesc;

        int storedValue = preference.a("sortBy", ProjectComparator.DEFAULT);
        if ((storedValue & ProjectComparator.SORT_BY_NAME) == ProjectComparator.SORT_BY_NAME) {
            sortByName.setChecked(true);
        } else if ((storedValue & ProjectComparator.SORT_BY_ID) == ProjectComparator.SORT_BY_ID) {
            sortByID.setChecked(true);
        }
        if ((storedValue & ProjectComparator.SORT_ORDER_ASCENDING) == ProjectComparator.SORT_ORDER_ASCENDING) {
            sortOrderAsc.setChecked(true);
        } else if ((storedValue & ProjectComparator.SORT_ORDER_DESCENDING) == ProjectComparator.SORT_ORDER_DESCENDING) {
            sortOrderDesc.setChecked(true);
        }

        dialog.setView(dialogBinding.getRoot());
        dialog.setPositiveButton(R.string.common_word_save, (v, which) -> {
            int sortValue = 0;
            if (sortByName.isChecked()) {
                sortValue |= ProjectComparator.SORT_BY_NAME;
            }
            if (sortByID.isChecked()) {
                sortValue |= ProjectComparator.SORT_BY_ID;
            }
            if (sortOrderAsc.isChecked()) {
                sortValue |= ProjectComparator.SORT_ORDER_ASCENDING;
            }
            if (sortOrderDesc.isChecked()) {
                sortValue |= ProjectComparator.SORT_ORDER_DESCENDING;
            }
            preference.a("sortBy", sortValue, true);
            v.dismiss();
            refreshProjectsList();
        });
        dialog.setNegativeButton(R.string.common_word_cancel, null);
        dialog.show();
    }
}
