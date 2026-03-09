package com.manageengine.adssp.server.reports.export;

import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import net.sf.jasperreports.engine.JRFont;
import net.sf.jasperreports.engine.base.JRBaseBox;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignReportFont;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import org.json.JSONObject;

public class JRDesignUtil {
   private static final Logger LOGGER = Logger.getLogger(JRDesignUtil.class.getName());
   public static final int COLUM_WIDTH = 535;
   public static final int NORMAL_SIZE = 9;

   public static Hashtable calculateWidth(
      ArrayList attributeList, ArrayList results, Hashtable multipleValuesSids, String reportType, HttpServletRequest request
   ) {
      Hashtable columnWidths = new Hashtable();

      try {
         int width = 535 / attributeList.size() < 150 ? 150 : 535 / attributeList.size();
         ADSSPResourceBundle rb = null;
         new JSONObject();
         HttpSession session = request != null ? request.getSession() : null;
         Long loginId = session != null ? (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID") : null;
         Locale locale = session != null ? (Locale)session.getAttribute("USER_LOCALE") : null;
         if (loginId == null) {
            loginId = 1L;
         }

         JSONObject customDateFormatMap = TimeZoneUtil.getCustomDateFormat(loginId, locale);
         Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
         rb = request != null ? ResourceBundleMgr.getInstance().getBundle(request) : ResourceBundleMgr.getInstance().getBundle();

         for (int i = 0; i < results.size(); i++) {
            JSONObject p = (JSONObject)results.get(i);
            int j = 0;

            while (j < attributeList.size()) {
               Properties attributeProp = (Properties)attributeList.get(j);
               String ldapName = attributeProp.getProperty("ATTRIB_LDAP_NAME");
               String columnName = attributeProp.getProperty("ATTRIB_COLUMN_NAME");
               String displayName;
               if (reportType.toLowerCase().equals("csvde")) {
                  displayName = ldapName;
               } else {
                  displayName = attributeProp.getProperty("ATTRIB_DISP_NAME");
               }

               Integer fname = 0;
               if (attributeProp.get("ATTRIB_ID") != null) {
                  if (attributeProp.get("ATTRIB_ID") instanceof String) {
                     fname = Integer.parseInt((String)attributeProp.get("ATTRIB_ID"));
                     attributeProp.replace("ATTRIB_ID", fname);
                  } else {
                     fname = (Integer)attributeProp.get("ATTRIB_ID");
                  }
               }

               if (!fname.equals(new Integer(1037))) {
                  Object val = null;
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
                     String value = p.optString(columnName, "0");
                     if (!value.equals("0")) {
                        val = TimeZoneUtil.getTimeInCustomFormat(TimeZoneUtil.getDateFromFileTime(Long.parseLong(value)), customDateFormatMap, rb);
                     } else {
                        val = 0;
                     }
                  } else if (fname == 1150) {
                     String value = p.optString(columnName, "0");
                     if (!value.equals("0")) {
                        val = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(value), customDateFormatMap, rb);
                     } else {
                        val = 0;
                     }
                  } else if (fname == 1031 || ldapName.equals("accountExpires")) {
                     String value = p.optString(columnName, "0");
                     if (!value.equals("0") && value.matches("[0-9]+") && Long.parseLong(value) < 5223372036854775807L) {
                        val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(Long.parseLong(value)), customDateFormatMap, rb);
                     } else if (value.equals("0")) {
                        val = rb.getString("adssp.reports.adreport.status.never_expires");
                     } else {
                        val = value;
                     }
                  } else if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase())) && fname != 1151 && fname != 1152) {
                     String value = p.has(columnName)
                        ? p.optString(columnName, "")
                        : (p.has(String.valueOf(fname)) ? p.optString(String.valueOf(fname), "") : "");
                     if (!"".equals(value)) {
                        if (value.matches("[0-9]+")) {
                           val = ReportAttributeHandler.getCustomAttribDate(ldapName, value, request, rb);
                        } else {
                           val = value;
                        }
                     } else {
                        val = 0;
                     }
                  } else if (fname.equals(new Integer(3906))) {
                     val = p.optString(columnName);
                     val = val.equals("true")
                        ? rb.getString("adssp.configuration.mfa.computer.text.mfa_enforced")
                        : rb.getString("adssp.configuration.mfa.computer.text.mfa_exempted_display");
                  } else if (p.has(columnName)) {
                     val = rb.getString(p.optString(columnName, null));
                  } else if (p.optString(String.valueOf(fname), null) != null) {
                     val = rb.getString(p.optString(String.valueOf(fname), null));
                  } else if (multipleValuesSids.isEmpty()) {
                     LOGGER.log(Level.INFO, "No Data's Found");
                  } else {
                     String objectId = p.optString("OBJECT_GUID");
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

                  if (reportType.toLowerCase().indexOf("html") != -1 && fname != new Integer(2034)) {
                     str = ClientUtil.getSplitString(str, 30);
                  }

                  p.put(String.valueOf(fname), str);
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
            Integer columnNamex = 0;
            if (attributePropx.get("ATTRIB_ID") != null) {
               columnNamex = (Integer)attributePropx.get("ATTRIB_ID");
            }

            if (!columnNamex.equals(new Integer(1037))) {
               int w = (Integer)columnWidths.get(columnNamex);
               if (w > width) {
                  if (w > 400) {
                     columnWidths.put(columnNamex, new Integer(400));
                  }

                  lengthyList.add(columnNamex);
               } else if (w <= width) {
                  columnWidths.put(columnNamex, new Integer(width));
               }
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception occurred in calculateWidth :: " + var27.getMessage(), (Throwable)var27);
      }

      return columnWidths;
   }

