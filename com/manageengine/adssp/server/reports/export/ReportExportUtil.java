package com.manageengine.adssp.server.reports.export;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportTaskInterface;
import com.manageengine.adssp.server.reports.dataprovider.ReportDataProviderInterface;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.io.File;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRElement;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignElement;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.xml.JRXmlLoader;
import org.json.JSONObject;

public class ReportExportUtil {
   private static final Logger REPORT_LOGGER = Logger.getLogger(ReportExportUtil.class.getName());
   public static String tableKey = "OBJECT_GUID";
   public static final String TITLE = "TITLE";

   public static JSONObject getExportSettings(String reportType, Integer reportId) {
      JSONObject exportSettings = new JSONObject();

      try {
         Column col = Column.getColumn("SSPReportExportSettings", "REPORT_ID");
         Criteria criteria = new Criteria(col, new Long(reportId.intValue()), 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPReportExportSettings", criteria);
         Row r = obj.getFirstRow("SSPReportExportSettings");
         String logoPath = "images/ssp-logo-b@2x.png";
         if (r.get("LOGO_PATH") != null) {
            logoPath = (String)r.get("LOGO_PATH");
         } else {
            DataObject systemUtilityObj = CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
            if (!systemUtilityObj.isEmpty()) {
               Row utilRow = systemUtilityObj.getFirstRow("SystemUtility");
               if (utilRow.get("LOGO_PATH") != null) {
                  logoPath = (String)utilRow.get("LOGO_PATH");
               }
            }
         }

         if (reportType.equalsIgnoreCase("pdf")) {
            exportSettings.put(
               "EXS_LOGO_PATH",
               "http://localhost:" + Integer.toString(SDInstallUtil.getWebServerPort(null)) + SDInstallUtil.getContextPathName(null) + "/" + logoPath
            );
         } else {
            if (reportType.equalsIgnoreCase("html")) {
               logoPath = SDInstallUtil.getContextPathName(null) + "/" + logoPath;
            }

            if (!logoPath.startsWith("/")) {
               logoPath = "/".concat(logoPath);
            }

            exportSettings.put("EXS_LOGO_PATH", logoPath);
         }

         exportSettings.put("EXS_LOGO_IN_ALL_HEADER", (String)r.get("LOGO_IN_ALL_HEADER"));
         String description = (String)r.get("DESCRIPTION");
         exportSettings.put("EXS_DESCRIPTION", description);
      } catch (Exception var10) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getExportSettings", (Throwable)var10);
      }

      return exportSettings;
   }

   public static void setExportSettings(JSONObject exportSettings) {
      try {
         Column col = Column.getColumn("SSPReportExportSettings", "REPORT_ID");
         Criteria criteria = new Criteria(col, new Long(exportSettings.getInt("REPORT_ID")), 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPReportExportSettings", criteria);
         Row r = obj.getFirstRow("SSPReportExportSettings");
         String[] attributes = new String[]{"LOGO_PATH", "DESCRIPTION", "LOGO_IN_ALL_HEADER"};

         for (String attribute : attributes) {
            String value = exportSettings.optString("EXS_" + attribute);
            if (value != null && !value.equals("")) {
               r.set(attribute, value);
            }
         }

         obj.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(obj);
      } catch (Exception var11) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in setExportSettings", (Throwable)var11);
      }
   }

