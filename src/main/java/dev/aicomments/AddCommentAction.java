package dev.aicomments;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VfsUtilCore;
import org.jetbrains.annotations.NotNull;

public final class AddCommentAction extends DumbAwareAction {
    @Override public @NotNull ActionUpdateThread getActionUpdateThread() { return ActionUpdateThread.BGT; }

    @Override public void update(@NotNull AnActionEvent event) {
        Editor editor = event.getData(CommonDataKeys.EDITOR);
        event.getPresentation().setEnabled(event.getProject() != null && editor != null
            && FileDocumentManager.getInstance().getFile(editor.getDocument()) != null);
    }

    @Override public void actionPerformed(@NotNull AnActionEvent event) {
        var project = event.getProject();
        var editor = event.getData(CommonDataKeys.EDITOR);
        if (project == null || editor == null) return;
        var document = editor.getDocument();
        var file = FileDocumentManager.getInstance().getFile(document);
        if (file == null) return;
        var selection = editor.getSelectionModel();
        int start = selection.hasSelection() ? selection.getSelectionStart() : editor.getCaretModel().getOffset();
        int end = selection.hasSelection() ? Math.max(start, selection.getSelectionEnd() - 1) : start;
        int firstLine = document.getLineNumber(start);
        int lastLine = document.getLineNumber(end);
        var service = project.getService(CommentsService.class);
        if (!selection.hasSelection()) {
            var existing = service.commentAt(file, firstLine + 1);
            if (existing != null) {
                service.edit(existing);
                return;
            }
        }
        var comment = new Comment();
        comment.id = java.util.UUID.randomUUID().toString();
        var base = project.getBasePath();
        var baseFile = base == null ? null : com.intellij.openapi.vfs.LocalFileSystem.getInstance().findFileByPath(base);
        String relative = baseFile == null ? null : VfsUtilCore.getRelativePath(file, baseFile, '/');
        comment.filePath = relative == null ? file.getPath() : relative;
        comment.line = comment.capturedLine = firstLine + 1;
        comment.endLine = comment.capturedEndLine = lastLine + 1;
        comment.code = document.getText(new TextRange(document.getLineStartOffset(firstLine), document.getLineEndOffset(lastLine)));
        var dialog = new CommentDialog(project, comment.filePath + ":" + comment.line
            + (comment.endLine == comment.line ? "" : "-" + comment.endLine), "");
        if (!dialog.showAndGet()) return;
        comment.text = dialog.text();
        service.add(comment);
    }
}
