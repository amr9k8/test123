package com.manageengine.ads.fw.common.workinghours.util;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.workinghours.AdvancedWorkingHourHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

public class AdvancedWorkingHourUtil {
   private static Boolean isOptimisationNeeded = null;
   private static Boolean isMultipleAllowed = null;
   private static final String ALL_DAYS = "[1,2,3,4,5,6,7]";
   private static final String FULL_HOURS = "[\"0-24\"]";

   public static Boolean getIsOptimisationNeeded() {
      if (isOptimisationNeeded == null) {
         isOptimisationNeeded = Boolean.parseBoolean(CommonUtil.getProductParamValue("FW_ADVANCED_WORKING_HOURS_IS_OPTIMISATION_NEEDED"));
      }

      return isOptimisationNeeded;
   }

   public static Boolean getIsMultipleAllowed() {
      if (isMultipleAllowed == null) {
         String workingHoursType = CommonUtil.getProductParamValue("FW_ADVANCED_WORKING_HOURS_TYPE");
         isMultipleAllowed = "multiple".equalsIgnoreCase(workingHoursType);
      }

      return isMultipleAllowed;
   }

   public static JSONArray getNonWorkingHours(JSONArray workingHours) throws Exception {
      if (workingHours != null && workingHours.length() > 0) {
         ArrayList<Integer> workingHoursArray = getIndividualHourList(workingHours);
         ArrayList<Integer> nonWorkingHours = new ArrayList<>(
            Arrays.asList(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23)
         );
         nonWorkingHours.removeAll(workingHoursArray);
         return getFormattedRange(nonWorkingHours, false);
      } else {
         return new JSONArray();
      }
   }

   public static JSONArray getNonWorkingDays(JSONArray workingDaysArray) {
      JSONArray nonWorkingDaysArray = new JSONArray();
      int i = 1;
      int j = 0;

      while (i < 8) {
         if (j < workingDaysArray.length()) {
            int day = Integer.parseInt(workingDaysArray.get(j).toString());
            if (i == day) {
               i++;
               j++;
            } else {
               nonWorkingDaysArray.put(i++);
            }
         } else {
            nonWorkingDaysArray.put(i++);
         }
      }

      return nonWorkingDaysArray;
   }

   public static JSONObject getAllWorkingHours() throws Exception {
      JSONObject finalResult = new JSONObject();
      JSONObject result = ((AdvancedWorkingHourHandler)ObjectFactory.getInstance().getImpl("WORKING_HOURS_IMPL_CLASS")).getDefaultWorkingHour();
      JSONArray workingHours = result.getJSONArray("workingHours");
      JSONArray workingDays = result.getJSONArray("workingDays");
      finalResult.put("workingHours", workingHours);
      finalResult.put("workingDays", workingDays);
      finalResult.put("nonWorkingHours", getNonWorkingHours(workingHours));
      finalResult.put("nonWorkingDays", getNonWorkingDays(workingDays));
      return finalResult;
   }

   public static Boolean isCurrentTimeInWHFilter(JSONArray days, JSONArray hours, long type, String timeZone) {
      if (days.toString().equals("[1,2,3,4,5,6,7]") && hours.toString().equals("[\"0-24\"]")) {
         return true;
      } else {
         return type != AdvancedWorkingHourUtil.DATE_FILTER_TYPE.WORKING_HOURS.ordinal()
               && type != AdvancedWorkingHourUtil.DATE_FILTER_TYPE.CUSTOM_HOURS.ordinal()
            ? !checkCurrentTimeInWHFilter(days, hours, timeZone)
            : checkCurrentTimeInWHFilter(days, hours, timeZone);
      }
   }

   private static JSONArray getFormattedRange(ArrayList<Integer> hourList, boolean isRangeForDB) {
      JSONArray resultHours = new JSONArray();
      int addition = 1;
      if (isRangeForDB) {
         addition = 1;
      }

      int start = -1;
      int lastHour = hourList.size() > 0 ? hourList.get(hourList.size() - 1) : -1;

      for (int i = 0; i < hourList.size() - 1; i++) {
         int hour = hourList.get(i);
         if (start == -1) {
            if (hour + 1 != hourList.get(i + 1)) {
               resultHours.put(hour + "-" + (hour + addition));
            } else {
               start = hour;
            }
         } else if (hour + 1 != hourList.get(i + 1)) {
            resultHours.put(start + "-" + (hour + addition));
            start = -1;
         }
      }

      if (lastHour != -1) {
         if (start == -1) {
            resultHours.put(lastHour + "-" + (lastHour + addition));
         } else {
            resultHours.put(start + "-" + (lastHour + addition));
         }
      }

      return resultHours;
   }

   public static ArrayList<Integer> getIndividualHourList(JSONArray ranges) throws Exception {
      ArrayList<Integer> rangeList = new ArrayList<>();

      for (int i = 0; i < ranges.length(); i++) {
         String withHyphen = ranges.get(i).toString();
         String[] individualHours = withHyphen.split("-");
         int start = Integer.parseInt(individualHours[0]);
         int end = Integer.parseInt(individualHours[1]);
         if (end > 24 || end < 0 || start > 24 || start < 0) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         for (int j = start; j < end; j++) {
            if (!rangeList.contains(j)) {
               rangeList.add(j);
            }
         }
      }

      Collections.sort(rangeList);
      return rangeList;
   }

