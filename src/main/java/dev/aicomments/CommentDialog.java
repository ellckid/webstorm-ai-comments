package dev.aicomments;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.components.JBScrollPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.text.DefaultEditorKit;

final class CommentDialog extends DialogWrapper {
    static final int DELETE_EXIT_CODE = 2;
    private final JBTextArea input = new JBTextArea(7, 60);
    private final String location;
    private final boolean editable;

    CommentDialog(Project project, String location, String initialText) {
        this(project, location, initialText, false);
    }

    CommentDialog(Project project, String location, String initialText, boolean editable) {
        super(project);
        this.location = location;
        this.editable = editable;
        input.setText(initialText);
        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        input.getAccessibleContext().setAccessibleName("AI comment");
        input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "save-comment");
        input.getActionMap().put("save-comment", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { doOKAction(); }
        });
        input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK), DefaultEditorKit.insertBreakAction);
        setTitle(editable ? "Edit AI Comment" : "AI Comment");
        setOKButtonText("Save Comment");
        init();
    }

    @Override protected JComponent createCenterPanel() {
        var panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel(location), BorderLayout.NORTH);
        panel.add(new JBScrollPane(input), BorderLayout.CENTER);
        panel.add(new JLabel("Enter: save · Shift+Enter: new line · Esc: cancel"), BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(560, 190));
        return panel;
    }

    @Override public JComponent getPreferredFocusedComponent() { return input; }

    @Override protected Action[] createActions() {
        if (!editable) return super.createActions();
        var delete = new AbstractAction("Delete Comment") {
            @Override public void actionPerformed(ActionEvent event) { close(DELETE_EXIT_CODE); }
        };
        return new Action[] {getOKAction(), delete, getCancelAction()};
    }

    @Override protected void doOKAction() {
        if (!input.getText().isBlank()) super.doOKAction();
    }

    String text() { return input.getText().strip(); }
}
