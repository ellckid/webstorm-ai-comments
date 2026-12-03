package dev.aicomments;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.*;
import com.intellij.ui.components.*;
import com.intellij.ui.content.ContentFactory;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import org.jetbrains.annotations.NotNull;

public final class CommentsToolWindow implements ToolWindowFactory {
    @Override public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        var service = project.getService(CommentsService.class);
        var model = new DefaultListModel<Comment>();
        var list = new JBList<Comment>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setEmptyText("Press C in IdeaVim or use Add AI Comment in the editor menu");
        list.setCellRenderer((view, comment, index, selected, focus) -> {
            var label = new JLabel(comment.filePath + ":" + comment.line + "  —  " + comment.text.replace('\n', ' '));
            label.putClientProperty("html.disable", true);
            label.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            label.setOpaque(true);
            label.setBackground(selected ? view.getSelectionBackground() : view.getBackground());
            label.setForeground(selected ? view.getSelectionForeground() : view.getForeground());
            return label;
        });
        var details = new JBTextArea();
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        list.addListSelectionListener(event -> {
            var comment = list.getSelectedValue();
            details.setText(comment == null ? "Select a comment to see its source snapshot."
                : comment.filePath + ":" + comment.line + "\n\n" + comment.text + "\n\nCaptured source:\n" + comment.code);
            details.setCaretPosition(0);
        });
        var copy = new JButton("Copy Prompt");
        var edit = new JButton("Edit");
        var delete = new JButton("Delete");
        var go = new JButton("Go to Code");
        copy.addActionListener(event -> service.copyPrompt());
        edit.addActionListener(event -> { var comment = list.getSelectedValue(); if (comment != null) service.edit(comment); });
        delete.addActionListener(event -> { var comment = list.getSelectedValue(); if (comment != null) service.delete(comment); });
        go.addActionListener(event -> { var comment = list.getSelectedValue(); if (comment != null) service.navigate(comment); });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && list.getSelectedValue() != null) service.navigate(list.getSelectedValue());
            }
        });
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "navigate");
        list.getActionMap().put("navigate", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { if (list.getSelectedValue() != null) service.navigate(list.getSelectedValue()); }
        });
        Runnable reload = () -> {
            int selected = list.getSelectedIndex();
            model.clear();
            service.comments().forEach(model::addElement);
            if (!model.isEmpty()) list.setSelectedIndex(Math.clamp(selected, 0, model.size() - 1));
            copy.setEnabled(!model.isEmpty());
        };
        var buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(copy); buttons.add(go); buttons.add(edit); buttons.add(delete);
        var split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JBScrollPane(list), new JBScrollPane(details));
        split.setResizeWeight(0.55);
        var panel = new JPanel(new BorderLayout());
        panel.add(buttons, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        var content = ContentFactory.getInstance().createContent(panel, "", false);
        content.setPreferredFocusableComponent(list);
        var lifetime = com.intellij.openapi.util.Disposer.newDisposable("AI Comments tool window");
        content.setDisposer(lifetime);
        project.getMessageBus().connect(lifetime).subscribe(CommentsService.CHANGED, reload);
        toolWindow.getContentManager().addContent(content);
        reload.run();
        service.refreshEditors();
    }
}
