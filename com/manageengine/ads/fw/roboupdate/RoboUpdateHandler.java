package com.manageengine.ads.fw.roboupdate;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.internal.SchedulerBean;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.SchedulerUtil;
import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class RoboUpdateHandler {
   public static final int UPDATE_SCHEDULER_DISABLED = 4;
   public static final int UPDATE_SCHEDULER_ENABLED = 3;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getSchedulerSettings() {
      JSONObject schedulerSettings = new JSONObject();

      try {
         DataObject sharefolderDO = CommonUtil.getPersistence().get("ADSRoboUpdateManager", (Criteria)null);
         Row sfrow = sharefolderDO.getFirstRow("ADSRoboUpdateManager");

         for (String col : sfrow.getColumns()) {
            if (col.equals("CONFIGURED_PRODUCTS")) {
               String productTagName = String.valueOf(sfrow.get(col));
               schedulerSettings.put(col, getSelectedProductDetails(productTagName));
            } else {
               schedulerSettings.put(col, String.valueOf(sfrow.get(col)));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error in reading scheduler settings from DB", (Throwable)var7);
      }

      return schedulerSettings;
   }

   public static JSONArray getSelectedProductDetails(String productTagName) {
      Boolean isSupportedVersion = true;
      JSONArray configuredproductDetails = new JSONArray();
      JSONObject productDetails = null;
      Long productID = 0L;

      try {
         List<String> tableList = new ArrayList<>();
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProducts", c);
         Row r = dO.getRow("ADSProducts");
         productDetails = new JSONObject();
         productDetails.put("productID", r.get("PRODUCT_ID"));
         productDetails.put("productName", r.get("PRODUCT_NAME"));
         productDetails.put("displayName", r.get("DISPLAY_NAME"));
         productDetails.put("tagName", r.get("TAG_NAME"));
         productDetails.put("productsConfigured", productTagName.contains(r.get("TAG_NAME").toString()));
         configuredproductDetails.put(productDetails);
         if (CommonUtil.getProductParamValue("ROBO_UPDATE_TYPE") != null) {
            c = null;
            tableList.add("ADSProducts");
            tableList.add("ADSProductDetails");
            dO = CommonUtil.getPersistence().get(tableList, (Criteria)null);
            Iterator i = dO.getRows("ADSProducts", (Criteria)null);

            while (i.hasNext()) {
               r = (Row)i.next();
               if (productTagName.contains(r.get("TAG_NAME").toString())) {
                  productDetails = new JSONObject();
                  productDetails.put("productID", r.get("PRODUCT_ID"));
                  productDetails.put("productName", r.get("PRODUCT_NAME"));
                  productDetails.put("displayName", r.get("DISPLAY_NAME"));
                  productDetails.put("tagName", r.get("TAG_NAME"));
                  productDetails.put("productsConfigured", productTagName.contains(r.get("TAG_NAME").toString()));
                  configuredproductDetails.put(productDetails);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Error in getting details from DB", (Throwable)var10);
      }

      return configuredproductDetails;
   }

   public static List getSelectedProducts(HttpServletRequest request) {
      List<String> configuredProducts = new ArrayList<>();
      List<String> tableList = new ArrayList<>();

      try {
         Criteria c = null;
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         DataObject dO = CommonUtil.getPersistence().get(tableList, (Criteria)null);
         JSONArray productTagList = new JSONArray(request.getParameter("selectedProductList"));
         Iterator<Row> i = dO.getRows("ADSProducts", (Criteria)null);

         while (i.hasNext()) {
            Row r = i.next();

            for (int j = 0; j < productTagList.length(); j++) {
               if (productTagList.getString(j).equalsIgnoreCase(r.get("TAG_NAME").toString())) {
                  configuredProducts.add(r.get("TAG_NAME").toString());
               }
            }
         }

         c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         dO = CommonUtil.getPersistence().get("ADSProducts", c);
         Row r = dO.getRow("ADSProducts");

         for (int jx = 0; jx < productTagList.length(); jx++) {
            if (productTagList.getString(jx).equalsIgnoreCase(r.get("TAG_NAME").toString())) {
               configuredProducts.add(r.get("TAG_NAME").toString());
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Error in updating scheduler settings into DB", (Throwable)var9);
      }

      return configuredProducts;
   }

   public static JSONArray setSchedulerSettings(HttpServletRequest request) {
      boolean saveSchedulerStatus = false;
      JSONArray integratedProducts = new JSONArray();
      Properties currentProductSchedulerDetails = new Properties();
      JSONObject currentProductStatus = new JSONObject();

      try {
         String repeatFrequency = request.getParameter("REPEAT_FREQUENCY").toString();
         String enableAutoUpdate = request.getParameter("ENABLE_UPDATE").toString();
         String notifyAdmin = request.getParameter("NOTIFY_ADMIN").toString();
         String updateSelf = request.getParameter("UPDATE_MY_SELF").toString();
         String notifyAfterUpgrade = request.getParameter("NOTIFY_AFTER_UPGRADE").toString();
         String isEmber = request.getParameter("IS_EMBER");
         List configuredProducts = getSelectedProducts(request);
         JSONArray productDetails = getSelectedProductDetails(configuredProducts.toString());
         String currentProduct = CommonUtil.getProductName();
         boolean apiSuccess = false;

         for (int i = 0; i < productDetails.length(); i++) {
            Properties schedulerDetails = new Properties();
            saveSchedulerStatus = false;
            JSONObject integratedProductNames = productDetails.getJSONObject(i);
            String productName = integratedProductNames.optString("productName", null);
            JSONObject productStatus = new JSONObject();
            productStatus.put("PRODUCT_NAME", integratedProductNames.optString("displayName", null));
            schedulerDetails.put("PRODUCT_NAME", integratedProductNames.optString("tagName", null));
            schedulerDetails.put("CONFIGURED_PRODUCTS", configuredProducts);
            if (configuredProducts.toString().contains(schedulerDetails.get("PRODUCT_NAME").toString()) || isEmber == null) {
               schedulerDetails.put("ENABLE_UPDATE", enableAutoUpdate);
               schedulerDetails.put("REPEAT_FREQUENCY", repeatFrequency);
               schedulerDetails.put("HOURS", request.getParameter("HOURS").toString());
               schedulerDetails.put("MINUTES", request.getParameter("MINUTES").toString());
               schedulerDetails.put("DAY_OF_WEEK", request.getParameter("DAY_OF_WEEK").toString());
               schedulerDetails.put("DATE_OF_MONTH", request.getParameter("DATE_OF_MONTH").toString());
               schedulerDetails.put("UPDATE_MY_SELF", updateSelf);
               schedulerDetails.put("NOTIFY_ADMIN", notifyAdmin);
               schedulerDetails.put("NOTIFY_AFTER_UPGRADE", notifyAfterUpgrade);
               if (!enableAutoUpdate.equalsIgnoreCase("true")
                  || !integratedProductNames.optString("productsConfigured").equals("true") && !currentProduct.equalsIgnoreCase(productName)) {
                  RoboUpdateUtil.updateColumnsSelfProduct(productName, false, false);
                  schedulerDetails.put("ENABLE_SCHEDULER", "false");
                  schedulerDetails.put("ENABLE_UPDATE", "false");
               } else {
                  schedulerDetails.put("ENABLE_SCHEDULER", "true");
               }

               if (!currentProduct.equalsIgnoreCase(productName) && CommonUtil.getProductParamValue("ROBO_UPDATE_TYPE") != null) {
                  try {
                     Properties params = new Properties();
                     RestAPI api = new RestAPI();
                     params.put("schedulerSettings", schedulerDetails);
                     api.execute(integratedProductNames.getLong("productID"), "SET_UPDATE_SCHEDULER", params);
                     String responseText = api.getResponseText();
                     if (responseText != null) {
                        if (responseText.equalsIgnoreCase("true")) {
                           saveSchedulerStatus = true;
                        } else if (!responseText.equalsIgnoreCase("false")) {
                           productStatus.put("EXCEPTION", getErrorMessage(responseText));
                        }
                     }

                     productStatus.put("STATUS", saveSchedulerStatus);
                     apiSuccess |= saveSchedulerStatus;
                  } catch (Exception var23) {
                     productStatus.put("EXCEPTION", getErrorMessage(var23.getMessage()));
                     logger.log(Level.INFO, var23.getMessage(), (Throwable)var23);
                  }

                  integratedProducts.put(productStatus);
               } else {
                  if (!configuredProducts.toString().contains(schedulerDetails.get("PRODUCT_NAME").toString())) {
                     schedulerDetails.put("ENABLE_SCHEDULER", "false");
                  }

                  schedulerDetails.put("PARENT_PRODUCT", "true");
                  currentProductSchedulerDetails = schedulerDetails;
                  currentProductStatus = productStatus;
               }
            }
         }

         currentProductSchedulerDetails.put("API_SUCCESS", apiSuccess);
         String response = setUpdateSchedulerSettings(currentProductSchedulerDetails);
         saveSchedulerStatus = false;
         if (!response.equalsIgnoreCase("false") && !response.equalsIgnoreCase("true")) {
            currentProductStatus.put("EXCEPTION", getErrorMessage(response));
         } else {
            saveSchedulerStatus = Boolean.valueOf(response);
            currentProductStatus.put("STATUS", saveSchedulerStatus);
         }

         integratedProducts.put(currentProductStatus);
      } catch (Exception var24) {
         logger.log(Level.INFO, "Error in updating scheduler settings into DB", (Throwable)var24);
      }

      return integratedProducts;
   }

   public static String setUpdateSchedulerSettings(Properties schedulerDetails) {
      if (schedulerDetails.get("ENABLE_UPDATE") == null) {
         return "false";
      } else {
         boolean isDBSupported = BackupDBUtil.isDBSupported();
         if (isDBSupported || schedulerDetails.get("ENABLE_UPDATE").equals("false")) {
            boolean updateTableValues = true;
            if (schedulerDetails.get("API_SUCCESS") != null) {
               updateTableValues = schedulerDetails.get("API_SUCCESS").toString().equalsIgnoreCase("true")
                  | schedulerDetails.get("ENABLE_SCHEDULER").equals("true")
                  | schedulerDetails.get("ENABLE_UPDATE").equals("false");
            }

            if (!updateTableValues) {
               return "false";
            } else {
               Long scheduleID = getUpdateScheduleID();
               SchedulerUtil.deleteScheduleRow(scheduleID);
               SchedulerUtil.createScheduleRow(scheduleID, "AutomaticDownloadSchedule", "Schedule for automatic downloads and updates");
               SchedulerUtil.createCalenderRow(scheduleID, schedulerDetails);
               SchedulerUtil.createScheduledTaskRow("AutomaticDownloadSchedule", "AutomaticDownloadTask");
               Long taskID = getUpdateTaskID();
               SchedulerUtil.createScheduledTaskRetry(scheduleID, taskID);
               SchedulerUtil.updateScheduledTask(scheduleID);

               try {
                  setRoboUpdateManager(schedulerDetails);
                  if (!schedulerDetails.get("ENABLE_SCHEDULER").equals("false") && isDBSupported) {
                     return "true";
                  }

                  setUpdateAdminStatus(false);
               } catch (Exception var6) {
                  logger.log(Level.INFO, var6.getMessage(), (Throwable)var6);
               }

               return "false";
            }
         } else {
            return BackupDBUtil.getErrorKey().equals("ads.admin.autobackup.savesettings.dbversionnotsupported")
               ? "ads.admin.autobackup.savesettings.dbversionnotsupported"
               : "ads.support.robo_update.savesettings.dbnotsupported";
         }
      }
   }

   public static void setRoboUpdateStatus(boolean status) {
      try {
         DataObject symParamDO = CommonUtil.getPersistence().get("ADSRoboUpdateManager", (Criteria)null);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getFirstRow("ADSRoboUpdateManager");
            symParamRow.set("ENABLE_UPDATE", status);
            symParamDO.updateRow(symParamRow);
            CommonUtil.getPersistence().update(symParamDO);
         }

         setUpdateAdminStatus(status);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static void setUpdateAdminStatus(boolean status) {
      try {
         int statusValue = 3;
         if (!status) {
            statusValue = 4;
         }

         SchedulerBean schedulerBean = new SchedulerBean();
         schedulerBean.setScheduledTaskAdminStatus("AutomaticDownloadSchedule", "AutomaticDownloadTask", statusValue);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static void setRoboUpdateManager(Properties schedulerDetails) {
      try {
         DataObject symParamDO = CommonUtil.getPersistence().get("ADSRoboUpdateManager", (Criteria)null);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getFirstRow("ADSRoboUpdateManager");

            for (String col : symParamRow.getColumns()) {
               if (col.equals("CONFIGURED_PRODUCTS") && schedulerDetails.get(col) != null) {
                  if (CommonUtil.getProductParamValue("ROBO_UPDATE_TYPE") != null) {
                     symParamRow.set(col, schedulerDetails.get(col).toString());
                  }
               } else if (!col.equals("RUM_ID")) {
                  if (schedulerDetails.get(col) != null) {
                     symParamRow.set(col, MetaDataUtil.convert(schedulerDetails.get(col).toString(), symParamRow.getColumnType(col)));
                  } else {
                     symParamRow.set(col, false);
                  }
               }
            }

            symParamDO.updateRow(symParamRow);
            CommonUtil.getPersistence().update(symParamDO);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getCalendarSettings() {
      Long scheduleID = null;
      JSONObject scheduleSettings = null;

      try {
         DataObject symParamDO = CommonUtil.getPersistence().get("ADSRUMScheduler", (Criteria)null);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getFirstRow("ADSRUMScheduler");
            scheduleID = (Long)symParamRow.get("SCHEDULE_ID");
            DataObject sdob = null;
            sdob = SchedulerUtil.getSchedulerSettings(scheduleID);
            scheduleSettings = new JSONObject();
            if (sdob.containsTable("Calendar")) {
               Row calRow = sdob.getFirstRow("Calendar");
               long timeOfDay = 0L;
               long hour = 0L;
               long mins = 0L;
               if (calRow.get("UNIT_OF_TIME").toString().equalsIgnoreCase("Hours")) {
                  timeOfDay = (Long)calRow.get("TIME_OF_DAY");
                  hour = timeOfDay;
                  mins = 0L;
               } else if (calRow.get("UNIT_OF_TIME").toString().equalsIgnoreCase("Minutes")) {
                  timeOfDay = (Long)calRow.get("TIME_OF_DAY");
                  hour = timeOfDay / 60L;
                  mins = timeOfDay % 60L;
               }

               String shour = String.valueOf(hour);
               String smins = String.valueOf(mins);
               String sdate = String.valueOf(calRow.get("DATE_OF_MONTH"));
               if (shour.length() == 1) {
                  shour = "0" + shour;
               }

               if (smins.length() == 1) {
                  smins = "0" + smins;
               }

               if (sdate.length() == 1) {
                  sdate = "0" + sdate;
               }

               String temp = calRow.get("REPEAT_FREQUENCY").toString();
               String repeatFrequency = temp.substring(0, 1).toUpperCase() + temp.substring(1).toLowerCase();
               scheduleSettings.put("HOURS", shour);
               scheduleSettings.put("MINUTES", smins);
               scheduleSettings.put("REPEAT_FREQUENCY", repeatFrequency);
               scheduleSettings.put("DAY_OF_WEEK", String.valueOf(calRow.get("DAY_OF_WEEK")));
               scheduleSettings.put("DATE_OF_MONTH", sdate);
            } else {
               scheduleSettings.put("HOURS", String.valueOf("-1"));
               scheduleSettings.put("MINUTES", String.valueOf("-1"));
               scheduleSettings.put("REPEAT_FREQUENCY", "Daily");
               scheduleSettings.put("DAY_OF_WEEK", String.valueOf("-1"));
               scheduleSettings.put("DATE_OF_MONTH", String.valueOf("-1"));
            }
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "Error in reading calendar setting from DB", (Throwable)var17);
      }

      return scheduleSettings;
   }

   public static String getErrorMessage(String errorMessage) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject responseObj = null;
         if (errorMessage.contains("00000006")) {
            errorMessage = rb.getString("ads.support.robo_update.savesettings.unsupportedversion");
         } else if (errorMessage.contains("00000011")) {
            errorMessage = rb.getString("ads.support.robo_update.savesettings.connectionfailed");
         } else if (errorMessage.contains("ads.support.robo_update.savesettings.dbnotsupported")
            || errorMessage.contains("ads.admin.autobackup.savesettings.dbversionnotsupported")) {
            errorMessage = rb.getString(errorMessage);
         } else if (RestAPIUtil.isAuthorizationFailed(errorMessage)) {
            errorMessage = "ads.restapi.error.user_not_authorized";
         } else {
            errorMessage = rb.getString("ads.support.robo_update.savesettings.unavailable");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return errorMessage;
   }

   public static Long getUpdateScheduleID() {
      Long scheduleID = null;

      try {
         DataObject symParamDO = CommonUtil.getPersistence().get("ADSRUMScheduler", (Criteria)null);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getFirstRow("ADSRUMScheduler");
            scheduleID = (Long)symParamRow.get("SCHEDULE_ID");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return scheduleID;
   }

   public static Long getUpdateTaskID() {
      Long scheduleID = getUpdateScheduleID();
      Long taskID = null;
      Row symParamRow = null;

      try {
         Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleID, 0);
         DataObject symParamDO = CommonUtil.getPersistence().get("Task_Input", c);
         if (!symParamDO.isEmpty()) {
            symParamRow = symParamDO.getRow("Task_Input");
            taskID = (Long)symParamRow.get("TASK_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return taskID;
   }

   public static boolean isRUMAuditAvailable() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSRUMAudit", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSRUMAudit", c);
         if (!dObj.isEmpty()) {
            return true;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return false;
   }

   public static JSONArray getRecentUpdateDetails() {
      JSONArray updateDetails = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSRUMAudit", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSRUMAudit", c);
         if (!dObj.isEmpty()) {
            Iterator i = dObj.getRows("ADSRUMAudit", c);

            while (i.hasNext()) {
               JSONObject updateAuditDetails = new JSONObject();
               Row r = (Row)i.next();
               updateAuditDetails.put("VERSION", r.get("VERSION"));
               updateAuditDetails.put("BUILD_NO", r.get("BUILD_NO"));
               updateAuditDetails.put("UPDATED_TIME", r.get("UPDATED_TIME"));
               updateAuditDetails.put("STATUS", r.get("STATUS"));
               if ((Boolean)r.get("STATUS")) {
                  updateAuditDetails.put("STATUS_MESSAGE", "ads.support.robo_update.patch.status_success");
               } else {
                  updateAuditDetails.put("STATUS_MESSAGE", "ads.support.robo_update.patch.status_failed");
               }

               if (!i.hasNext() && updateDetails.length() == 0) {
                  updateAuditDetails.put("NO_OF_ENTRIES", "SINGLE");
               }

               updateDetails.put(updateAuditDetails);
            }

            updateDetails = JSONUtil.sortJSONArray(updateDetails, "BUILD_NO");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in updating audit values into DB", (Throwable)var6);
      }

      return updateDetails;
   }

   public static JSONArray getUpdateHistoryList(JSONObject dateFormat) {
      JSONArray updateHistoryList = new JSONArray();
      JSONObject updateHistory = new JSONObject();

      try {
         JSONArray updateDetails = getRecentUpdateDetails();
         updateHistory.put("TAG_NAME", CommonUtil.getProductTagName());
         updateHistory.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
         JSONObject schedulerSettings = getSchedulerSettings();
         updateHistory.put("SCHEDULER_SETTINGS", schedulerSettings);
         updateHistory.put("CALENDAR_SETTINGS", getCalendarSettings());
         updateHistory.put("MAIL_CONFIG", MailHandler.isMailConfigured());
         String configuredTimeZone = TimeUtil.getConfiguredTimeZone();
         Calendar calendar = Calendar.getInstance();
         if (schedulerSettings.getBoolean("ENABLE_UPDATE")) {
            String scheduleTime = String.valueOf(SchedulerUtil.getScheduleTime(getUpdateScheduleID()));
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
            calendar.setTime(sdf.parse(scheduleTime));
            scheduleTime = TimeUtil.convertToTimeZone(configuredTimeZone, calendar.getTime(), dateFormat);
            updateHistory.put("SCHEDULE_TIME", scheduleTime);
         }

         if (updateDetails != null && updateDetails.length() != 0) {
            for (int i = 0; i < updateDetails.length(); i++) {
               JSONObject jsonUpdateDetails = updateDetails.getJSONObject(i);
               updateHistory.put("BUILD_NO", jsonUpdateDetails.getLong("BUILD_NO"));
               SimpleDateFormat sdf = new SimpleDateFormat("d MMMMM yyyy HH:mm:ss");
               Date date = new Date(jsonUpdateDetails.getLong("UPDATED_TIME"));
               String updatedTime = date.toString();

               try {
                  calendar.setTime(sdf.parse(updatedTime));
               } catch (ParseException var13) {
                  logger.log(Level.FINE, " ", (Throwable)var13);
               }

               updateHistory.put("UPDATE_TIME", TimeUtil.convertToTimeZone(configuredTimeZone, date, dateFormat));
               updateHistory.put("STATUS", jsonUpdateDetails.optString("STATUS_MESSAGE", null));
               updateHistory.put("VERSION", jsonUpdateDetails.optString("VERSION", null));
               if (jsonUpdateDetails.has("NO_OF_ENTRIES")) {
                  updateHistory.put("NO_OF_ENTRIES", jsonUpdateDetails.optString("NO_OF_ENTRIES", null));
               }

               updateHistoryList.put(updateHistory);
               updateHistory = new JSONObject();
               updateHistory.put("PRODUCT_NAME", "");
            }
         } else {
            updateHistory.put("STATUS", "ads.support.robo_update.patch.status_nodata");
            updateHistoryList.put(updateHistory);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, " ", (Throwable)var14);
      }

      return updateHistoryList;
   }

   public static JSONArray getAllUpdateHistory(HttpServletRequest request) {
      int j = 0;
      int k = 1;
      JSONArray updateHistoryList = new JSONArray();
      JSONArray jsonHistory = new JSONArray();
      String errorMessage = null;
      String isSelf = request.getParameter("IS_SELF");
      Long productID = 0L;

      try {
         JSONObject productDetails = null;
         if (request.getParameter("PRODUCT_DETAILS") != null && request.getParameter("PRODUCT_DETAILS").length() >= 0) {
            productDetails = new JSONObject(request.getParameter("PRODUCT_DETAILS"));
         }

         String productToRefresh = productDetails != null ? productDetails.getJSONObject("SCHEDULER_SETTINGS").get("CONFIGURED_PRODUCTS").toString() : null;
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         new JSONObject();
         if (productToRefresh == null || productToRefresh.contains(CommonUtil.getProductTagName())) {
            JSONObject dateTimeFormat = PersonalizeHandler.getDateTimeFormat(request);
            Locale locale = I18NUtil.getLocale(request);
            dateTimeFormat.put("LOCALE", locale);
            updateHistoryList = getUpdateHistoryList(dateTimeFormat);
            JSONObject history = updateHistoryList.getJSONObject(0);
            if (history.has("STATUS") && history.get("STATUS").toString().equals("ads.support.robo_update.patch.status_nodata")) {
               j++;
            }
         }

         if (CommonUtil.getProductParamValue("ROBO_UPDATE_TYPE") != null && isSelf == null) {
            List<String> tableList = new ArrayList<>();
            Criteria c = null;
            tableList.add("ADSProducts");
            tableList.add("ADSProductDetails");
            DataObject dO = CommonUtil.getPersistence().get(tableList, (Criteria)null);
            Iterator i = dO.getRows("ADSProducts", (Criteria)null);

            while (i.hasNext()) {
               JSONObject var23 = new JSONObject();
               Row r = (Row)i.next();
               productID = (Long)r.get("PRODUCT_ID");
               if (productToRefresh == null || productToRefresh.contains(CommonUtil.getProductTagName(productID))) {
                  k++;
                  if (RestAPIUtil.checkApiExists(productID, "GET_UPDATE_DETAILS")) {
                     try {
                        errorMessage = null;
                        Properties params = new Properties();
                        RestAPI api = new RestAPI();
                        api.execute(productID, "GET_UPDATE_DETAILS", params);
                        jsonHistory = new JSONArray(api.getResponseText());
                        var23 = jsonHistory.getJSONObject(0);
                        if (var23.has("STATUS") && var23.get("STATUS").toString().equals("ads.support.robo_update.patch.status_nodata")) {
                           j++;
                        }

                        if (!var23.has("PRODUCT_NAME") && var23.has("ERROR_CODE")) {
                           var23.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productID));
                           errorMessage = var23.optString("ERROR_CODE", null);
                           var23.put("STATUS", constructErrorMessage(errorMessage));
                        }
                     } catch (Exception var19) {
                        errorMessage = var19.getMessage();
                        var23.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productID));
                        var23.put("STATUS", constructErrorMessage(errorMessage));
                     }

                     if (errorMessage != null && (errorMessage.contains("00000006") || errorMessage.contains("HTTP response code: 400"))) {
                        j++;
                     } else {
                        jsonHistory.put(0, var23);
                        updateHistoryList = JSONUtil.concatJSONArray(updateHistoryList, jsonHistory);
                     }
                  } else {
                     j++;
                  }
               }
            }
         }

         if (productToRefresh == null) {
            if (j == k) {
               updateHistoryList.put(true);
            } else {
               updateHistoryList.put(false);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, " ", (Throwable)var20);
      }

      return updateHistoryList;
   }

   private static String constructErrorMessage(String errorMessage) {
      try {
         JSONObject responseObj = null;
         if (errorMessage.contains("00000006") || errorMessage.contains("HTTP response code: 400")) {
            errorMessage = "ads.support.robo_update.error.unsupportedversion";
         } else if (errorMessage.contains("00000011")) {
            errorMessage = "ads.support.robo_update.error.connectionfailed";
         } else if (RestAPIUtil.isAuthorizationFailed(errorMessage)) {
            errorMessage = "ads.restapi.error.user_not_authorized";
         } else {
            errorMessage = "ads.support.robo_update.error.unavailable";
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return errorMessage;
   }

   public static void setPatchFolderPermission() throws Exception {
      String command = null;
      String params = null;
      File patch = new File(RoboUpdateUtil.createFolder("\\Patch"));
      String patchFolder = patch.getAbsolutePath();

      try {
         if (!patch.exists()) {
            command = "cmd";
            params = "/c mkdir '" + patchFolder + "'";
            ProcessUtil.execute(true, command, params);
         }

         String icacls = System.getenv("WINDIR") + File.separator + "system32\\icacls.exe";
         File icaclsExe = new File(icacls);
         String cacls = System.getenv("WINDIR") + File.separator + "system32\\cacls.exe";
         File caclsExe = new File(cacls);
         if (icaclsExe.exists()) {
            params = "'" + patchFolder + "' /grant *S-1-5-11:(NP)(RX)";
            ProcessUtil.execute(true, icacls, params);
            params = "'" + patchFolder + "' /T /grant:r *S-1-5-11:(OI)(CI)F";
            ProcessUtil.execute(true, icacls, params);
            params = "'" + patchFolder + "' /T /C /grant *S-1-5-11:(OI)(CI)(F)";
            ProcessUtil.execute(true, icacls, params);
         } else if (caclsExe.exists()) {
            File convertSID = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "ConvertSIDTOAccountName.exe");
            command = convertSID.getAbsolutePath();
            String accountName = ProcessUtil.execute(command);
            if (accountName != null) {
               params = "'" + patchFolder + "' /E /G " + accountName + ":R";
               ProcessUtil.execute(true, cacls, params);
               params = "'" + patchFolder + "' /E /T /C /G " + accountName + ":F";
               ProcessUtil.execute(true, cacls, params);
            }
         }
      } catch (Exception var10) {
         throw var10;
      }
   }
}
