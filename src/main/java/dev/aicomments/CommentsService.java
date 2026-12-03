package dev.aicomments;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.components.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.RangeMarker;
import com.intellij.openapi.editor.markup.*;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.util.messages.Topic;
import java.awt.datatransfer.StringSelection;
import java.nio.file.Path;
import java.util.*;
import javax.swing.Icon;
import org.jetbrains.annotations.NotNull;

@Service(Service.Level.PROJECT)
@State(name = "AIComments", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public final class CommentsService implements PersistentStateComponent<CommentsService.Data>, Disposable {
    public static final Topic<Runnable> CHANGED = Topic.create("AI comments changed", Runnable.class);
    public static final class Data {
        public List<Comment> comments = new ArrayList<>();
    }

    private final Project project;
    private Data data = new Data();
    private final Map<String, RangeMarker> anchors = new HashMap<>();
    private final Map<Editor, List<RangeHighlighter>> highlights = new HashMap<>();

    public CommentsService(Project project) { this.project = project; }

    @Override public Data getState() { syncLines(); return data; }
    @Override public void loadState(@NotNull Data state) { data = state; }

    public List<Comment> comments() { syncLines(); return List.copyOf(data.comments); }

    private VirtualFile file(Comment comment) {
        Path path = Path.of(comment.filePath);
        if (!path.isAbsolute()) {
            if (project.getBasePath() == null) return null;
            path = Path.of(project.getBasePath()).resolve(path);
        }
        return LocalFileSystem.getInstance().findFileByPath(path.toString());
    }

    private void syncLines() {
        for (var comment : data.comments) {
            var marker = anchors.get(comment.id);
            if (marker == null || !marker.isValid()) continue;
            var document = marker.getDocument();
            comment.line = document.getLineNumber(marker.getStartOffset()) + 1;
            comment.endLine = document.getLineNumber(Math.max(marker.getStartOffset(), marker.getEndOffset() - 1)) + 1;
        }
    }

    public void add(Comment comment) {
        data.comments.add(comment);
        changed();
    }

    public void edit(Comment comment) {
        syncLines();
        var dialog = new CommentDialog(project, comment.filePath + ":" + comment.line
            + (comment.endLine == comment.line ? "" : "-" + comment.endLine), comment.text, true);
        if (dialog.showAndGet()) {
            comment.text = dialog.text();
            changed();
        } else if (dialog.getExitCode() == CommentDialog.DELETE_EXIT_CODE) {
            delete(comment);
        }
    }

    public Comment commentAt(VirtualFile target, int line) {
        syncLines();
        return data.comments.stream()
            .filter(comment -> target.equals(file(comment)) && comment.line <= line && line <= comment.endLine)
            .findFirst().orElse(null);
    }

    public void delete(Comment comment) {
        data.comments.remove(comment);
        var marker = anchors.remove(comment.id);
        if (marker != null) marker.dispose();
        changed();
    }

    public void copyPrompt() {
        if (!data.comments.isEmpty()) {
            CopyPasteManager.getInstance().setContents(new StringSelection(PromptFormatter.format(comments())));
        }
    }

    public void navigate(Comment comment) {
        syncLines();
        var file = file(comment);
        if (file == null) {
            com.intellij.openapi.ui.Messages.showInfoMessage(project, "File is unavailable: " + comment.filePath, "AI Comments");
            return;
        }
        var document = FileDocumentManager.getInstance().getDocument(file);
        int line = document == null ? 0 : Math.min(comment.line - 1, document.getLineCount() - 1);
        new OpenFileDescriptor(project, file, Math.max(0, line), 0).navigate(true);
    }

    private void changed() {
        refreshEditors();
        project.getMessageBus().syncPublisher(CHANGED).run();
    }

    public void refreshEditors() {
        syncLines();
        for (var entry : highlights.entrySet()) {
            if (!entry.getKey().isDisposed()) {
                for (var highlighter : entry.getValue()) entry.getKey().getMarkupModel().removeHighlighter(highlighter);
            }
        }
        highlights.clear();
        for (var editor : EditorFactory.getInstance().getAllEditors()) {
            if (editor.isDisposed() || editor.getProject() != project) continue;
            var editorFile = FileDocumentManager.getInstance().getFile(editor.getDocument());
            if (editorFile == null) continue;
            for (var comment : data.comments) {
                if (!editorFile.equals(file(comment))) continue;
                var document = editor.getDocument();
                var marker = anchors.get(comment.id);
                if (marker == null) {
                    int line = Math.clamp(comment.line - 1, 0, document.getLineCount() - 1);
                    int endLine = Math.clamp(comment.endLine - 1, line, document.getLineCount() - 1);
                    marker = document.createRangeMarker(document.getLineStartOffset(line), document.getLineEndOffset(endLine));
                    marker.setGreedyToRight(true);
                    anchors.put(comment.id, marker);
                }
                if (!marker.isValid()) continue;
                var highlighter = editor.getMarkupModel().addRangeHighlighter(marker.getStartOffset(), marker.getEndOffset(),
                    HighlighterLayer.ADDITIONAL_SYNTAX, null, HighlighterTargetArea.LINES_IN_RANGE);
                highlighter.setGutterIconRenderer(new CommentGutter(comment));
                highlighter.setErrorStripeMarkColor(com.intellij.ui.JBColor.BLUE);
                highlighter.setErrorStripeTooltip(comment.text);
                highlights.computeIfAbsent(editor, ignored -> new ArrayList<>()).add(highlighter);
            }
        }
    }

    private final class CommentGutter extends GutterIconRenderer {
        private final Comment comment;
        CommentGutter(Comment comment) { this.comment = comment; }
        @Override public @NotNull Icon getIcon() { return AllIcons.General.Balloon; }
        @Override public String getTooltipText() { return "AI: " + comment.text.replace("<", "&lt;"); }
        @Override public boolean isNavigateAction() { return true; }
        @Override public com.intellij.openapi.actionSystem.AnAction getClickAction() {
            return new com.intellij.openapi.project.DumbAwareAction() {
                @Override public void actionPerformed(@NotNull com.intellij.openapi.actionSystem.AnActionEvent event) { edit(comment); }
            };
        }
        @Override public boolean equals(Object other) { return other instanceof CommentsService.CommentGutter gutter && comment.id.equals(gutter.comment.id); }
        @Override public int hashCode() { return comment.id.hashCode(); }
    }

    @Override public void dispose() {
        for (var entry : highlights.entrySet()) {
            if (!entry.getKey().isDisposed()) {
                for (var highlighter : entry.getValue()) entry.getKey().getMarkupModel().removeHighlighter(highlighter);
            }
        }
        highlights.clear();
        anchors.values().forEach(RangeMarker::dispose);
        anchors.clear();
    }
}
