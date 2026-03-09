package com.manageengine.ads.fw.feedback;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.license.promotion.LicensePromotionHandler;
import com.manageengine.ads.fw.promotion.PromotionHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.SocketException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.StringTokenizer;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class FeedbackUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void updateFeedbackParams(JSONObject params) {
      try {
         if (params.optBoolean("UPDATE_REMINDER")) {
            params.remove("UPDATE_REMINDER");
            updateAlertSettings(params);
            return;
         }

         Iterator iterator = params.keys();

         while (iterator.hasNext()) {
            String paramName = (String)iterator.next();
            String paramValue = (String)params.get(paramName);
            Criteria cr = new Criteria(Column.getColumn("ADSFeedbackParams", "PARAM_NAME"), paramName, 0);
            DataObject paramDO = CommonUtil.getPersistence().get("ADSFeedbackParams", cr);
            if (!paramDO.isEmpty()) {
               Row r = paramDO.getFirstRow("ADSFeedbackParams");
               r.set("PARAM_VALUE", paramValue);
               paramDO.updateRow(r);
               CommonUtil.getPersistence().update(paramDO);
            } else {
               Row r = new Row("ADSFeedbackParams");
               r.set("PARAM_NAME", paramName);
               r.set("PARAM_VALUE", paramValue);
               paramDO.addRow(r);
               CommonUtil.getPersistence().add(paramDO);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while setting feedback params: ", (Throwable)var7);
      }
   }

   public static void updateAlertSettings(JSONObject params) {
      try {
         String alertName = params.optString("ALERT_NAME");
         Criteria cr = new Criteria(Column.getColumn("ADSFeedbackAlerts", "ALERT_NAME"), alertName, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackAlerts", cr);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("ADSFeedbackAlerts");
            Iterator iter = params.keys();

            while (iter.hasNext()) {
               String key = (String)iter.next();
               r.set(key, params.get(key));
            }

            dO.updateRow(r);
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while updating feedback alert settings: ", (Throwable)var7);
      }
   }

   public static JSONObject getFeedbackParams() {
      return getFeedbackParams(null);
   }

   public static JSONObject getFeedbackParams(String[] paramNames) {
      JSONObject params = new JSONObject();

      try {
         Criteria criteria = null;
         if (paramNames != null && paramNames.length > 0) {
            criteria = new Criteria(Column.getColumn("ADSFeedbackParams", "PARAM_NAME"), paramNames, 8);
         }

         Iterator iterator = DBUtil.getRows("ADSFeedbackParams", criteria);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            params.put((String)row.get("PARAM_NAME"), (String)row.get("PARAM_VALUE"));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in getFeedBackParamValue::" + var5.getMessage(), (Throwable)var5);
      }

      return params;
   }

   public static JSONObject getFeedbackStatus() {
      JSONObject feedbackStatus = new JSONObject();

      try {
         JSONObject feedbackParams = getFeedbackParams();
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         boolean isConnectionAvailable = checkConnection(feedbackParams.optString("SUPPORT_FORM_URL", null));
         if (feedbackParams.optString("DISABLE_FOOTER_FORMS").equalsIgnoreCase("true") || !isConnectionAvailable) {
            feedbackStatus.put("IS_CONNECTION_AVAILABLE", false);
            logger.log(Level.INFO, "Connection to site cannot be established. Feedback disabled");
            return feedbackStatus;
         }

         Long rejectInterval = Long.valueOf(feedbackParams.optString("REMINDER_DAYS", "10"));
         boolean isTrial = licenseDetails.optString("LICENSE_TYPE_CODE").equals("T");
         boolean showRating = !feedbackParams.has("DISABLE_RATING") || !Boolean.parseBoolean(feedbackParams.optString("DISABLE_RATING", null));
         boolean isRated = false;
         Long todayTime = System.currentTimeMillis();
         if (showRating) {
            if (feedbackParams.has("IS_RATED") && Boolean.parseBoolean(feedbackParams.optString("IS_RATED", null))) {
               isRated = true;
            } else {
               Long productRatingLaterTime = Long.parseLong(feedbackParams.optString("PRODUCT_RATING_LATER_TIME", "0"));
               if (todayTime >= productRatingLaterTime) {
                  isRated = false;
               } else {
                  isRated = true;
               }
            }
         }

         String className = CommonUtil.getProductParamValue("FEEDBACK_CUSTOM_FIELDS_PROVIDER");
         ADSFeedbackProvider provider = className != null ? (ADSFeedbackProvider)Class.forName(className).newInstance() : new ADSFeedbackProvider();
         if (CommonUtil.isDemo()) {
            feedbackStatus.put("SHOW_ALERT", true);
            feedbackStatus.put("ALERT_NAME", "DEMO_ALERT");
            feedbackStatus.put("IS_CONNECTION_AVAILABLE", isConnectionAvailable);
            feedbackStatus.put("IS_TRIAL", true);
            feedbackStatus.put("SUPPORT_FORM_URL", feedbackParams.optString("SUPPORT_FORM_URL", ""));
            feedbackStatus.put("POPUP_STATE", feedbackParams.optString("POPUP_STATE", "2"));
            feedbackStatus.put("DD_OPTIONS", getDDoptions(true));
            feedbackStatus.put("SHOW_ATTACH_LOGS", "0");
            feedbackStatus.put("SHOW_RATING", showRating);
            feedbackStatus.put("PRODUCT_NAME", CommonUtil.getProductName());
            logger.log(Level.FINE, "Demo feedback");
            return feedbackStatus;
         }

         if (isTrial) {
            Long evalPeriod = Long.valueOf(feedbackParams.optString("EVALUATION_PERIOD", "30"));
            int phaseCount = Integer.valueOf(feedbackParams.optString("PHASE_COUNT", null));

            for (int i = 1; i <= phaseCount; i++) {
               feedbackStatus = getCurrentPhaseStatus(feedbackParams, "PHASE" + i);
               Long evalDays = feedbackParams.has("PHASE" + i + "_EVAL_DAYS") ? Long.valueOf(feedbackParams.optString("PHASE" + i + "_EVAL_DAYS", null)) : null;
               Long evalDaysStart = null;
               Long evalDaysEnd = null;
               Long daysToExpire = licenseDetails.getLong("DAYS_TO_EXPIRE");
               Boolean isRange = false;
               if (evalDays == null) {
                  evalDaysStart = Long.valueOf(feedbackParams.optString("PHASE" + i + "_EVAL_DAYS_START", null));
                  evalDaysEnd = Long.valueOf(feedbackParams.optString("PHASE" + i + "_EVAL_DAYS_END", null));
                  isRange = true;
               } else {
                  daysToExpire = evalDays > 0L ? daysToExpire : evalPeriod - daysToExpire;
                  logger.log(Level.FINE, "fixed days:" + daysToExpire);
               }

               if ((
                     evalDays != null && daysToExpire >= evalPeriod - Math.abs(evalDays)
                        || isRange && daysToExpire <= evalDaysStart && daysToExpire >= evalDaysEnd
                  )
                  && feedbackStatus.has("ALERT_STATUS")) {
                  JSONObject alertDetails = getAlertSettings(feedbackStatus.optString("ALERT_NAME", null));
                  Long showAlertLaterTime = alertDetails.optLong("REMINDER_TIME", 0L);
                  if (feedbackStatus.getInt("ALERT_STATUS") != 0 || todayTime >= showAlertLaterTime) {
                     feedbackStatus.put("SHOW_ALERT", true);
                     logger.log(Level.INFO, "Feedback Alert");
                  } else if (showRating && !isRated && provider.showRateUsAlert(isTrial)) {
                     feedbackStatus.put("SHOW_ALERT", true);
                     feedbackStatus.put("ALERT_NAME", "RATEUS_ALERT");
                     logger.log(Level.INFO, "Rate Us Alert");
                  } else {
                     feedbackStatus.put("SHOW_ALERT", false);
                  }

                  feedbackStatus.put("IS_CONNECTION_AVAILABLE", isConnectionAvailable);
                  feedbackStatus.put("CC_ADDRESS", feedbackParams.optString("CC_ADDRESS", ""));
                  feedbackStatus.put("PRODUCT_LIC_NAME", feedbackParams.optString("PRODUCT_LIC_NAME", ""));
                  feedbackStatus.put("IS_TRIAL", isTrial);
                  feedbackStatus.put("SUPPORT_FORM_URL", feedbackParams.optString("SUPPORT_FORM_URL", ""));
                  feedbackStatus.put("DD_OPTIONS", getDDoptions(isTrial));
                  feedbackStatus.put("SHOW_ATTACH_LOGS", feedbackParams.optString("SHOW_ATTACH_LOGS", "1"));
                  feedbackStatus.put("SHOW_RATING", showRating);
                  feedbackStatus.put("PRODUCT_NAME", CommonUtil.getProductName());
                  logger.log(Level.FINE, "Feedback Status: ", feedbackStatus.toString());
                  return feedbackStatus;
               }
            }
         } else if (licenseDetails.optString("LICENSE_TYPE_CODE").equals("R")
            && !getAlertSettings("HELP_ALERT").getBoolean("IS_TRIAL_ALERT")
            && getAlertStatus("HELP_ALERT")) {
            feedbackStatus.put("SHOW_ALERT", true);
            feedbackStatus.put("ALERT_NAME", "HELP_ALERT");
            logger.log(Level.INFO, "Implementation help Alert");
         } else if (LicensePromotionHandler.isPromotionEnabled()) {
            Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cri);
            JSONObject promotionComponents = new JSONObject();
            if (!dO.isEmpty()) {
               JSONObject promotionDetails = JSONUtil.getTableDataAsJSON(dO, "ADSLicPromotionSettings", "PRIORITY");
               Iterator iter = promotionDetails.keys();

               while (iter.hasNext()) {
                  String key = (String)iter.next();
                  JSONObject currentRow = promotionDetails.getJSONObject(key);
                  promotionComponents.put(CommonUtil.getProductTagName(currentRow.getLong("PRODUCT_ID")), currentRow.getLong("PRODUCT_ID"));
               }
            }

            if (promotionComponents.length() != 0) {
               feedbackStatus.put("PROMOTION_COMPONENTS", promotionComponents);
               feedbackStatus.put("SHOW_ALERT", true);
               feedbackStatus.put("ALERT_NAME", "PROMOTION_ALERT");
               logger.log(Level.INFO, "Free Subscription Alert");
            }

            String parentApp = CommonUtil.getParentAppName();
            if (!CommonUtil.isParentProduct() && !CommonUtil.isProductIntegrated(parentApp)) {
               feedbackStatus.put("HAS_PARENT_APP", false);
            } else {
               feedbackStatus.put("HAS_PARENT_APP", true);
            }
         }

         if (!feedbackStatus.optBoolean("SHOW_ALERT") && showRating && !isRated && provider.showRateUsAlert(isTrial)) {
            feedbackStatus.put("SHOW_ALERT", true);
            feedbackStatus.put("ALERT_NAME", "RATEUS_ALERT");
            logger.log(Level.INFO, "Rate Us Alert");
         }

         isTrial = licenseDetails.optString("LICENSE_TYPE_CODE").equals("F") || isTrial;
         JSONObject alertDetails = feedbackStatus.has("ALERT_NAME") ? getAlertSettings(feedbackStatus.optString("ALERT_NAME", null)) : new JSONObject();
         feedbackStatus.put("IS_CONNECTION_AVAILABLE", isConnectionAvailable);
         feedbackStatus.put("IS_TRIAL", isTrial);
         feedbackStatus.put("DD_OPTIONS", getDDoptions(isTrial));
         feedbackStatus.put("CC_ADDRESS", feedbackParams.optString("CC_ADDRESS", ""));
         feedbackStatus.put("PRODUCT_LIC_NAME", feedbackParams.optString("PRODUCT_LIC_NAME", ""));
         feedbackStatus.put("SUPPORT_FORM_URL", feedbackParams.optString("SUPPORT_FORM_URL", ""));
         feedbackStatus.put("POPUP_STATE", alertDetails.optInt("POPUP_STATE", -1));
         feedbackStatus.put("SHOW_ATTACH_LOGS", feedbackParams.optString("SHOW_ATTACH_LOGS", "1"));
         feedbackStatus.put("SHOW_RATING", showRating);
         feedbackStatus.put("PRODUCT_NAME", CommonUtil.getProductName());
      } catch (Exception var21) {
         logger.log(Level.INFO, "Exception while getting feedbacksettings: ", (Throwable)var21);
      }

      return feedbackStatus;
   }

   public static JSONObject getFeedbackForms() {
      JSONObject formDetails = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackForms", (Criteria)null);
         JSONObject formObj = JSONUtil.getTableDataAsJSON(dO, "ADSFeedbackForms", "FORM_NAME");
         Iterator iter = formObj.keys();

         while (iter.hasNext()) {
            String key = (String)iter.next();
            JSONObject currentRow = formObj.getJSONObject(key);
            Long formId = currentRow.getLong("FORM_ID");
            SelectQuery query = new SelectQueryImpl(Table.getTable("ADSFeedbackFields"));
            Column fields = Column.getColumn("ADSFeedbackFields", "*");
            Column mapping = Column.getColumn("ADSFeedbackFormsvsFields", "*");
            ArrayList colList = new ArrayList();
            colList.add(fields);
            colList.add(mapping);
            query.addSelectColumns(colList);
            query.addJoin(
               new Join(Table.getTable("ADSFeedbackFields"), Table.getTable("ADSFeedbackFormsvsFields"), new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2)
            );
            Criteria cr = new Criteria(Column.getColumn("ADSFeedbackFormsvsFields", "FORM_ID"), formId, 0);
            query.addSortColumn(new SortColumn(Column.getColumn("ADSFeedbackFormsvsFields", "PRIORITY"), true));
            query.setCriteria(cr);
            DataObject dObj = CommonUtil.getPersistence().get(query);
            JSONObject singleFormDetails = new JSONObject();
            if (!dObj.isEmpty()) {
               JSONArray fieldList = new JSONArray();
               Iterator iterator = dObj.getRows("ADSFeedbackFields");

               while (iterator.hasNext()) {
                  JSONObject fieldData = new JSONObject();
                  Row r = (Row)iterator.next();
                  Criteria cri = new Criteria(Column.getColumn("ADSFeedbackFormsvsFields", "FIELD_ID"), r.get("FIELD_ID"), 0);
                  Row mapRow = dObj.getRow("ADSFeedbackFormsvsFields", cri);
                  Boolean isMandatory = mapRow.get("IS_MANDATORY") != null && (Boolean)mapRow.get("IS_MANDATORY");
                  fieldData.put("FIELD_NAME", r.get("FIELD_NAME"));
                  fieldData.put("IS_MANDATORY", isMandatory);
                  fieldList.put(fieldData);
               }

               singleFormDetails.put("FORM_FIELDS", fieldList);
            }

            if (currentRow.has("FORM_ORDER") && !currentRow.optString("FORM_ORDER").equals("")) {
               StringTokenizer st = new StringTokenizer(currentRow.optString("FORM_ORDER"), ",");
               JSONArray formArray = new JSONArray();

               while (st.hasMoreTokens()) {
                  formArray.put(st.nextToken());
               }

               singleFormDetails.put("FORM_ORDER", formArray);
            }

            if (currentRow.has("SUCCESS_STATUS")) {
               singleFormDetails.put("SUCCESS_STATUS", currentRow.optString("SUCCESS_STATUS"));
            }

            if (CommonUtil.isDemo() && currentRow.has("DEMO_MAIL_SUBJECT")) {
               singleFormDetails.put("MAIL_SUBJECT", currentRow.optString("DEMO_MAIL_SUBJECT"));
            } else if (currentRow.has("MAIL_SUBJECT")) {
               singleFormDetails.put("MAIL_SUBJECT", currentRow.optString("MAIL_SUBJECT"));
            }

            singleFormDetails.put("FORM_NAME", currentRow.optString("FORM_NAME", null));
            formDetails.put(currentRow.optString("FORM_NAME"), singleFormDetails);
            logger.log(Level.FINE, "Form Details: ", formDetails.toString());
         }
      } catch (Exception var21) {
         logger.log(Level.INFO, "Exception while getting feedback form details: ", (Throwable)var21);
      }

      return formDetails;
   }

   public static JSONObject getFeedbackFormComplianceDetails() {
      JSONObject complianceDetails = new JSONObject();
      JSONArray complianceDetailsList = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String complianceTable = "ADSFeedbackFormComplianceDetails";
         Iterator iter = DBUtil.getRows(complianceTable, "PRIORITY_ID", true);
         JSONObject complianceObj = null;

         while (iter != null && iter.hasNext()) {
            Row complianceRow = (Row)iter.next();
            complianceObj = new JSONObject();
            complianceObj.put("ICON_NAME", complianceRow.get("ICN_CLASS_NAME").toString());
            complianceObj.put("TITLE_NAME", rb.getString(complianceRow.get("TITLE").toString()));
            complianceObj.put("DESCRIPTION", rb.getString(complianceRow.get("DESCRIPTION").toString()));
            complianceObj.put("URL", complianceRow.get("URL"));
            complianceDetailsList.put(complianceObj);
         }

         complianceDetails.put("COMPLIANCE_LIST", complianceDetailsList);
         complianceDetails.put("COMPLIANCE_TITLE", MessageFormat.format(rb.getString("ads.feedback.compliance.title"), CommonUtil.getProductDisplayName()));
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while getting Compliance details: ", (Throwable)var7);
      }

      return complianceDetails;
   }

   private static JSONObject getCurrentPhaseStatus(JSONObject feedbackParams, String phase) {
      JSONObject status = new JSONObject();

      try {
         String phaseAlerts = feedbackParams.optString(phase + "_ALERTS", null);
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackAlerts", (Criteria)null);
         JSONObject alertDetails = JSONUtil.getTableDataAsJSON(dO, "ADSFeedbackAlerts", "ALERT_NAME");
         StringTokenizer st = new StringTokenizer(phaseAlerts, ",");
         List<String> alertList = new ArrayList<>();

         while (st.hasMoreTokens()) {
            alertList.add(st.nextToken());
         }

         for (String alert : alertList) {
            JSONObject currentAlert = alertDetails.getJSONObject(alert);
            int alertStatus = currentAlert.getInt("STATUS");
            if (alertStatus != -1) {
               status.put("ALERT_STATUS", alertStatus);
               status.put("ALERT_NAME", alert);
               status.put("POPUP_STATE", currentAlert.getInt("POPUP_STATE"));
               return status;
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception while getting phase status: ", (Throwable)var12);
      }

      return status;
   }

   public static boolean checkConnection(String site) throws SocketException {
      boolean connectivity;
      try {
         if (System.getProperty("DENY_INTERNET_ACCESS").equalsIgnoreCase("true")) {
            return false;
         }

         URL url = new URL(site);
         URLConnection conn = ADSURLConnection.openADSURLConnectionWithProxy(url, true);
         conn.connect();
         connectivity = true;
      } catch (Exception var4) {
         connectivity = false;
      }

      return connectivity;
   }

   public static JSONObject getCustomFields() {
      JSONObject fields = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSFeedbackFields", "IS_CUSTOM_FIELD"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackFields", cri);
         new JSONObject();
         String className = CommonUtil.getProductParamValue("FEEDBACK_CUSTOM_FIELDS_PROVIDER");
         ADSFeedbackProvider provider = className != null ? (ADSFeedbackProvider)Class.forName(className).newInstance() : new ADSFeedbackProvider();
         JSONObject customValues = provider.getCustomFieldValues();
         if (!dO.isEmpty()) {
            JSONArray hiddenFields = new JSONArray();
            JSONArray textFields = new JSONArray();

            for (Iterator iterator = dO.getRows("ADSFeedbackFields"); iterator.hasNext(); new JSONObject()) {
               JSONObject fieldVals = new JSONObject();
               Row r = (Row)iterator.next();
               String type = (String)r.get("FIELD_TYPE");
               if (type.equalsIgnoreCase("hidden")) {
                  fieldVals.put("FIELD_NAME", r.get("FIELD_PLACEHOLDER"));
                  fieldVals.put("FIELD_ID", r.get("FIELD_NAME"));
                  if (customValues.length() != 0) {
                     fieldVals.put("FIELD_VALUE", customValues.optString((String)r.get("FIELD_NAME"), null));
                  }

                  hiddenFields.put(fieldVals);
               } else if (type.equalsIgnoreCase("text")) {
                  fieldVals.put("FIELD_NAME", r.get("FIELD_PLACEHOLDER"));
                  fieldVals.put("FIELD_ID", r.get("FIELD_NAME"));
                  textFields.put(fieldVals);
               }
            }

            fields.put("HIDDEN_FIELDS", hiddenFields);
            fields.put("TEXT_FIELDS", textFields);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception while getting custom fields: ", (Throwable)var12);
      }

      return fields;
   }

   public static JSONObject getFeedbackProductDetails() {
      JSONObject productDetails = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence().get(Arrays.asList("ADSProducts", "ADSProductDetails"), Arrays.asList("ADSProductDetails"), null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSProducts");

            while (it.hasNext()) {
               JSONObject settings = new JSONObject();
               Row row = (Row)it.next();
               if (CommonUtil.isProductActivated((Long)row.get("PRODUCT_ID"))) {
                  for (String col : row.getColumns()) {
                     if (row.get(col) != null) {
                        settings.put(col, row.get(col));
                     }
                  }

                  Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), row.get("PRODUCT_ID"), 0);
                  Row r = obj.getRow("ADSProductDetails", c);
                  if (r != null) {
                     for (String colx : r.getColumns()) {
                        if (!colx.equals("HOST") && !colx.equals("PORT") && !colx.equals("SEQUENCE_ID") && r.get(colx) != null) {
                           settings.put(colx, r.get(colx));
                        }
                     }

                     settings.put("IS_INTEGRATED", true);
                  }

                  String key = (String)row.get("TAG_NAME");
                  productDetails.put(key.toString(), settings);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception while getting product details for feedback: ", (Throwable)var11);
      }

      return productDetails;
   }

   public static String getFeedbackTrackingStatus() {
      JSONObject feedbackDetails = new JSONObject();

      try {
         HashMap<Integer, String> status = new HashMap<>();
         status.put(-1, "Submitted");
         status.put(0, "Cancelled");
         status.put(1, "Idle");
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackAlerts", (Criteria)null);
         JSONArray feedbackAlerts = JSONUtil.getTableDataAsJSON(dO, "ADSFeedbackAlerts");

         for (int i = 0; i < feedbackAlerts.length(); i++) {
            JSONObject alertDetails = feedbackAlerts.getJSONObject(i);
            String alertName = alertDetails.optString("ALERT_NAME", null);
            String alertStatus = status.get(alertDetails.getInt("STATUS"));
            feedbackDetails.put(alertName, alertStatus);
         }

         feedbackDetails.put("WEB_NOTIFICATION", PromotionHandler.getPromotionAudit());
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception while getting feedback tracking status: ", (Throwable)var8);
      }

      return feedbackDetails.toString();
   }

   public static boolean getAlertStatus(String alertName) {
      try {
         JSONObject alertDetails = getAlertSettings(alertName);
         Integer status = alertDetails.optInt("STATUS");
         if (status == -1) {
            return false;
         }

         Long todayTime = System.currentTimeMillis();
         Long scheduledTime = alertDetails.optLong("REMINDER_TIME", 0L);
         Long endTime = alertDetails.optLong("END_TIME", 0L);
         if (endTime == 0L && alertDetails.has("DURATION")) {
            Long resetInterval = TimeUnit.DAYS.toMillis(alertDetails.getLong("DURATION"));
            endTime = System.currentTimeMillis() + resetInterval;
            alertDetails.put("END_TIME", endTime);
            updateAlertSettings(alertDetails);
         }

         if (todayTime > endTime && endTime != 0L) {
            alertDetails.put("STATUS", -1);
            alertDetails.put("SHOW_DD", false);
            updateAlertSettings(alertDetails);
            return false;
         }

         if (status == 0 && scheduledTime <= todayTime) {
            alertDetails.put("STATUS", 1);
            alertDetails.put("REMINDER_TIME", 0L);
            updateAlertSettings(alertDetails);
            return true;
         }

         if (status == 1) {
            return true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exeption while getting alert status: ", (Throwable)var7);
      }

      return false;
   }

   public static JSONObject getAlertSettings(String alertName) {
      JSONObject alertDetails = new JSONObject();

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSFeedbackAlerts", "ALERT_NAME"), alertName, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackAlerts", cr);
         if (!dO.isEmpty()) {
            alertDetails = JSONUtil.getTableFirstRowAsJSON(dO, "ADSFeedbackAlerts");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while getting alert settings: ", (Throwable)var4);
      }

      return alertDetails;
   }

   public static JSONArray getDDoptions(boolean isTrial) throws Exception {
      JSONArray options = new JSONArray();

      try {
         String className = CommonUtil.getProductParamValue("FEEDBACK_CUSTOM_FIELDS_PROVIDER");
         ADSFeedbackProvider provider = className != null ? (ADSFeedbackProvider)Class.forName(className).newInstance() : new ADSFeedbackProvider();
         boolean includeAdminFeedbackParams = provider.includeAdminFeedbackParams(UserHandler.isAdmin());
         Criteria cr = new Criteria(Column.getColumn("ADSFeedbackAlerts", "IS_TRIAL_ALERT"), isTrial, 0);
         cr = cr.and(new Criteria(Column.getColumn("ADSFeedbackAlerts", "SHOW_DD"), true, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSFeedbackAlerts", cr);
         if (!dO.isEmpty()) {
            Iterator iter = dO.getRows("ADSFeedbackAlerts");

            while (iter.hasNext()) {
               Row r = (Row)iter.next();
               String alertName = (String)r.get("ALERT_NAME");
               if (includeAdminFeedbackParams || !alertName.equals("QUOTE_ALERT") && !alertName.equals("EXTEND_TRIAL_ALERT")) {
                  options.put(alertName);
               }
            }
         }

         if (!UserHandler.isAdmin()) {
            for (int i = 0; i < options.length(); i++) {
               if (options.getString(i).equals("QUOTE_ALERT") || options.getString(i).equals("EXTEND_TRIAL_ALERT")) {
                  options.remove(i);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception while getting feedback DD Options: ", (Throwable)var10);
      }

      return options;
   }

   public static String getLicenseComponentDetails(HttpServletRequest request) {
      String componentData = null;

      try {
         StringBuilder data = new StringBuilder();
         if (CommonUtil.isParentProduct()) {
            JSONObject productDetails = JumpToHandler.getProductSettingsWOC(request);
            Iterator<String> iter = productDetails.keys();

            while (iter.hasNext()) {
               String key = iter.next();
               JSONObject productData = productDetails.getJSONObject(key);
               Long productID = productData.getLong("PRODUCT_ID");
               String licData = buildComponentData(productID, request);
               if (licData.length() != 0) {
                  data.append(productData.optString("PRODUCT_NAME", null) + ":\n" + licData + "\n");
               }
            }
         } else {
            data.append(CommonUtil.getProductName() + ":\n" + buildComponentData(CommonUtil.getProductId(), request));
         }

         componentData = data.toString();
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception while getting license component details for feedback forms: ", (Throwable)var9);
      }

      return componentData;
   }

   private static String buildComponentData(Long productID, HttpServletRequest request) {
      String componentTable = "ADSFeedbackLicenseComponents";
      StringBuilder data = new StringBuilder();
      JSONObject params = new JSONObject();

      try {
         if (request.getParameter("PRODUCT_QUOTE") != null) {
            params = new JSONObject(URLDecoder.decode(request.getParameter("PRODUCT_QUOTE"), "UTF-8"));
         }

         Criteria cri = new Criteria(Column.getColumn(componentTable, "PRODUCT_ID"), productID, 0);
         DataObject componentObj = CommonUtil.getPersistence().get(componentTable, cri);
         if (!componentObj.isEmpty()) {
            Iterator<Row> componetRows = componentObj.getRows(componentTable);

            while (componetRows.hasNext()) {
               Row componentRow = componetRows.next();
               String componentName = (String)componentRow.get("PARAM_NAME");
               if (params.has(componentName)) {
                  data.append(componentRow.get("PARAM_VALUE") + " - " + params.getString(componentName) + "\n");
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception while building component data for creator: ", (Throwable)var10);
      }

      return data.toString();
   }

   public static String constructMailTemplate(HttpServletRequest request, JSONArray paramList, boolean addHiddenFields) {
      StringBuilder content = new StringBuilder();

      try {
         String lineSeparator = System.getProperty("line.separator");

         for (int i = 0; i < paramList.length(); i++) {
            content.append(lineSeparator).append(paramList.get(i)).append(" : ").append(request.getParameter((String)paramList.get(i)));
         }

         if (addHiddenFields) {
            JSONArray hiddenFields = getCustomFields().getJSONArray("HIDDEN_FIELDS");

            for (int i = 0; i < hiddenFields.length(); i++) {
               JSONObject field = hiddenFields.getJSONObject(i);
               content.append(lineSeparator).append(field.optString("FIELD_ID", null)).append(" : ").append(field.optString("FIELD_VALUE", null));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception while fetching all params in request: ", (Throwable)var8);
         content = new StringBuilder();
      }

      return content.toString();
   }
}