   public static void fillBand(JasperDesign jasperDesign, JRDesignBand columnHeaderBand, JRDesignBand detailBand, ArrayList attributeList, String reportType) {
      fillBand(null, jasperDesign, columnHeaderBand, detailBand, attributeList, reportType);
   }

   public static void fillBand(
      Hashtable columnWidths, JasperDesign jasperDesign, JRDesignBand columnHeaderBand, JRDesignBand detailBand, ArrayList attributeList, String reportType
   ) {
      fillBand(columnWidths, jasperDesign, columnHeaderBand, detailBand, attributeList, reportType, null);
   }

   public static void fillBand(
      Hashtable columnWidths,
      JasperDesign jasperDesign,
      JRDesignBand columnHeaderBand,
      JRDesignBand detailBand,
      ArrayList attributeList,
      String reportType,
      HttpServletRequest request
   ) {
      int leftMargin = 30;
      int rightMargin = 30;
      int x = 0;
      int width = 535 / attributeList.size();

      try {
         columnHeaderBand.setHeight(35);
         detailBand.setHeight(30);
         String pdfFontName = "Helvetica";
         String pdfFontEncoding = "Cp1254";
         ADSSPResourceBundle rb = null;
         Locale locale = null;
         if (request != null) {
            rb = ResourceBundleMgr.getInstance().getBundle(request);
            locale = ResourceBundleMgr.getInstance().getClientLocale(request);
         } else {
            rb = ResourceBundleMgr.getInstance().getBundle();
            locale = ResourceBundleMgr.getInstance().getServerLocale();
         }

         String userLang = locale.getLanguage();
         if ("ja".equals(userLang)) {
            pdfFontName = "KozMinPro-Regular";
            pdfFontEncoding = "UniJIS-UCS2-H";
         } else if ("ko".equals(userLang)) {
            pdfFontName = "HYSMyeongJo-Medium";
            pdfFontEncoding = "UniKS-UCS2-H";
         } else if ("pl".equals(userLang)) {
            pdfFontName = "Helvetica";
            pdfFontEncoding = "Cp1250";
         } else if ("ar".equals(userLang) || "iw".equals(userLang) || "zh".equals(userLang) || "ru".equals(userLang)) {
            pdfFontName = "MSung-Light";
            pdfFontEncoding = "UniCNS-UCS2-H";
         }

         JRDesignReportFont columnFont = getJRDesignReportFont("Arial_normal", "Verdana", 9, true, false, pdfFontName, pdfFontEncoding);
         JRDesignReportFont normalFont = getJRDesignReportFont("Arial_normal", "Verdana", 9, false, false, pdfFontName, pdfFontEncoding);
         int i = 0;

         while (i < attributeList.size()) {
            Properties attributeProp = (Properties)attributeList.get(i);
            String displayName;
            if (reportType.toLowerCase().equals("csvde")) {
               displayName = attributeProp.getProperty("ATTRIB_LDAP_NAME");
            } else {
               displayName = attributeProp.getProperty("ATTRIB_DISP_NAME");
            }

            Integer columnName1 = 0;
            if (attributeProp.get("ATTRIB_ID") != null) {
               columnName1 = (Integer)attributeProp.get("ATTRIB_ID");
            }

            if (!columnName1.equals(new Integer(1037))) {
               if (columnWidths != null && columnWidths.get(columnName1) != null) {
                  width = (Integer)columnWidths.get(columnName1);
               }

               JRDesignField field = new JRDesignField();
               field.setName(columnName1.toString());
               field.setValueClass(String.class);
               jasperDesign.addField(field);
               JRDesignStaticText txt = getJRDesignStaticText(x, 0, width, 35, columnFont, new Color(255, 255, 255), new Color(0, 0, 0), (byte)1, (byte)2);
               txt.setMode((byte)1);
               txt.setStretchType((byte)1);
               txt.setPositionType((byte)2);
               txt.setKey(columnName1.toString());
               txt.setPrintRepeatedValues(true);
               txt.setRemoveLineWhenBlank(false);
               txt.setPrintInFirstWholeBand(false);
               txt.setPrintWhenDetailOverflows(false);
               JRBaseBox box = new JRBaseBox();
               box.setTopBorder((byte)5);
               box.setTopBorderColor(new Color(155, 166, 109));
               box.setBottomBorder((byte)1);
               box.setBottomBorderColor(new Color(155, 166, 109));
               box.setLeftPadding(1);
               txt.setBox(box);
               txt.setBackcolor(new Color(239, 239, 231));
               txt.setForecolor(Color.BLACK);
               txt.setText(rb.getString(displayName));
               if (reportType.toLowerCase().indexOf("xls") != -1 || reportType.toLowerCase().indexOf("csv") != -1) {
                  JRDesignExpression express = new JRDesignExpression();
                  express.setValueClass(Boolean.class);
                  express.setText("$V{PAGE_NUMBER}.intValue() == 1 ? Boolean.TRUE : Boolean.FALSE");
                  columnHeaderBand.setPrintWhenExpression(express);
               }

               columnHeaderBand.addElement(txt);
               JRDesignTextField txtField = getJRDesignTextField(x, 0, width, 30, normalFont, new Color(255, 255, 255), new Color(0, 0, 0), (byte)1, (byte)2);
               JRDesignExpression exp = new JRDesignExpression();
               exp.setValueClass(String.class);
               exp.setText("$F{" + columnName1 + "}");
               txtField.setBox(box);
               txtField.setExpression(exp);
               detailBand.setSplitAllowed(false);
               txtField.setPrintWhenDetailOverflows(true);
               txtField.setPrintRepeatedValues(true);
               txtField.setPrintInFirstWholeBand(true);
               detailBand.addElement(txtField);
               if (reportType.toLowerCase().indexOf("xls") != -1) {
                  x += width + 0;
               } else {
                  x += width + 2;
               }

               i++;
            }
         }

         i = 40;
         if (attributeList.size() == 1) {
            i += width;
         }

         jasperDesign.setPageWidth(x + leftMargin + rightMargin + i);
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception occurred in fillBand :: " + var27.getMessage(), (Throwable)var27);
      }
   }

