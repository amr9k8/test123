package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRFont;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignReportFont;
import net.sf.jasperreports.engine.design.JasperDesign;

public class JRDesignUtil {
   private static Logger logger = Logger.getLogger(JRDesignUtil.class.getName());
   public static final int COLUM_WIDTH = 535;

   @Deprecated
   public static void fillBand(JasperDesign jasperDesign, JRDesignBand columnHeaderBand, JRDesignBand detailBand, ArrayList attributeList, String reportType) {
   }

   @Deprecated
   public static void fillBand(
      Hashtable columnWidths, JasperDesign jasperDesign, JRDesignBand columnHeaderBand, JRDesignBand detailBand, ArrayList attributeList, String reportType
   ) {
   }

   @Deprecated
   public static void fillBand(
      Hashtable columnWidths,
      JasperDesign jasperDesign,
      JRDesignBand columnHeaderBand,
      JRDesignBand detailBand,
      ArrayList attributeList,
      String reportType,
      HttpServletRequest request
   ) {
   }

   @Deprecated
   public static void fillNoDataBand(JasperDesign jasperDesign, JRDesignBand detailBand, String reportType) {
   }

   public static Hashtable calculateWidth(
      ArrayList attributeList, ArrayList results, Hashtable multipleValuesSids, String reportType, HttpServletRequest request
   ) {
      Hashtable columnWidths = new Hashtable();
      int width = 535 / attributeList.size() < 150 ? 150 : 535 / attributeList.size();
      AdventNetResourceBundle rb = null;
      new HashMap();
      HashMap customDateFormatMap = TimeZoneUtil.getCustomDateFormat(request);
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
      SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
      rb = request != null ? ResourceBundleMgr.getInstance().getBundle(request) : ResourceBundleMgr.getInstance().getBundle();

      for (int i = 0; i < results.size(); i++) {
         Hashtable p = (Hashtable)results.get(i);
         int j = 0;

         while (j < attributeList.size()) {
            Properties attributeProp = (Properties)attributeList.get(j);
            String ldapName = attributeProp.getProperty("ATTRIB_LDAP_NAME");
            String displayName;
            if (reportType.toLowerCase().equals("csvde")) {
               displayName = ldapName;
            } else {
               displayName = attributeProp.getProperty("ATTRIB_DISP_NAME");
            }

            Integer fname = 0;
            if (attributeProp.get("ATTRIB_ID") != null) {
               fname = (Integer)attributeProp.get("ATTRIB_ID");
            }

            if (!fname.equals(new Integer(1037))) {
               Object val = null;
               String objectId = (String)p.get("OBJECT_GUID");
               if (fname == 1040
                  || fname == 1039
                  || fname == 1029
                  || fname == 1035
                  || fname == 1030
                  || fname == 1033
                  || fname == 1044
                  || fname == 2008
                  || fname == 2009
                  || fname == 3011
                  || fname == 3012
                  || fname == 3019
                  || fname == 5039
                  || fname == 5040
                  || fname == 6023
                  || fname == 6024
                  || fname == 8005
                  || fname == 8006
                  || fname == 1022
                  || fname == 9054
                  || fname == 9056
                  || fname == 9057
                  || fname == 1169) {
                  String value = (String)p.get(fname);
                  if (!value.equals("0")) {
                     val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getDateFromFileTime(Long.parseLong(value)), customDateFormatMap, rb);
                  } else {
                     val = 0;
                  }
               } else if (fname == 1150) {
                  String value = (String)p.get(fname);
                  if (!value.equals("0")) {
                     val = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(value), customDateFormatMap, rb);
                  } else {
                     val = 0;
                  }
               } else if (fname == 1031 || ldapName.equals("accountExpires")) {
                  String value = (String)p.get(fname);
                  if (!value.equals("0") && Long.parseLong(value) < 5223372036854775807L) {
                     val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(Long.parseLong(value)), customDateFormatMap, rb);
                  } else {
                     val = rb.getString("adssp.reports.adreport.status.never_expires");
                  }
               } else if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase()))) {
                  String value = (String)p.get(fname);
                  if (value != null) {
                     val = ReportAttributeHandler.getCustomAttribDate(ldapName, value, request, rb);
                  }
               } else if (p.get(fname) != null) {
                  val = rb.getString(p.get(fname).toString());
               } else if (multipleValuesSids.isEmpty()) {
                  logger.log(Level.INFO, "No Data's Found");
               } else {
                  Hashtable h = (Hashtable)multipleValuesSids.get(objectId);
                  ArrayList list = (ArrayList)h.get(fname);
                  StringBuffer sb = new StringBuffer();
                  if (list != null) {
                     for (int k = 0; list != null && k < list.size(); k++) {
                        if (sb.length() != 0) {
                           sb.append(", ");
                        }

                        sb.append(list.get(k));
                     }
                  } else {
                     sb.append("-");
                  }

                  val = sb.toString();
               }

               if (val == null) {
                  val = "-";
               }

               String str = val.toString();
               if (reportType.toLowerCase().equals("csvde") && str.equals("-")) {
                  str = "";
               }

               if (reportType.toLowerCase().indexOf("html") != -1 || reportType.toLowerCase().indexOf("pdf") != -1) {
                  str = ClientUtil.getSplitString(str, 300 / attributeList.size());
               }

               p.put(fname, str);
               int strLength = str.length();
               if (rb.getString(displayName).length() > strLength) {
                  strLength = rb.getString(displayName).length();
               }

               int length = strLength * 5;
               Integer len = (Integer)columnWidths.get(fname);
               if (len != null) {
                  if (length > len) {
                     columnWidths.put(fname, new Integer(length));
                  }
               } else {
                  columnWidths.put(fname, new Integer(length));
               }

               j++;
            }
         }
      }

      ArrayList lengthyList = new ArrayList();

      for (int i = 0; i < attributeList.size(); i++) {
         Properties attributePropx = (Properties)attributeList.get(i);
         Integer columnName = 0;
         if (attributePropx.get("ATTRIB_ID") != null) {
            columnName = (Integer)attributePropx.get("ATTRIB_ID");
         }

         if (!columnName.equals(new Integer(1037))) {
            int w = (Integer)columnWidths.get(columnName);
            if (w > width) {
               if (w > 400) {
                  columnWidths.put(columnName, new Integer(400));
               }

               lengthyList.add(columnName);
            } else if (w <= width) {
               columnWidths.put(columnName, new Integer(width));
            }
         }
      }

      return columnWidths;
   }

   public static JRFont getPDFExporterFont(HttpServletRequest request) {
      JRFont font = new JRDesignReportFont();

      try {
         String pdfEncoding = "CP1252";
         String pdfFont = "Helvetica";
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
         String lang = locale.getLanguage();
         if ("ja".equals(lang)) {
            pdfFont = "KozMinPro-Regular";
            pdfEncoding = "UniJIS-UCS2-H";
         } else if ("zh".equals(lang)) {
            pdfFont = "STSong-Light";
            pdfEncoding = "UniGB-UCS2-H";
         } else if (!"en".equals(lang)) {
            pdfFont = "MSung-Light";
            pdfEncoding = "UniCNS-UCS2-H";
         }

         font.setPdfEncoding(pdfEncoding);
         font.setPdfFontName(pdfFont);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return font;
   }

   public static JRFont getPDFExporterFont(Long loginId) {
      JRFont font = new JRDesignReportFont();

      try {
         String pdfEncoding = "CP1252";
         String pdfFont = "Helvetica";
         ResourceBundleMgr rbm = ResourceBundleMgr.getInstance();
         Long localeId = rbm.getUserLocaleId(loginId);
         Locale locale = rbm.getLocale(localeId);
         String lang = locale.getLanguage();
         if ("ja".equals(lang)) {
            pdfFont = "KozMinPro-Regular";
            pdfEncoding = "UniJIS-UCS2-H";
         } else if ("zh".equals(lang)) {
            pdfFont = "STSong-Light";
            pdfEncoding = "UniGB-UCS2-H";
         }

         font.setPdfEncoding(pdfEncoding);
         font.setPdfFontName(pdfFont);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return font;
   }
}
