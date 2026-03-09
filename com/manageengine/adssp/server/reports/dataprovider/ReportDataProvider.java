package com.manageengine.adssp.server.reports.dataprovider;

import net.sf.jasperreports.engine.JRDataSource;

public abstract class ReportDataProvider implements ReportDataProviderInterface, JRDataSource {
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
   public Object getList() {
      return null;
   }

   @Override
   public boolean isDataAvailable() {
      return this.dataAvailable;
   }
}
