package gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

public class LineChart extends JPanel {
    private static final Color[] PALETTE = {BarChart.ORANGE, BarChart.CYAN, BarChart.PURPLE, BarChart.GREEN, BarChart.BLUE, BarChart.RED};
    private static final Color TEXT = new Color(45, 45, 55);
    private static final Color GRID = new Color(240, 225, 215);

    private String title = "";
    private List<String> xLabels = new ArrayList<>();
    private List<String> seriesNames = new ArrayList<>();
    private List<double[]> series = new ArrayList<>();
    private String format = "%,.0f";

    public LineChart() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(420, 300));
    }

    public void setData(String title, List<String> xLabels, List<String> seriesNames, List<double[]> series) {
        this.title = title;
        this.xLabels = xLabels;
        this.seriesNames = seriesNames;
        this.series = series;
        repaint();
    }

    public void setFormat(String format) {
        this.format = format;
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
        g2.setFont(base.deriveFont(12f));
        FontMetrics fm = g2.getFontMetrics();
        int top = 44;
        int x = 14;
        for (int i = 0; i < seriesNames.size(); i++) {
            g2.setColor(PALETTE[i % PALETTE.length]);
            g2.fillRoundRect(x, top - 10, 12, 12, 4, 4);
            g2.setColor(TEXT);
            g2.drawString(seriesNames.get(i), x + 17, top);
            x += 34 + fm.stringWidth(seriesNames.get(i));
        }
        top += 14;
        int n = xLabels.size();
        if (n == 0 || series.isEmpty()) {
            g2.setColor(Color.GRAY);
            g2.drawString("No data to show", 14, top + 20);
            g2.dispose();
            return;
        }
        double max = 0;
        double min = 0;
        for (double[] values : series) {
            for (double v : values) {
                if (!Double.isNaN(v)) {
                    max = Math.max(max, v);
                    min = Math.min(min, v);
                }
            }
        }
        if (max - min < 5) {
            max = min + 5;
        }
        int left = 16 + fm.stringWidth(String.format(format, max)) + 8;
        int right = width - 20;
        int bottom = height - 34;
        int plotWidth = Math.max(10, right - left);
        int plotHeight = Math.max(10, bottom - top);
        for (int i = 0; i <= 5; i++) {
            int gy = bottom - plotHeight * i / 5;
            g2.setColor(GRID);
            g2.drawLine(left, gy, right, gy);
            g2.setColor(TEXT);
            String text = String.format(format, min + (max - min) * i / 5);
            g2.drawString(text, left - 8 - fm.stringWidth(text), gy + fm.getAscent() / 2 - 2);
        }
        int step = Math.max(1, (int) Math.ceil(n * 60.0 / plotWidth));
        for (int i = 0; i < n; i += step) {
            int px = xFor(i, n, left, plotWidth);
            g2.setColor(TEXT);
            String label = xLabels.get(i);
            g2.drawString(label, px - fm.stringWidth(label) / 2, bottom + 18);
        }
        for (int s = 0; s < series.size(); s++) {
            double[] values = series.get(s);
            Color color = PALETTE[s % PALETTE.length];
            Path2D path = new Path2D.Double();
            boolean drawing = false;
            for (int i = 0; i < values.length && i < n; i++) {
                if (Double.isNaN(values[i])) {
                    drawing = false;
                    continue;
                }
                double py = bottom - (values[i] - min) / (max - min) * plotHeight;
                double px = xFor(i, n, left, plotWidth);
                if (!drawing) {
                    path.moveTo(px, py);
                    drawing = true;
                } else {
                    path.lineTo(px, py);
                }
            }
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
            if (n <= 40) {
                for (int i = 0; i < values.length && i < n; i++) {
                    if (Double.isNaN(values[i])) {
                        continue;
                    }
                    int py = (int) Math.round(bottom - (values[i] - min) / (max - min) * plotHeight);
                    int px = xFor(i, n, left, plotWidth);
                    g2.setColor(Color.WHITE);
                    g2.fillOval(px - 4, py - 4, 8, 8);
                    g2.setColor(color);
                    g2.drawOval(px - 4, py - 4, 8, 8);
                }
            }
        }
        g2.dispose();
    }

    private int xFor(int index, int count, int left, int plotWidth) {
        if (count == 1) {
            return left + plotWidth / 2;
        }
        return left + (int) Math.round(index * plotWidth / (double) (count - 1));
    }
}