   public static Boolean exportReport(
      int reportId, Long loginId, Long generationId, ReportTaskInterface listenerRT, Long schedule_id, JSONObject props, Hashtable deliveryStatus
   ) {
      String tile = "printPage";
      Boolean isExportDone = true;

      try {
         String domainName = props.optString("DOMAIN_NAME", null);
         Map inputParams = new HashMap();
         AbstractListener listener = (AbstractListener)listenerRT;
         Row row = ReportHandler.getGeneratedReportDetails(generationId, loginId);
         JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         SimpleDateFormat simpleDateFormat = (SimpleDateFormat)dateFormatMap.get("simpleDateFormat");
         String scheduleTime = simpleDateFormat.format(new Date((Long)row.get("CREATION_TIME")));
         inputParams.put("date", scheduleTime);
         inputParams.put("desc", (String)row.get("DESCRIPTION"));
         ArrayList attributelist = null;
         attributelist = ReportAttributeHandler.getInstance().getViewColumn(reportId);

         for (int i = 0; i < attributelist.size(); i++) {
            if (((String)((Properties)attributelist.get(i)).get("ATTRIB_COLUMN_NAME")).equals("LOGON_HOURS")) {
               attributelist.remove(i);
            }
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(Locale.ENGLISH);
         DataObject obj = ReportHandler.getReportDetails(reportId);
         Row r = obj.getFirstRow("ADSMReports");
         String reportFileName = (String)r.get("REPORT_FILE_NAME");
         String reportName = rb.getString((String)r.get("REPORT_NAME")) + "_" + domainName;
         String productHome = System.getProperty("product.home");
         if (productHome == null) {
            productHome = System.getProperty("server.home");
         }

         String basepath = productHome
            + File.separator
            + "bin"
            + File.separator
            + ".."
            + File.separator
            + "webapps"
            + File.separator
            + "adssp"
            + File.separator;
         reportFileName = basepath + "resources" + File.separator + "jasperreports" + File.separator + "jrxml" + File.separator + reportFileName;
         isExportDone = exportReport(reportFileName, attributelist, inputParams, "true", reportName, schedule_id, listener, reportId, props, deliveryStatus);
      } catch (Exception var24) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var24);
      }

