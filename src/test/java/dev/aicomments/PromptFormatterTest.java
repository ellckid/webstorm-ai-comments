package dev.aicomments;

import java.util.List;

public final class PromptFormatterTest {
    public static void main(String[] args) {
        var comment = new Comment();
        comment.filePath = "src/example.md";
        comment.line = 12;
        comment.endLine = 14;
        comment.capturedLine = 4;
        comment.capturedEndLine = 6;
        comment.text = "Сохрани контекст";
        comment.code = "```js\nconst value = 1;\n```";
        String prompt = PromptFormatter.format(List.of(comment));
        assert prompt.contains("src/example.md:12-14") : "Current navigation range missing";
        assert prompt.contains("Captured source (lines 4-6)") : "Snapshot range missing";
        assert prompt.contains("Сохрани контекст") : "Unicode comment lost";
        assert prompt.contains("````\n```js") : "Nested Markdown fence breaks snapshot";
        assert PromptFormatter.format(List.of(comment, comment)).contains("## 2.") : "Multiple comments missing";
        System.out.println("Prompt formatter tests passed");
    }
}
