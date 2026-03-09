package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import java.io.PrintWriter;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class ScheduleUtil {
   private static Logger logger = Logger.getLogger(ScheduleUtil.class.getName());
   public static String[] minutes = new String[]{"00", "05", "10", "15", "20", "25", "30", "35", "40", "45", "50", "55"};
   public static Long[] minValues = new Long[]{0L, 5L, 10L, 15L, 20L, 25L, 30L, 35L, 40L, 45L, 50L, 55L};
   public static String[] hourMins = new String[]{"05", "10", "15", "20", "25", "30", "35", "40", "45", "50", "55"};
   public static Long[] hourMinVals = new Long[]{5L, 10L, 15L, 20L, 25L, 30L, 35L, 40L, 45L, 50L, 55L};
   public static String[] hours = new String[]{
      "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"
   };
   public static Long[] hourValues = new Long[]{1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L, 21L, 22L, 23L};
   public static String[] time = new String[]{
      "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"
   };
   public static Long[] timeValues = new Long[]{0L, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L, 21L, 22L, 23L};
   public static String[] days = new String[]{
      "adssp.admin.common.text.sunday",
      "adssp.admin.common.text.monday",
      "adssp.admin.common.text.tuesday",
      "adssp.admin.common.text.wednesday",
      "adssp.admin.common.text.thursday",
      "adssp.admin.common.text.friday",
      "adssp.admin.common.text.saturday"
   };
   public static Integer[] dayValues = new Integer[]{1, 2, 3, 4, 5, 6, 7};
   public static String[] minDays = new String[]{
      "adssp.admin.common.text.sun",
      "adssp.admin.common.text.mon",
      "adssp.admin.common.text.tue",
      "adssp.admin.common.text.wed",
      "adssp.admin.common.text.thu",
      "adssp.admin.common.text.fri",
      "adssp.admin.common.text.sat"
   };
   public static String[] date = new String[]{
      "01",
      "02",
      "03",
      "04",
      "05",
      "06",
      "07",
      "08",
      "09",
      "10",
      "11",
      "12",
      "13",
      "14",
      "15",
      "16",
      "17",
      "18",
      "19",
      "20",
      "21",
      "22",
      "23",
      "24",
      "25",
      "26",
      "27",
      "28",
      "29",
      "30",
      "31"
   };
   public static Integer[] dateValues = new Integer[]{
      1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31
   };
   public static String[] fileFormats = new String[]{"HTML", "PDF", "XLS", "CSV", "CSVDE"};
   public static String[] scheduleTypeArray = new String[]{"daily", "weekly", "monthly", "hourly"};
   public static String[] scheduleText = new String[]{
      "adssp.admin.common.text.daily", "adssp.admin.common.text.weekly", "adssp.admin.common.text.monthly", "adssp.admin.common.text.hourly"
   };

   public static JSONObject getScheduleTimePeriods() {
      JSONObject timePeriodValues = new JSONObject();

      try {
         timePeriodValues.put("hours", hours);
         timePeriodValues.put("hourValues", hourValues);
         timePeriodValues.put("minutes", minutes);
         timePeriodValues.put("minValues", minValues);
         timePeriodValues.put("hourMins", hourMins);
         timePeriodValues.put("hourMinVals", hourMinVals);
         timePeriodValues.put("days", days);
         timePeriodValues.put("dayValues", dayValues);
         timePeriodValues.put("date", date);
         timePeriodValues.put("dateValues", dateValues);
         timePeriodValues.put("time", time);
         timePeriodValues.put("timeValues", timeValues);
         timePeriodValues.put("scheduleTypes", scheduleTypeArray);
         timePeriodValues.put("scheduleTypeValues", scheduleText);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return timePeriodValues;
   }

   public static void loadHtmlFields(DynaValidatorForm bean, HttpServletRequest request, HttpServletResponse response) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      ArrayList attributeList = new ArrayList();

      try {
         String schName = (String)bean.get("SCHEDULE_NAME");
         String scheduleType = (String)bean.get("SCHEDULE_TYPE");
         response.setContentType("text/html");
         PrintWriter out = response.getWriter();
         out.write("<div class=\"notesDiv common-bordercolor\" style=\"display:block; width:500px;\">");
         out.write("<div style=\"margin:2px;\">");
         out.write("<table class=\"common-bgcolor\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\">");
         out.write("<tr>");
         out.write("<td class=\"normalBoldFont whitefont fntFamily fntSize padding5\">");
         out.write(rb.getString(schName));
         out.write("</td>");
         out.write("<td align=\"left\" width=\"20\">");
         out.write("<div class=\"divCloseBtn\" onclick=\"javascript:unfreezeAndClose('scheduleDiv')\" ></div>");
         out.write("</td>");
         out.write("</tr>");
         out.write("</table>");
         out.write("<div>");
         out.write("<table width=\"100%\" border=\"0\" cellspacing=\"0\" cellpadding=\"5\">");
         out.write("<tr>");
         out.write("<td class=\"fntFamily fntSize grayfont\"><b>" + rb.getString("adssp.admin.schedulelist.popup_div.schedule_duration") + "</b></td>");
         out.write("</tr>");
         out.write("<tr>");
         out.write("<td>");

         for (int i = 0; i < scheduleTypeArray.length; i++) {
            ArrayList attrList = new ArrayList();
            String schType = scheduleTypeArray[i];
            out.write("<span class=\"fntFamily fntSize\" style=\"display: inline-block;\">");
            String onClickFn = "onclick=\"javascript:showScheduler('" + schType.toLowerCase() + "')\"";
            attrList.add(onClickFn);
            out.write(ClientUtil.getInputElement("radio", "SCHEDULE_TYPE", schType, attrList, bean));
            out.write(rb.getString(scheduleText[i]) + "&nbsp;");
            out.write("&nbsp;</span>");
         }

         out.write("</td>");
         out.write("</tr>");
         out.write("<tr>");
         out.write("<td>");
         out.write("<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\">");
         out.write("<tr>");
         out.write("<td height=\"30px\" align=\"left\">");
         out.write("<div id=\"calendar\" style=\"display:none;float:left\">");
         out.write("<span class=\"fntFamily fntSize\">&nbsp;" + rb.getString("adssp.admin.schedulelist.popup_div.calendar_time_txt") + "</span>");
         out.write("&nbsp;");
         out.write(ClientUtil.getSelectElement("TIME_OF_DAY", "time", "timeValues", bean, rb));
         out.write("&nbsp;");
         out.write("&nbsp;");
         out.write("<span id=\"general\" class=\"fntFamily fntSize\"></span>");
         out.write("</div>");
         out.write("<div id=\"daily\" style=\"display:none;float:left\">");
         out.write("</div>");
         out.write("<div id=\"weekly\" style=\"display:none;float:left\">");
         out.write("&nbsp;");
         out.write(ClientUtil.getSelectElement("DAY_OF_WEEK", "days", "dayValues", bean, rb));
         out.write("</div>");
         out.write("<div id=\"monthly\" style=\"display:none;float:left\">");
         out.write("&nbsp;");
         out.write(ClientUtil.getSelectElement("DATE_OF_MONTH", "date", "dateValues", bean, rb));
         out.write("</div>");
         out.write("<div id=\"hourly\" style=\"display:none\">");
         out.write("<span class=\"fntFamily fntSize\">&nbsp;" + rb.getString("adssp.admin.schedulelist.popup_div.period_time_txt") + "</span>");
         if ("adssp.xml.schedule.name.adupdate".equalsIgnoreCase(schName)) {
            out.write(ClientUtil.getSelectElement("TIME_PERIOD", "time", "timeValues", bean, rb));
         } else {
            out.write(ClientUtil.getSelectElement("TIME_PERIOD", "hours", "hourValues", bean, rb));
         }

         out.write("&nbsp;");
         if ("adssp.xml.schedule.name.adupdate".equalsIgnoreCase(schName)) {
            out.write("<span class=\"fntFamily fntSize\">" + rb.getString("adssp.admin.schedulelist.popup_div.time_unit") + "</span>");
            out.write("&nbsp;");
            out.write(ClientUtil.getSelectElement("HOURLY_MINS_OF_HOUR", "minutes", "minValues", bean, rb));
            out.write("&nbsp;");
            out.write("<span class=\"fntFamily fntSize\">" + rb.getString("adssp.common.text.mins") + "</span>");
            out.write("&nbsp;");
         }

         out.write("</div>");
         out.write("</td>");
         out.write("</tr>");
         if ("adssp.xml.schedule.name.dashboard_soontoexpireuser".equalsIgnoreCase(schName)) {
            out.write("<tr>");
            out.write(
               "<td colspan=\"2\" class=\"fntFamily fntSize\" align=\"left\">&nbsp;"
                  + rb.getString("adssp.admin.policies.scheduler.select_no_days_expire")
                  + " : "
            );
            Hashtable ht = (Hashtable)bean.get("inputParams");
            String txtVal = "";
            Enumeration e = ht.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               if ("noOfDays".equalsIgnoreCase(key)) {
                  txtVal = (String)ht.get(key);
               }
            }

            if (!attributeList.isEmpty()) {
               attributeList = new ArrayList();
            }

            String classAttrib = "class=\"fntFamily fntSize\"";
            String sizeAttrib = "size=\"3\"";
            attributeList.add(classAttrib);
            attributeList.add(sizeAttrib);
            out.write("&nbsp;" + ClientUtil.getInputElement("text", "inputParams(noOfDays)", txtVal, attributeList, bean));
            out.write("</td></tr>");
         }

         out.write("</table>");
         out.write("</td>");
         out.write("</tr>");
         out.write("<tr>");
         out.write("<td align=\"center\" style=\"padding-left:30%\">");
         if (!attributeList.isEmpty()) {
            attributeList = new ArrayList();
         }

         attributeList.add("onclick=javascript:saveProperties('" + schName + "')");
         out.write(IAMEncoder.encodeHTML(ClientUtil.getInputElement("button", "save", rb.getString("adssp.common.button.save"), attributeList, bean)));
         if (!attributeList.isEmpty()) {
            attributeList = new ArrayList();
         }

         attributeList.add("onclick=javascript:unfreezeAndClose('scheduleDiv')");
         out.write(
            IAMEncoder.encodeHTML(
               ClientUtil.getInputElement("button", "cancel", IAMEncoder.encodeHTML(rb.getString("adssp.common.button.cancel")), attributeList, bean)
            )
         );
         out.write("</td>");
         out.write("</tr>");
         out.write("</table>");
         out.write("</td>");
         out.write("</tr>");
         out.write("</table>");
         out.close();
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static String getScheduledTimeFormat(HttpServletRequest request, HashMap prop) {
      String scheduledAt = "";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long timeOfDay = (Long)prop.get("TIME_OF_DAY");
         Integer dayOfWeek = (Integer)prop.get("DAY_OF_WEEK");
         Integer dateOfMonth = (Integer)prop.get("DATE_OF_MONTH");
         String repeatFreq = (String)prop.get("SCHEDULE_TYPE");
         String unitOfTimeP = (String)prop.get("P_UNIT_OF_TIME");
         String unitOfTimeC = (String)prop.get("C_UNIT_OF_TIME");
         Long timePeriod = (Long)prop.get("TIME_PERIOD");
         Long minutes = prop.get("MINS_OF_HOUR") == null ? 0L : (Long)prop.get("MINS_OF_HOUR");
         if (timePeriod == null) {
            timePeriod = timeOfDay;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            if ("Minutes".equalsIgnoreCase(unitOfTimeP)) {
               minutes = timePeriod % 60L;
               timePeriod = timePeriod / 60L;
            }
         } else if ("Minutes".equalsIgnoreCase(unitOfTimeC)) {
            minutes = timeOfDay % 60L;
            timeOfDay = timeOfDay / 60L;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.hourly_status.txt"), timePeriod, minutes);
         }

         if ("Daily".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.daily_status.txt"), timeOfDay, minutes);
         }

         if ("Weekly".equalsIgnoreCase(repeatFreq)) {
            String dayOfWeekVal = "";
            switch (dayOfWeek) {
               case 1:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.sunday");
                  break;
               case 2:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.monday");
                  break;
               case 3:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.tuesday");
                  break;
               case 4:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.wednesday");
                  break;
               case 5:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.thursday");
                  break;
               case 6:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.friday");
                  break;
               case 7:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.saturday");
            }

            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.weekly_status.txt"), dayOfWeekVal, timeOfDay, minutes);
         }

         if ("Monthly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.monthly_status.txt"), dateOfMonth.toString(), timeOfDay, minutes);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return scheduledAt;
   }

   public static void fillReportList(Long categoryId, Hashtable props) {
      fillReportList(categoryId, props, null);
   }

   public static void fillReportList(Long categoryId, Hashtable props, HttpServletRequest request) {
      try {
         AdventNetResourceBundle rb = request == null ? ResourceBundleMgr.getInstance().getBundle() : ResourceBundleMgr.getInstance().getBundle(request);
         DataObject obj = ReportUtil.getReports(categoryId);
         if (!obj.isEmpty()) {
            StringBuilder reportNames = new StringBuilder();
            reportNames.append("{");
            Iterator iterator = obj.getRows("ADSMReports");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               int repId = (Integer)r.get("REPORT_ID");
               String repName = rb.getString((String)r.get("REPORT_NAME"));
               if (reportNames.length() > 1) {
                  reportNames.append(",");
               }

               reportNames.append(repId);
               reportNames.append(":\"");
               reportNames.append(repName);
               reportNames.append("\"");
            }

            reportNames.append("}");
            props.put("REPORT_IDS_VS_NAMES", reportNames.toString());
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void fillScheduleElements(Long categoryId, String tN, String cN, Hashtable props) {
      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         DataObject obj = SchedulerUtil.getScheduleElements(categoryId, tN);
         if (!obj.isEmpty()) {
            StringBuilder elements = new StringBuilder();
            elements.append("{");
            StringBuilder elementAttribs = new StringBuilder();
            elementAttribs.append("{");
            StringBuilder comboxAttribs = new StringBuilder();
            comboxAttribs.append("{");
            int catInd = 0;

            for (Iterator catIt = obj.getRows(tN); catIt.hasNext(); catInd++) {
               Row catR = (Row)catIt.next();
               Long eleId = (Long)catR.get("SCHEDULE_ELEMENT_ID");
               if (catInd > 0) {
                  elements.append(",");
               }

               elements.append(catR.get(cN));
               elements.append(":{");
               Iterator eleIt = obj.getRows("ScheduleElement", new Criteria(Column.getColumn("ScheduleElement", "SCHEDULE_ELEMENT_ID"), eleId, 0));

               for (int eleInd = 0; eleIt.hasNext(); eleInd++) {
                  Row eleR = (Row)eleIt.next();
                  if (eleInd > 0) {
                     elements.append(",");
                  }

                  elements.append(eleId);
                  elements.append(":{NAME:\"");
                  elements.append(eleR.get("NAME"));
                  elements.append("\",TYPE:\"");
                  elements.append(eleR.get("TYPE"));
                  elements.append("\",DEFAULT_VALUE:\"");
                  elements.append(eleR.get("DEFAULT_VALUE"));
                  elements.append("\"}");
                  Iterator attIt = obj.getRows("ScheduleElementAttr", new Criteria(Column.getColumn("ScheduleElementAttr", "SCHEDULE_ELEMENT_ID"), eleId, 0));
                  if (attIt.hasNext()) {
                     if (eleInd > 0 || catInd > 0) {
                        elementAttribs.append(",");
                     }

                     elementAttribs.append(eleId);
                     elementAttribs.append(":{");

                     for (int attInd = 0; attIt.hasNext(); attInd++) {
                        Row attR = (Row)attIt.next();
                        if (attInd > 0) {
                           elementAttribs.append(",");
                        }

                        elementAttribs.append("\"");
                        elementAttribs.append(attR.get("ATTRNAME"));
                        elementAttribs.append("\":\"");
                        elementAttribs.append(attR.get("ATTRVALUE"));
                        elementAttribs.append("\"");
                     }

                     elementAttribs.append("}");
                  }

                  Iterator comIt = obj.getRows(
                     "ScheduleSelectElementAttr", new Criteria(Column.getColumn("ScheduleSelectElementAttr", "SCHEDULE_ELEMENT_ID"), eleId, 0)
                  );
                  if (comIt.hasNext()) {
                     if (eleInd > 0 || catInd > 0) {
                        comboxAttribs.append(",");
                     }

                     comboxAttribs.append(eleId);
                     comboxAttribs.append(":{");

                     for (int comInd = 0; comIt.hasNext(); comInd++) {
                        Row comR = (Row)comIt.next();
                        if (comInd > 0) {
                           comboxAttribs.append(",");
                        }

                        comboxAttribs.append("\"");
                        comboxAttribs.append(comR.get("SERVER_VALUE"));
                        comboxAttribs.append("\":\"");
                        comboxAttribs.append(rb.getString((String)comR.get("CLIENT_VALUE")));
                        comboxAttribs.append("\"");
                     }

                     comboxAttribs.append("}");
                  }
               }

               elements.append("}");
            }

            elements.append("}");
            elementAttribs.append("}");
            comboxAttribs.append("}");
            if (elements.length() > 2) {
               props.put(tN + "_ELEMENTS", elements.toString());
            }

            if (elementAttribs.length() > 2) {
               props.put(tN + "_ELEMENT_ATTRIBS", elementAttribs.toString());
            }

            if (comboxAttribs.length() > 2) {
               props.put(tN + "_COMBOX_ATTRIBS", comboxAttribs.toString());
            }
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }
   }
}