   private static Boolean checkCurrentTimeInWHFilter(JSONArray daysArray, JSONArray hoursArray, String timeZone) {
      Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone(timeZone));
      int day = calendar.get(7);
      int hour = calendar.get(11);
      Boolean isDayEqualsToCurrentDay = false;
      Boolean isTimeEqualsToCurrentTime = false;

      for (Object item : daysArray) {
         if (Integer.parseInt(item.toString()) == day) {
            isDayEqualsToCurrentDay = true;
            break;
         }
      }

      for (Object itemx : hoursArray) {
         String[] splitted = itemx.toString().split("-");
         if (Integer.parseInt(splitted[0]) <= hour && Integer.parseInt(splitted[1]) > hour) {
            isTimeEqualsToCurrentTime = true;
            break;
         }
      }

      return isDayEqualsToCurrentDay && isTimeEqualsToCurrentTime;
   }

   public static String getDateTimeFilterAsString(Long dateTimeFilter) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getDefaultLocale());
      if (dateTimeFilter == AdvancedWorkingHourUtil.DATE_FILTER_TYPE.WORKING_HOURS.ordinal()) {
         return rb.getString("ads.export.working_hours");
      } else {
         return dateTimeFilter == AdvancedWorkingHourUtil.DATE_FILTER_TYPE.NON_WORKING_HOURS.ordinal()
            ? rb.getString("ads.export.non_working_hours")
            : rb.getString("ads.export.all_hours");
      }
   }

   public static String getDateTimeFilterHoursRange(Long dateTimeFilter) throws Exception {
      AdvancedWorkingHourHandler advancedWorkingHourHandler = (AdvancedWorkingHourHandler)ObjectFactory.getInstance().getImpl("WORKING_HOURS_IMPL_CLASS");
      if (advancedWorkingHourHandler == null) {
         return null;
      } else {
         JSONObject defaultData = advancedWorkingHourHandler.getDefaultWorkingHour();
         JSONArray workingDays = defaultData.getJSONArray("workingDays");
         JSONArray workingHours = defaultData.getJSONArray("workingHours");
         if (dateTimeFilter == AdvancedWorkingHourUtil.DATE_FILTER_TYPE.WORKING_HOURS.ordinal()) {
            return getHoursRangeString(workingDays, workingHours);
         } else if (dateTimeFilter == AdvancedWorkingHourUtil.DATE_FILTER_TYPE.NON_WORKING_HOURS.ordinal()) {
            if (workingDays.toString().equals("[1,2,3,4,5,6,7]") && workingHours.toString().equals("[\"0-24\"]")) {
               return getHoursRangeString(workingDays, workingHours);
            } else {
               String daysString = getHoursRangeString(workingDays, getNonWorkingHours(workingHours));
               return daysString + (daysString.length() > 0 ? "\n" : "") + getHoursRangeString(getNonWorkingDays(workingDays), new JSONArray().put("0-24"));
            }
         } else {
            return null;
         }
      }
   }

   private static String getHoursRangeString(JSONArray workingDays, JSONArray workingHours) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getDefaultLocale());
      if (workingDays.length() > 0 && workingHours.length() > 0) {
         String[] days = new String[]{
            "ads.common.text.sun",
            "ads.common.text.mon",
            "ads.common.text.tue",
            "ads.common.text.wed",
            "ads.common.text.thu",
            "ads.common.text.fri",
            "ads.common.text.sat"
         };
         StringBuilder result = new StringBuilder();
         result.append("( ");

         for (Object item : workingHours) {
            result.append(item + " " + rb.getString("ads.export.hour"));
            if (!workingHours.getString(workingHours.length() - 1).equals(item)) {
               result.append(" | ");
            }
         }

         result.append(" )\n( ");

         for (Object itemx : workingDays) {
            result.append(rb.getString(days[(Integer)itemx - 1]));
            if (workingDays.getInt(workingDays.length() - 1) != (Integer)itemx) {
               result.append(" | ");
            }
         }

         result.append(" )");
         return result.toString();
      } else {
         return "";
      }
   }

   public static boolean hasSameWorkingDays(JSONArray oldWorkingDays, JSONArray newWorkingDays) {
      return JSONUtil.sumOfJSONArray(oldWorkingDays) == JSONUtil.sumOfJSONArray(newWorkingDays);
   }

   public static boolean hasSameWorkingHours(JSONArray oldWorkingHours, JSONArray newWorkingHours) {
      if (oldWorkingHours.length() != newWorkingHours.length()) {
         return false;
      } else {
         List<Object> newWorkingHoursList = newWorkingHours.toList();

         for (int i = 0; i < oldWorkingHours.length(); i++) {
            if (!newWorkingHoursList.contains(oldWorkingHours.get(i))) {
               return false;
            }
         }

         return true;
      }
   }

   public static enum DATE_FILTER_TYPE {
      ALL_HOURS,
      WORKING_HOURS,
      NON_WORKING_HOURS,
      CUSTOM_HOURS;
   }
}
