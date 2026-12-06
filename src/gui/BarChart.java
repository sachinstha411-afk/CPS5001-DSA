package gui;

import model.RankEntry;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

public class BarChart extends JPanel {
    public static final Color BLUE = new Color(40, 100, 230);
    public static final Color CYAN = new Color(0, 172, 200);
    public static final Color ORANGE = new Color(245, 130, 20);
    public static final Color GREEN = new Color(40, 170, 90);
    public static final Color RED = new Color(215, 50, 45);
    public static final Color PURPLE = new Color(140, 70, 190);
    private static final Color[] PALETTE = {ORANGE, CYAN, PURPLE, GREEN, BLUE, RED};
    private static final Color TEXT = new Color(45, 45, 55);
    private static final Color GRID = new Color(240, 225, 215);

    private String title = "";
    private List<String> labels = new ArrayList<>();
    private List<String> seriesNames = new ArrayList<>();
    private List<double[]> series = new ArrayList<>();
    private String format = "%,.0f";
    private Color singleColor = ORANGE;

    public BarChart() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(420, 320));
    }

    public BarChart(Color color, String format) {
        this();
        this.singleColor = color;
        this.format = format;
    }

    public void setData(String title, List<String> labels, double[] values) {
        List<double[]> one = new ArrayList<>();
        one.add(values);
        setData(title, labels, new ArrayList<>(), one);
    }

    public void setData(String title, List<String> labels, List<String> seriesNames, List<double[]> series) {
        this.title = title;
        this.labels = labels;
        this.seriesNames = seriesNames;
        this.series = series;
        repaint();
    }

    public void setData(String title, List<RankEntry> entries) {
        List<String> names = new ArrayList<>();
        double[] values = new double[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            names.add(entries.get(i).getKey());
            values[i] = entries.get(i).getValue();
        }
        setData(title, names, values);
    }

    public void setFormat(String format) {
        this.format = format;
        repaint();
    }

    public void setColor(Color color) {
        this.singleColor = color;
        repaint();
    }

    private Color colorFor(int index) {
        return series.size() == 1 ? singleColor : PALETTE[index % PALETTE.length];
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int width = getWidth();
        int height = getHeight();
        Font base = getFont();
        g2.setFont(base.deriveFont(Font.BOLD, 14f));
        g2.setColor(TEXT);
        g2.drawString(title, 14, 24);
        int top = 40;
        g2.setFont(base.deriveFont(12f));
        FontMetrics fm = g2.getFontMetrics();
        if (seriesNames.size() > 1) {
            int x = 14;
            for (int i = 0; i < seriesNames.size(); i++) {
                g2.setColor(colorFor(i));
                g2.fillRoundRect(x, top - 10, 12, 12, 4, 4);
                g2.setColor(TEXT);
                g2.drawString(seriesNames.get(i), x + 17, top);
                x += 34 + fm.stringWidth(seriesNames.get(i));
            }
            top += 16;
        }
        if (labels.isEmpty() || series.isEmpty()) {
            g2.setColor(Color.GRAY);
            g2.drawString("No data to show", 14, top + 20);
            g2.dispose();
            return;
        }
        int labelWidth = 0;
        for (String label : labels) {
            labelWidth = Math.max(labelWidth, fm.stringWidth(label));
        }
        int left = 14 + labelWidth + 10;
        int right = width - 20 - fm.stringWidth(String.format(format, maxValue()));
        int bottom = height - 14;
        int plotWidth = Math.max(10, right - left);
        double max = Math.max(0, maxValue());
        double min = Math.min(0, minValue());
        double range = max - min == 0 ? 1 : max - min;
        int zeroX = left + (int) Math.round(-min / range * plotWidth);
        for (int i = 0; i <= 4; i++) {
            int gx = left + plotWidth * i / 4;
            g2.setColor(GRID);
            g2.drawLine(gx, top, gx, bottom);
        }
        double rowHeight = (bottom - top) / (double) labels.size();
        double barHeight = Math.min(26, rowHeight * 0.78 / series.size());
        for (int r = 0; r < labels.size(); r++) {
            double rowTop = top + r * rowHeight;
            double groupHeight = barHeight * series.size();
            double y0 = rowTop + (rowHeight - groupHeight) / 2;
            g2.setColor(TEXT);
            String label = labels.get(r);
            if (rowHeight >= 9) {
                g2.drawString(label, left - 10 - fm.stringWidth(label), (int) (rowTop + rowHeight / 2 + fm.getAscent() / 2.0 - 2));
            }
            for (int s = 0; s < series.size(); s++) {
                double value = series.get(s)[r];
                int x1 = left + (int) Math.round((value - min) / range * plotWidth);
                int bx = Math.min(zeroX, x1);
                int bw = Math.max(2, Math.abs(x1 - zeroX));
                g2.setColor(colorFor(s));
                g2.fill(new RoundRectangle2D.Double(bx, y0 + s * barHeight, bw, Math.max(2, barHeight - 2), 6, 6));
                if (barHeight >= 10) {
                    g2.setColor(TEXT);
                    g2.drawString(String.format(format, value), Math.max(x1, zeroX) + 5,
                            (int) (y0 + s * barHeight + barHeight / 2 + fm.getAscent() / 2.0 - 2));
                }
            }
        }
        g2.setColor(new Color(150, 150, 160));
        g2.drawLine(zeroX, top, zeroX, bottom);
        g2.dispose();
    }

    private double maxValue() {
        double max = 0;
        for (double[] values : series) {
            for (double v : values) {
                max = Math.max(max, v);
            }
        }
        return max;
    }

    private double minValue() {
        double min = 0;
        for (double[] values : series) {
            for (double v : values) {
                min = Math.min(min, v);
            }
        }
        return min;
    }
}
