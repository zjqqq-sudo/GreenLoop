package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ItemEvent;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

import com.greenloop.model.Review;
import com.greenloop.util.Result;

/** 评价弹窗：1-5 星 + 文字评价，提交后信用分即时变化。 */
public class ReviewDialog extends PopupDialog {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final long requestId;
    private final JComboBox<Integer> scoreBox = new JComboBox<>(new Integer[]{5, 4, 3, 2, 1});
    private final JLabel deltaLabel = Theme.muted(" ");
    private final JTextArea contentArea = UiUtil.textArea(4);
    private boolean submitted;

    public ReviewDialog(Window owner, AppContext context, long requestId, String counterpartName) {
        super(owner, "评价本次流转", 500, 400);
        this.context = context;
        this.requestId = requestId;

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setOpaque(false);
        root.setBorder(new EmptyBorder(2, 20, 16, 20));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel subtitle = Theme.muted("评价对象：" + counterpartName + "　·　按星级计入对方信用分，提交后不可修改");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        head.add(subtitle);

        JPanel card = Theme.card(new BorderLayout(0, 14));
        JPanel scorePanel = new JPanel(new BorderLayout(0, 6));
        scorePanel.setOpaque(false);
        scorePanel.add(Theme.muted("评分"), BorderLayout.NORTH);
        JPanel scoreLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        scoreLine.setOpaque(false);
        scoreBox.setPreferredSize(new Dimension(120, 34));
        scoreBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected,
                                                                   boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(value + " 星");
                return this;
            }
        });
        scoreLine.add(scoreBox);
        scoreLine.add(deltaLabel);
        scorePanel.add(scoreLine, BorderLayout.CENTER);
        JLabel creditHint = Theme.muted("星级对应信用分：5★ +4　4★ +2　3★ 0　2★ -2　1★ -4");
        creditHint.setBorder(new EmptyBorder(2, 0, 0, 0));
        scorePanel.add(creditHint, BorderLayout.SOUTH);
        refreshDelta();
        scoreBox.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                refreshDelta();
            }
        });

        JPanel contentPanel = new JPanel(new BorderLayout(0, 6));
        contentPanel.setOpaque(false);
        contentPanel.add(Theme.muted("评价内容（不超过 200 字，可留空）"), BorderLayout.NORTH);
        JScrollPane scroll = UiUtil.scroll(contentArea);
        scroll.setPreferredSize(new Dimension(0, 108));
        contentPanel.add(scroll, BorderLayout.CENTER);

        JPanel body = new JPanel(new GridLayout(0, 1, 0, 16));
        body.setOpaque(false);
        body.add(scorePanel);
        body.add(contentPanel);
        card.add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JButton cancel = Theme.ghost("取消");
        cancel.addActionListener(e -> closeSmooth());
        JButton submit = Theme.primary("提交评价");
        submit.addActionListener(e -> submit());
        footer.add(cancel, BorderLayout.WEST);
        footer.add(submit, BorderLayout.EAST);

        root.add(head, BorderLayout.NORTH);
        root.add(card, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        content().add(root, BorderLayout.CENTER);
        getRootPane().setDefaultButton(submit);
    }

    private void refreshDelta() {
        int score = (Integer) scoreBox.getSelectedItem();
        int delta = Review.creditDelta(score);
        String text = delta == 0 ? "信用分不变" : (delta > 0 ? "信用分 +" + delta : "信用分 " + delta);
        deltaLabel.setText("本次：" + text);
        deltaLabel.setForeground(delta >= 0 ? Theme.SUCCESS : Theme.DANGER);
    }

    private void submit() {
        int score = (Integer) scoreBox.getSelectedItem();
        try {
            Result<Long> result = context.reviews().submit(requestId, context.userId(), score,
                    contentArea.getText());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            context.reloadCurrentUser();
            submitted = true;
            UiUtil.info(this, "评价已提交，感谢你的反馈");
            dispose();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    public boolean isSubmitted() {
        return submitted;
    }
}