      return isExportDone;
   }

   public static Boolean exportReport(
      String reportFileName,
      ArrayList attributelist,
      Map inputParams,
      String reportList,
      String reportName,
      Long schedule_id,
      AbstractListener listener,
      Integer reportId,
      JSONObject props,
      Hashtable deliveryStatus
   ) {
      new JSONObject();
      Boolean isExportDone = true;

      try {
         String fileFormat = props.optString("FILE_FORMAT", null);
         String dir = props.optString("DIRECTORY_PATH", null);
         if (fileFormat == null) {
            fileFormat = "pdf";
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         if (reportId != null && reportId != 0) {
            JSONObject exportSettings = getExportSettings(fileFormat, reportId);
            inputParams.put("EXS_LOGO_PATH", exportSettings.get("EXS_LOGO_PATH"));
            inputParams.put("EXS_LOGO_IN_ALL_HEADER", exportSettings.get("EXS_LOGO_IN_ALL_HEADER"));
            inputParams.put("EXS_DESCRIPTION", exportSettings.optString("EXS_DESCRIPTION", null));
            String exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
            inputParams.put("EXS_DESCRIPTION", exsDescription);
            inputParams.put("domainNameHeader", rb.getString("adssp.common.text.domain_name"));
            inputParams.put("domainName", props.optString("DOMAIN_NAME", "-"));
            if (rb.getString(exsDescription) != null) {
               if (reportId == 2) {
                  String STEPDays = "7";
                  String STEPDomain = "";
                  if (props.has("DOMAIN_NAME")) {
                     STEPDomain = (String)props.get("DOMAIN_NAME");
                  }

                  if (props.has("inputParams")) {
                     JSONObject scheduledParams = props.getJSONObject("inputParams");
                     STEPDays = scheduledParams.has("PWD_EXPIRY_DAYS")
                        ? (String)scheduledParams.get("PWD_EXPIRY_DAYS")
                        : scheduledParams.get("noOfDays").toString();
                     if (deliveryStatus.containsKey("MINUS_ONE")) {
                        STEPDays = String.valueOf(Long.parseLong(STEPDays) - 1L);
                     }
                  }

                  exsDescription = MessageFormat.format(rb.getString(exsDescription), STEPDays, STEPDomain);
                  if (exsDescription.indexOf("%days%") != -1) {
                     exsDescription = exsDescription.replace("%days%", STEPDays);
                  }

                  if (exsDescription.indexOf("%domainName%") != -1) {
                     exsDescription = exsDescription.replace("%domainName%", STEPDomain);
                  }

                  inputParams.put("EXS_DESCRIPTION", exsDescription);
               } else {
                  inputParams.put("EXS_DESCRIPTION", rb.getString(exsDescription));
               }
            }
         }

         inputParams.put("reportType", fileFormat);
         Locale locale = ResourceBundleMgr.getInstance().getServerLocale();
         String userLang = locale.getLanguage();
         inputParams.put("reportLan", userLang);
         Integer attributeId = listener.getDefaultSortingProp(attributelist, "SAM_ACCOUNT_NAME");
         Properties attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
         Hashtable multipleValuesSids = new Hashtable();
         new ArrayList();
         Criteria crit = null;
         ArrayList list = listener.getRows(attributelist, attributeProp, true, -1, -1, multipleValuesSids, crit, props);
         if (list.size() > 0) {
            if ((reportId == 2 || reportId == 3 || reportId == 4 || reportId == 5) && schedule_id != 0L && !deliveryStatus.isEmpty()) {
               int notifyVia = Integer.parseInt(props.get("NOTIFY_VIA").toString());
               fillSTEProps(attributelist, list, deliveryStatus, rb, notifyVia);
            }

            ReportHandler.getMultipleValues(attributelist, multipleValuesSids, tableKey);
            ReportHandler.getCustomizedMultipleValues(multipleValuesSids);
            ReportJRDataSource dataSource = new ReportJRDataSource(list, multipleValuesSids);
            JasperDesign jasperDesign = JRXmlLoader.load(reportFileName);
            reportFileName = reportName;
            if (reportName != null) {
               String reportFileName1 = reportName;
               Vector v = new Vector();
               String str1 = new String();

               for (int i = 0; i < reportFileName1.length(); i++) {
                  char c = '/';
                  if (reportFileName1.charAt(i) == c) {
                     v.add(str1);
                     str1 = new String();
                  } else {
                     str1 = str1 + reportFileName1.charAt(i);
                  }
               }

               v.add(str1);
               String newreportFileName = "";

               for (int j = 0; j < v.size(); j++) {
                  String name = (String)v.elementAt(j);
                  newreportFileName = newreportFileName + name;
               }

               reportFileName = newreportFileName;
            }

            if (fileFormat.toLowerCase().indexOf("xls") != -1 || fileFormat.toLowerCase().indexOf("csv") != -1) {
               JRDesignBand titleBand = (JRDesignBand)jasperDesign.getTitle();
               JRElement[] elements = titleBand.getElements();

               for (int ix = 0; ix < elements.length; ix++) {
                  titleBand.removeElement((JRDesignElement)elements[ix]);
               }

               titleBand.setHeight(0);
               JRDesignBand pageHeaderBand = (JRDesignBand)jasperDesign.getPageHeader();
               JRElement[] elements1 = pageHeaderBand.getElements();

               for (int ix = 0; ix < elements1.length; ix++) {
                  pageHeaderBand.removeElement((JRDesignElement)elements1[ix]);
               }

               pageHeaderBand.setHeight(0);
               JRDesignBand pageFooterBand = (JRDesignBand)jasperDesign.getPageFooter();
               JRElement[] elements2 = pageFooterBand.getElements();

               for (int ix = 0; ix < elements2.length; ix++) {
                  pageFooterBand.removeElement((JRDesignElement)elements2[ix]);
               }

               pageFooterBand.setHeight(0);
               inputParams.put("IS_IGNORE_PAGINATION", Boolean.TRUE);
            } else if (fileFormat.toLowerCase().indexOf("html") != -1 || fileFormat.toLowerCase().indexOf("pdf") != -1) {
               inputParams.put("IS_IGNORE_PAGINATION", Boolean.FALSE);
            }

            JRDesignBand headerBand = (JRDesignBand)jasperDesign.getColumnHeader();
            JRDesignBand detailBand = (JRDesignBand)jasperDesign.getDetail();
            Hashtable columnWidths = JRDesignUtil.calculateWidth(attributelist, list, multipleValuesSids, fileFormat, null);
            if (!columnWidths.isEmpty()) {
               JRDesignUtil.fillBand(columnWidths, jasperDesign, headerBand, detailBand, attributelist, fileFormat);
            } else {
               JRDesignUtil.fillNoDataBand(jasperDesign, detailBand, fileFormat);
            }

            JasperReport jasperReport = JasperCompileManager.compileReport(jasperDesign);
            JasperPrint print = null;

            try {
               if (reportList.equals("true")) {
                  inputParams.put("title", listener.getReportTitle());
               } else {
                  inputParams.put("title", " ");
               }

               inputParams.put("reportDesc", rb.getString("adssp.reports.common.text.description"));
               inputParams.put("reportGenTime", rb.getString("adssp.reports.common.text.generated_at"));
               if (!columnWidths.isEmpty()) {
                  print = JasperFillManager.fillReport(jasperReport, inputParams, dataSource);
               } else {
                  print = JasperFillManager.fillReport(jasperReport, inputParams);
               }
            } catch (Exception var32) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var32);
            }

            exportAs(fileFormat, print, reportFileName, schedule_id, dir);
         } else {
            isExportDone = false;
         }
      } catch (Exception var33) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var33);
         isExportDone = false;
      }

      return isExportDone;
   }

   public static Boolean exportSSPReports(JSONObject props) {
      Boolean isExportDone = false;

      try {
         Long schedule_id = (Long)props.get("SCHEDULE_ID");
         String fileFormat = props.optString("FILE_FORMAT");
         String reportId = (String)props.get("REPORT_ID");
         String domainName = props.optString("DOMAIN_NAME", null);
         String reportName = ReportHandler.getSSPReportName(reportId)
            + (domainName != null && !AuditMgmtUtil.USER_ATTEMPTS_IDS.contains(reportId) ? "_" + domainName : "");
         String dir = props.optString("DIRECTORY_PATH", "");
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         new JSONObject();
         String productHome = System.getProperty("product.home");
         new JasperPrint();
         if (reportName.contains("/")) {
            reportName = reportName.replace("/", "_");
         }

         if (productHome == null) {
            productHome = System.getProperty("server.home");
         }

         String basepath = productHome
            + File.separator
            + "bin"
            + File.separator
            + ".."
            + File.separator
            + "webapps"
            + File.separator
            + "adssp"
            + File.separator;
         ReportDataProviderInterface reportProvider = ReportExporter.getInstance().getReportDataProvider(reportId, props);
         if (reportProvider.isDataAvailable()) {
            if (dir.equalsIgnoreCase("")) {
               String dirName = (String)props.get("DIRECTORY_NAME");
               String filePath = (String)props.get("STORAGE_PATH");
               if (dirName == null) {
                  dirName = "";
               }

               dir = SchedulerHandler.makeDirectory(dirName, filePath);
               props.put("DIRECTORY_PATH", dir);
            }

            JRDataSource jrds = reportProvider.getJRDataSource();
            String designFileName = reportProvider.getDesignFileName();
            HashMap reportParams = (HashMap)reportProvider.getReportParams();
            if (fileFormat != null) {
               fileFormat = fileFormat.toLowerCase();
            }

            reportParams.put("reportType", fileFormat);
            reportParams.put("reportId", reportId);
            Locale locale = ResourceBundleMgr.getInstance().getServerLocale();
            String userLang = locale.getLanguage();
            reportParams.put("reportLan", userLang);
            if (reportId != null) {
               JSONObject exportSettings = getExportSettings(fileFormat, Integer.parseInt(reportId));
               reportParams.put("EXS_LOGO_PATH", exportSettings.get("EXS_LOGO_PATH"));
               reportParams.put("EXS_LOGO_IN_ALL_HEADER", exportSettings.get("EXS_LOGO_IN_ALL_HEADER"));
               String exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
               reportParams.put("EXS_DESCRIPTION", exsDescription);
               if (rb.getString(exsDescription) != null) {
                  reportParams.put("EXS_DESCRIPTION", rb.getString(exsDescription));
               }
            }

            if (fileFormat.toLowerCase().indexOf("xls") != -1 || fileFormat.toLowerCase().indexOf("csv") != -1) {
               reportParams.put("IS_IGNORE_PAGINATION", Boolean.TRUE);
            } else if (fileFormat.toLowerCase().indexOf("html") != -1 || fileFormat.toLowerCase().indexOf("pdf") != -1) {
               reportParams.put("IS_IGNORE_PAGINATION", Boolean.FALSE);
            }

            JasperPrint print;
            if (ReportHandler.isDynamicExportedReport(reportId)) {
               reportParams.put("BASE_PATH", basepath);
               reportParams.put("JESPA_FILE_NAME", designFileName);
               if (!StringUtil.isEmpty(domainName)) {
                  reportParams.put("domainNameHeader", rb.getString("adssp.common.text.domain_name"));
                  reportParams.put("domainName", domainName);
               }

               ArrayList list = (ArrayList)reportProvider.getList();
               print = ReportExporter.getInstance().getReportsPrintObject(reportId, fileFormat, reportParams, list);
            } else {
               print = ReportExporter.getInstance().getReport(basepath, designFileName, reportParams, jrds);
            }

            exportAs(fileFormat, print, reportName, schedule_id, dir);
            isExportDone = true;
         }
      } catch (Exception var20) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception occured while exporting", (Throwable)var20);
      }

      return isExportDone;
   }

   public static void exportAs(String fileFormat, JasperPrint print, String reportFileName, Long schedule_id, String dir) {
      try {
         if (fileFormat.toLowerCase().indexOf("pdf") != -1) {
            ReportExporter.getInstance().exportAsPdf(print, reportFileName, schedule_id, dir);
         } else if (fileFormat.toLowerCase().indexOf("html") != -1) {
            ReportExporter.getInstance().exportAsHTML(print, reportFileName, schedule_id, dir);
         } else if (fileFormat.toLowerCase().indexOf("xlsx") != -1) {
            ReportExporter.getInstance().exportAsXLSx(print, reportFileName, schedule_id, dir);
         } else if (fileFormat.toLowerCase().indexOf("xls") != -1) {
            ReportExporter.getInstance().exportAsXLS(print, reportFileName, schedule_id, dir);
         } else if (fileFormat.toLowerCase().indexOf("csv") != -1) {
            ReportExporter.getInstance().exportAsCSV(print, reportFileName, schedule_id, dir);
         } else {
            REPORT_LOGGER.log(Level.INFO, "Invalid Report Type");
         }
      } catch (Exception var6) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in exportAs", (Throwable)var6);
      }
   }

   public static void fillSTEProps(ArrayList attributelist, ArrayList results, Hashtable deliveryStatus, ADSSPResourceBundle rb, int notifyVia) {
      try {
         JSONObject notifyModesObj = SoonToExpireHandler.getInstance().getNotifyModesObj(notifyVia);
         boolean isHeaderAdded = false;

         for (int i = 0; i < results.size(); i++) {
            JSONObject p = (JSONObject)results.get(i);
            String objectId = (String)p.get("OBJECT_GUID");
            Iterator it = notifyModesObj.keys();

            while (it.hasNext()) {
               try {
                  String notifyId = (String)it.next();
                  JSONObject notifyObj = notifyModesObj.getJSONObject(notifyId);
                  String notifyType = notifyObj.optString("DESC", null);
                  int attribId = notifyObj.getInt("ATTRIB_ID");
                  if (notifyObj.getBoolean("SELECTED") && (!LicenseUtil.isFreeToolModule() || !notifyId.equals("4"))) {
                     if (!isHeaderAdded) {
                        Properties prop = new Properties();
                        prop.put("ATTRIB_ID", attribId);
                        prop.put("ATTRIB_DISP_NAME", rb.getString(notifyObj.optString("EXPORT_COLUMN", null)));
                        prop.put("ATTRIB_LDAP_NAME", "deliveryStatus" + notifyType);
                        prop.put("RELATIONAL_TYPE", 0);
                        attributelist.add(prop);
                     }

                     p.put(String.valueOf(attribId), rb.getString(((JSONObject)deliveryStatus.get(objectId)).optString(notifyType, null)));
                  }
               } catch (NullPointerException var16) {
                  results.remove(i);
                  i--;
                  REPORT_LOGGER.log(Level.SEVERE, "Exeption in generation fillsteprops", (Throwable)var16);
               }
            }

            isHeaderAdded = true;
         }
      } catch (Exception var17) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in fillSTEProps", (Throwable)var17);
      }
   }
}
