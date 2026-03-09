package com.adventnet.sym.adsm.common.webclient.reports;

import java.util.Map;
import net.sf.jasperreports.engine.JRDataSource;

public interface ReportDataProvider {
   JRDataSource getJRDataSource();

   Map getReportParams();

   String getDesignFileName();

   String[] getReportFormats();

   boolean isDataAvailable();

   void setURLBase(String var1);
}
