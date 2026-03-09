package com.manageengine.adssp.server.reports.dataprovider;

import java.util.Map;
import net.sf.jasperreports.engine.JRDataSource;

public interface ReportDataProviderInterface {
   JRDataSource getJRDataSource();

   Map getReportParams();

   Object getList();

   String getDesignFileName();

   String[] getReportFormats();

   boolean isDataAvailable();

   void setURLBase(String var1);
}
