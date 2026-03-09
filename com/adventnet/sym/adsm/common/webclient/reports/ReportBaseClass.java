package com.adventnet.sym.adsm.common.webclient.reports;

import net.sf.jasperreports.engine.JRDataSource;

public abstract class ReportBaseClass implements ReportDataProvider, JRDataSource {
   boolean dataAvailable = false;
   private String urlbase = null;

   @Override
   public void setURLBase(String str) {
      this.urlbase = str;
   }

   @Override
   public String[] getReportFormats() {
      return new String[]{"csv", "pdf", "xls", "html", "csvde"};
   }

   @Override
   public boolean isDataAvailable() {
      return this.dataAvailable;
   }
}
