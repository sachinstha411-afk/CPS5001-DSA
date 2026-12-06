package gui;

import model.RankEntry;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class Gui {
    public static final Color HEADER = new Color(190, 55, 30);
    public static final Color BACKGROUND = new Color(253, 243, 236);
    public static final Color BORDER = new Color(240, 205, 185);
    public static final Color MUTED = new Color(120, 85, 70);

    public static void applyTheme() {
        UIManager.put("nimbusBase", new Color(170, 60, 25));
        UIManager.put("nimbusSelectionBackground", new Color(225, 95, 35));
        UIManager.put("nimbusFocus", new Color(0, 172, 200));
        UIManager.put("control", BACKGROUND);
    }

    public static JPanel page() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(BACKGROUND);
        panel.setBorder(new EmptyBorder(12, 12, 12, 12));
        return panel;
    }

    public static JPanel flow() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        panel.setOpaque(false);
        return panel;
    }

    public static JPanel grid(int rows, int columns) {
        JPanel panel = new JPanel(new GridLayout(rows, columns, 12, 12));
        panel.setOpaque(false);
        return panel;
    }

    public static JPanel whitePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Color.WHITE);
        return panel;
    }

    public static JComponent card(JComponent content) {
        JPanel wrapper = whitePanel();
        wrapper.setBorder(BorderFactory.createLineBorder(BORDER));
        wrapper.add(content, BorderLayout.CENTER);
        return wrapper;
    }

    public static JLabel text(String html) {
        JLabel label = new JLabel("<html>" + html + "</html>");
        label.setForeground(MUTED);
        return label;
    }

    public static JPanel analysisPage(String description, JComponent left, JComponent right) {
        JPanel panel = page();
        panel.add(text(description), BorderLayout.NORTH);
        JPanel charts = grid(1, 2);
        charts.add(card(left));
        charts.add(card(right));
        panel.add(charts, BorderLayout.CENTER);
        return panel;
    }

    public static JPanel section(String title, JComponent... parts) {
        JPanel inputs = flow();
        JPanel buttons = flow();
        for (JComponent part : parts) {
            if (part instanceof JButton) {
                buttons.add(part);
            } else {
                inputs.add(part);
            }
        }
        JPanel panel = whitePanel();
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title), new EmptyBorder(0, 4, 2, 4)));
        if (inputs.getComponentCount() > 0) {
            panel.add(inputs, BorderLayout.NORTH);
        }
        panel.add(buttons, BorderLayout.CENTER);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
        return panel;
    }

    public static JPanel form(String[] labels, JComponent... fields) {
        JPanel panel = new JPanel(new GridLayout(labels.length, 2, 8, 6));
        for (int i = 0; i < labels.length; i++) {
            panel.add(new JLabel(labels[i]));
            panel.add(fields[i]);
        }
        return panel;
    }

    public static boolean confirm(Component parent, JPanel form, String title) {
        return JOptionPane.showConfirmDialog(parent, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setBorder(new EmptyBorder(0, 2, 0, 6));
        return label;
    }

    public static JButton button(String text, ActionListener action) {
        JButton button = new JButton(text);
        button.addActionListener(action);
        return button;
    }

    public static JComboBox<String> combo(List<String> items) {
        return new JComboBox<>(items.toArray(new String[0]));
    }

    public static JTable table(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(24);
        table.setDefaultEditor(Object.class, null);
        return table;
    }

    public static String code(JTextField field) {
        return field.getText().trim().toUpperCase();
    }

    public static List<String> list(String... values) {
        List<String> result = new ArrayList<>();
        for (String v : values) {
            result.add(v);
        }
        return result;
    }

    public static List<double[]> series(double[]... values) {
        List<double[]> result = new ArrayList<>();
        for (double[] v : values) {
            result.add(v);
        }
        return result;
    }

    public static double[] toArray(List<Double> values) {
        double[] result = new double[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    public static List<RankEntry> top(List<RankEntry> entries, int count) {
        return new ArrayList<>(entries.subList(0, Math.min(count, entries.size())));
    }
}