   public static JRDesignTextField getJRDesignTextField(
      int x, int y, int width, int height, JRDesignReportFont font, Color backColor, Color foreColor, byte hAlign, byte vAlign
   ) {
      return getJRDesignTextField(x, y, width, height, font, backColor, foreColor, hAlign, vAlign, true);
   }

   public static JRDesignStaticText getJRDesignStaticText(
      int x, int y, int width, int height, JRDesignReportFont font, Color backColor, Color foreColor, byte hAlign, byte vAlign
   ) {
      JRDesignStaticText stxt = new JRDesignStaticText();
      stxt.setX(x);
      stxt.setY(y);
      stxt.setWidth(width);
      stxt.setHeight(height);
      stxt.setMode((byte)1);
      stxt.setPositionType((byte)2);
      if (font != null) {
         stxt.setFont(font);
      }

      if (hAlign >= 0) {
         stxt.setTextAlignment(hAlign);
      }

      if (vAlign >= 0) {
         stxt.setVerticalAlignment(vAlign);
      }

      if (backColor != null) {
         stxt.setBackcolor(backColor);
      }

      if (foreColor != null) {
         stxt.setForecolor(foreColor);
      }

      return stxt;
   }

   public static JRDesignTextField getJRDesignTextField(
      int x, int y, int width, int height, JRDesignReportFont font, Color backColor, Color foreColor, byte hAlign, byte vAlign, boolean isStrech
   ) {
      JRDesignTextField textField = new JRDesignTextField();
      textField.setBlankWhenNull(true);
      textField.setX(x);
      textField.setY(y);
      textField.setWidth(width);
      textField.setHeight(height);
      textField.setMode((byte)1);
      textField.setStretchWithOverflow(true);
      if (isStrech) {
         textField.setStretchType((byte)1);
      }

      textField.setPositionType((byte)2);
      if (font != null) {
         textField.setFont(font);
      }

      if (hAlign >= 0) {
         textField.setTextAlignment(hAlign);
      }

      if (vAlign >= 0) {
         textField.setVerticalAlignment(vAlign);
      }

      if (backColor != null) {
         textField.setBackcolor(backColor);
      }

      if (foreColor != null) {
         textField.setForecolor(foreColor);
      }

      return textField;
   }

