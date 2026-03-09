package com.zoho.waf.agent.tip;

import java.util.ArrayList;
import java.util.List;

public class IndicatorDetails {
   int confidenceScore;
   List<IndicatorCategory> indicatorCategories;
   private final String reportingSource;
   public static final IndicatorDetails EMPTY_INDICATOR_DETAILS = new IndicatorDetails();
   public static final IndicatorDetails CS_INDICATOR_DETAILS = new IndicatorDetails(90, IndicatorCategory.MALICIOUS, "CROWD_STRIKE");

   public IndicatorDetails(List<Byte> bytes) {
      this.setIndicatorCategories(bytes.get(0));
      this.setConfidenceScore(bytes.get(1));
      this.reportingSource = "TIP";
   }

   public IndicatorDetails(int confidenceScore, IndicatorCategory category, String reportingSource) {
      this.setIndicatorCategories(category);
      this.setConfidenceScore((byte)confidenceScore);
      this.reportingSource = reportingSource;
   }

   private IndicatorDetails() {
      this.confidenceScore = -1;
      this.indicatorCategories = null;
      this.reportingSource = null;
   }

   public void setConfidenceScore(byte confidenceScore) {
      this.confidenceScore = confidenceScore;
   }

   public void setIndicatorCategories(IndicatorCategory category) {
      this.indicatorCategories = new ArrayList<>();
      this.indicatorCategories.add(category);
   }

   private void setIndicatorCategories(byte type) {
      this.indicatorCategories = new ArrayList<>();

      for (int bit = 0; bit < 8; bit++) {
         if ((type & 1 << bit) != 0) {
            this.indicatorCategories.add(IndicatorCategory.getIndicatorCategory(bit));
         }
      }
   }

   public String getReportingSource() {
      return this.reportingSource;
   }

   public int getConfidenceScore() {
      return this.confidenceScore;
   }

   public List<IndicatorCategory> getIndicatorCategories() {
      return this.indicatorCategories;
   }
}
