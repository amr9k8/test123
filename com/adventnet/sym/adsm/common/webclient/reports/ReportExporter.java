package com.adventnet.sym.adsm.common.webclient.reports;

import java.util.Hashtable;

public class ReportExporter {
   public static ReportDataProvider getReportDataProvider(String reportId, Hashtable props) {
      ReportBaseClass reportProvider = null;
      Object var3;
      if (reportId.equals("104") || reportId.equals("105") || reportId.equals("107") || reportId.equals("115")) {
         var3 = new EnrollReportDataProvider(reportId, props);
      } else if (reportId.equals("110")) {
         var3 = new NotifyAuditReportDataProvider(reportId, props);
      } else {
         var3 = new AuditReportDataProvider(reportId, props);
      }

      return (ReportDataProvider)var3;
   }
}
