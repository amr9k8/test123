package com.adventnet.sym.adsm.common.webclient.graphs;

import org.jfree.chart.labels.CategoryToolTipGenerator;
import org.jfree.chart.labels.PieToolTipGenerator;
import org.jfree.data.category.CategoryDataset;
import org.jfree.data.general.PieDataset;

public class ToolTipGenerator implements CategoryToolTipGenerator, PieToolTipGenerator {
   public String generateToolTip(CategoryDataset dataSet, int series, int category) {
      String paramName = (String)dataSet.getRowKey(series);
      return paramName + " = " + dataSet.getValue(series, category).intValue();
   }

   public String generateToolTip(PieDataset dataSet, Comparable section) {
      String paramName = section.toString();
      return paramName + " = " + dataSet.getValue(section).intValue();
   }
}
