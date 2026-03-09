package com.adventnet.sym.adsm.common.webclient.graphs;

import java.awt.Color;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot3D;
import org.jfree.chart.renderer.category.BarRenderer3D;

public class GraphCustomization {
   public static void customizePieCharts(JFreeChart chart) {
      chart.setBackgroundPaint(new Color(255, 255, 255));
      PiePlot3D plot = (PiePlot3D)chart.getPlot();
      plot.setOutlinePaint(Color.WHITE);
      plot.setSectionOutlinePaint(Color.white);
      plot.setDepthFactor(0.25);
      plot.setStartAngle(271.0);
      plot.setSectionPaint(0, new Color(127, 200, 7));
      plot.setSectionPaint(1, new Color(208, 101, 30));
      plot.setSectionPaint(2, new Color(0, 172, 240));
      plot.setSectionPaint(3, new Color(218, 56, 151));
      plot.setSectionPaint(4, new Color(147, 94, 255));
      plot.setSectionPaint(5, new Color(51, 147, 216));
      plot.setSectionPaint(6, new Color(255, 0, 0));
      plot.setSectionPaint(7, new Color(251, 148, 11));
      plot.setSectionPaint(8, new Color(0, 255, 255));
      plot.setSectionPaint(9, new Color(0, 0, 0));
   }

   public static void customizeBarCharts(JFreeChart chart) {
      chart.setBackgroundPaint(new Color(255, 255, 255));
      CategoryPlot plot = (CategoryPlot)chart.getPlot();
      BarRenderer3D renderer = (BarRenderer3D)plot.getRenderer();
      renderer.setItemMargin(-1.5);
      renderer.setSeriesPaint(0, new Color(127, 200, 7));
      renderer.setSeriesPaint(1, new Color(208, 101, 30));
      renderer.setSeriesPaint(2, new Color(0, 172, 240));
      renderer.setSeriesPaint(3, new Color(218, 56, 151));
      renderer.setSeriesPaint(4, new Color(147, 94, 255));
      renderer.setSeriesPaint(5, new Color(51, 147, 216));
      renderer.setSeriesPaint(7, new Color(255, 0, 0));
      renderer.setSeriesPaint(6, new Color(251, 148, 11));
      renderer.setSeriesPaint(8, new Color(0, 255, 255));
      renderer.setSeriesPaint(9, new Color(0, 0, 0));
      CategoryAxis domainAxis = plot.getDomainAxis();
      domainAxis.setVisible(false);
   }
}
