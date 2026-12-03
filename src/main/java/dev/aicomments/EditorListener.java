package dev.aicomments;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileEditor.*;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

public final class EditorListener implements FileEditorManagerListener {
    @Override public void fileOpened(@NotNull FileEditorManager manager, @NotNull VirtualFile file) { refresh(manager); }
    @Override public void fileClosed(@NotNull FileEditorManager manager, @NotNull VirtualFile file) { refresh(manager); }
    @Override public void selectionChanged(@NotNull FileEditorManagerEvent event) { refresh(event.getManager()); }

    private void refresh(FileEditorManager manager) {
        var project = manager.getProject();
        ApplicationManager.getApplication().invokeLater(() -> {
            if (!project.isDisposed()) project.getService(CommentsService.class).refreshEditors();
        });
    }
}