   public static JRDesignReportFont getJRDesignReportFont(
      String name, String fontName, int size, boolean bold, boolean isDefault, String pdfFontName, String pdfFontEncoding
   ) {
      JRDesignReportFont font = new JRDesignReportFont();
      font.setName(name);
      font.setDefault(isDefault);
      font.setFontName(fontName);
      font.setSize(size);
      font.setBold(bold);
      font.setPdfFontName(pdfFontName);
      font.setPdfEncoding(pdfFontEncoding);
      font.setPdfEmbedded(false);
      return font;
   }

   public static JRFont getPDFExporterFont(Locale locale, boolean webExport) {
      JRFont font = new JRDesignReportFont();

      try {
         String pdfEncoding = "CP1254";
         String pdfFont = "Helvetica";
         String lang = locale.getLanguage();
         if ("ja".equals(lang)) {
            pdfFont = "KozMinPro-Regular";
            pdfEncoding = "UniJIS-UCS2-H";
         } else if ("ko".equals(lang)) {
            pdfFont = "HYSMyeongJo-Medium";
            pdfEncoding = "UniKS-UCS2-H";
         } else if ("pl".equals(lang)) {
            pdfFont = "Helvetica";
            pdfEncoding = "Cp1250";
         } else if ("ar".equals(lang) || "iw".equals(lang) || "zh".equals(lang) || "ru".equals(lang)) {
            pdfFont = "MSung-Light";
            pdfEncoding = "UniCNS-UCS2-H";
         }

         font.setPdfEncoding(pdfEncoding);
         font.setPdfFontName(pdfFont);
         if (webExport) {
            font.setPdfEmbedded(true);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getPDFExporterFont :: " + var6.getMessage(), (Throwable)var6);
      }

      return font;
   }

   public static void fillNoDataBand(JasperDesign jasperDesign, JRDesignBand detailBand, String reportType) {
      try {
         detailBand.setHeight(40);
         String pdfFontName = "Helvetica";
         String pdfFontEncoding = "Cp1254";
         Locale locale = ResourceBundleMgr.getInstance().getServerLocale();
         String userLang = locale.getLanguage();
         if ("ko".equals(userLang)) {
            pdfFontName = "HYSMyeongJo-Medium";
            pdfFontEncoding = "UniKS-UCS2-H";
         } else if ("pl".equals(userLang)) {
            pdfFontName = "Helvetica";
            pdfFontEncoding = "Cp1250";
         } else if ("ar".equals(userLang) || "iw".equals(userLang) || "ru".equals(userLang)) {
            pdfFontName = "MSung-Light";
            pdfFontEncoding = "UniCNS-UCS2-H";
         }

         JRDesignReportFont columnFont = getJRDesignReportFont("Arial_normal", "Verdana", 9, true, false, pdfFontName, pdfFontEncoding);
         JRDesignStaticText txt = getJRDesignStaticText(50, 0, 200, 35, columnFont, new Color(255, 255, 255), new Color(0, 0, 0), (byte)1, (byte)2);
         txt.setMode((byte)1);
         txt.setStretchType((byte)1);
         txt.setPositionType((byte)2);
         txt.setKey("NoData");
         txt.setPrintRepeatedValues(true);
         txt.setRemoveLineWhenBlank(false);
         txt.setPrintInFirstWholeBand(false);
         txt.setPrintWhenDetailOverflows(false);
         JRBaseBox box = new JRBaseBox();
         box.setTopBorder((byte)5);
         box.setTopBorderColor(new Color(155, 166, 109));
         box.setBottomBorder((byte)1);
         box.setBottomBorderColor(new Color(155, 166, 109));
         box.setLeftPadding(1);
         detailBand.setSplitAllowed(false);
         txt.setBox(box);
         txt.setBackcolor(new Color(239, 239, 231));
         txt.setForecolor(Color.BLACK);
         txt.setText("No Data Found");
         detailBand.addElement(txt);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in fillNoDataBand :: " + var10.getMessage(), (Throwable)var10);
      }
   }
}
