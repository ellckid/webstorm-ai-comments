package dev.aicomments;

import java.util.List;

public final class PromptFormatter {
    private PromptFormatter() {}

    public static String format(List<Comment> comments) {
        var result = new StringBuilder("Please address these code review comments. Code blocks are snapshots taken when each comment was created; check the current files before editing.\n");
        for (int i = 0; i < comments.size(); i++) {
            var comment = comments.get(i);
            String fence = "```";
            while (comment.code.contains(fence)) fence += "`";
            result.append("\n## ").append(i + 1).append(". ").append(comment.filePath)
                .append(":").append(comment.line);
            if (comment.endLine != comment.line) result.append("-").append(comment.endLine);
            result.append("\n\n").append(comment.text).append("\n\n")
                .append("Captured source (lines ").append(comment.capturedLine).append("-")
                .append(comment.capturedEndLine).append("):\n")
                .append(fence).append("\n").append(comment.code).append("\n").append(fence).append("\n");
        }
        return result.toString();
    }
}
