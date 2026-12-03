# AI Comments for WebStorm

Local code review notes for AI assistants. Add a comment to any editor line or selected range without opening a diff. Comments live in the project's `.idea/workspace.xml`; no API keys or network requests.

## Build

Requires Python 3 and WebStorm 2026.2 with its bundled JDK 25. Build against the actual installed IDE:

```sh
python3 scripts/build.py --ide ~/Applications/WebStorm.app
```

The build compiles Java sources, runs prompt formatting tests and produces `build/distributions/ai-comments-0.1.1.zip`. This MVP targets IntelliJ Platform build 262 only.

## Install

1. In WebStorm, open **Settings → Plugins → gear icon → Install Plugin from Disk…**.
2. Select `build/distributions/ai-comments-0.1.1.zip`.
3. Restart WebStorm if prompted.

## IdeaVim

Add to `~/.ideavimrc`:

```vim
nmap C <Action>(AIComments.AddComment)
xmap C <Action>(AIComments.AddComment)
```

Reload with `:source ~/.ideavimrc`. Uppercase `C` (`Shift+C` in the English layout) replaces Vim's change-to-end-of-line command in Normal mode. In Visual mode it comments on the selected lines. Insert mode is unaffected.

## Use

- Press `C` on a source line, enter a comment, press **Enter** or click **Save Comment**. Use **Shift+Enter** for a new line and **Escape** to cancel. Blank comments are not saved.
- Press `C` on a line that already has a comment to edit it. With overlapping comments, `C` opens the first one; use the tool window to select another. A Visual selection always creates a new comment.
- Without IdeaVim, use **Add AI Comment…** in the editor context menu or Find Action.
- Click a gutter comment icon to edit the comment. **Delete Comment** in the edit dialog removes it immediately; Escape cancels without changing it.
- Open **View → Tool Windows → AI Comments** to view, edit, delete, or navigate to notes.
- Click **Copy Prompt**, then paste into an AI conversation. The prompt includes file paths, line ranges, comments and captured source. Nothing is sent automatically.

Line anchors follow edits while their document is loaded. Captured source remains the original snapshot. File renames, external edits while a document is unloaded, and deletion of an entire anchor range can invalidate locations; check the source before applying suggestions. The list refreshes on comment changes; navigation and exported ranges use the current anchor when available.

## Validation

`scripts/build.py` verifies compilation against the installed WebStorm API and tests prompt formatting, Unicode and nested Markdown fences. Interactive installation, IdeaVim dispatch, persistence across restart and gutter rendering still require an IDE smoke test.
