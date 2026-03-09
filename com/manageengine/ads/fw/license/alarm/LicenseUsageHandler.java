package com.manageengine.ads.fw.license.alarm;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.license.ADSLicenseUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.HtmlUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.math.BigDecimal;
import java.text.DateFormat;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseUsageHandler {
   static Logger out = Logger.getLogger("ADSLogger");
   private static final String LIC_STATUS = "status";
   private static final String LIC_APPROACHING_LIMIT = "approaching_limit";
   private static final String LIC_LIMIT_REACHED = "limit_reached";

   public static JSONObject formatLicenseParamTable(JSONArray paramArray) {
      String message = null;
      Long templateId = 0L;
      Long paramTemplateId = HtmlUtil.getTemplateId("Usage_ParamTable");
      JSONObject paramJSON = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject paramsJson = new JSONObject();
         JSONObject templateJson = new JSONObject();
         JSONArray templateArray = new JSONArray();
         Long componentId = 0L;
         Float maxThreshold = 0.0F;

         for (int i = 0; i < paramArray.length(); i++) {
            JSONObject json = paramArray.getJSONObject(i);
            JSONObject params = getComponentParams(json.optString("COMPONENT", null));
            String componentName = rb.getString(params.optString("COMPONENT_VALUE", null));
            String usedCount = rb.getString(json.optString("USED_COUNT", null));
            String licenseCount = getLicPurchasedCount(json.optString("COMPONENT", null), params.optString("PROPERTY_NAME", null));
            String purchasedCount = licenseCount == null ? params.optString("DEFAULT_LIMIT", null) : licenseCount;
            JSONObject statJSON = getMailStatus(Integer.parseInt(json.optString("USED_COUNT", null)), Integer.parseInt(purchasedCount), params);
            if (statJSON.has("MESSAGE")) {
               String status = statJSON.optString("MESSAGE", null);
               Float threshold = BigDecimal.valueOf(statJSON.getDouble("THRESHOLD")).floatValue();
               if (statJSON.has("TEMPLATE_ID") && maxThreshold < threshold) {
                  templateId = statJSON.getLong("TEMPLATE_ID");
               } else if (!statJSON.has("TEMPLATE_ID") || maxThreshold != threshold || componentId <= params.getLong("COMPONENT_ID") && componentId != 0L) {
                  if (componentId > params.getLong("COMPONENT_ID") || componentId == 0L) {
                     templateId = statJSON.getLong(String.valueOf(params.getLong("COMPONENT_ID")));
                  }
               } else {
                  templateId = statJSON.getLong("TEMPLATE_ID");
               }

               if (!paramJSON.has("PROP_STATUS") || paramJSON.has("PROP_STATUS") && !paramJSON.optString("PROP_STATUS").equals("limit_reached")) {
                  paramJSON.put("PROP_STATUS", statJSON.optString("PROP_STATUS", null));
               }

               String[] templateParams = new String[]{componentName, usedCount, purchasedCount, status};

               for (int j = 0; j < templateParams.length; j++) {
                  paramsJson.put("ads.mail.license_usage.component.row", templateParams[j]);
                  templateArray.put(paramsJson);
                  paramsJson = new JSONObject();
               }

               templateJson.put(Integer.toString(i), templateArray);
               componentId = params.getLong("COMPONENT_ID");
               templateArray = new JSONArray();
               paramsJson = new JSONObject();
            }
         }

         if (templateJson.length() == 0) {
            return paramJSON;
         }

         paramsJson.put("0", templateJson);
         templateArray.put("ads.mail.license_usage.enclosing_tag");
         message = HtmlUtil.constructTemplate(null, paramTemplateId);
         message = HtmlUtil.constructDynamicTemplate(paramsJson, paramTemplateId, templateArray, message);
         paramJSON.put("PARAM_TABLE", message);
         paramJSON.put("TEMPLATE_ID", templateId);
      } catch (Exception var23) {
         out.log(Level.INFO, " ", (Throwable)var23);
      }

      return paramJSON;
   }

   public static JSONObject getMailStatus(int usedCount, int purchasedCount, JSONObject params) {
      Boolean status = true;
      Long templateId = 0L;
      String propStat = "status";
      JSONObject statJSON = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         int unusedCount = purchasedCount - usedCount;
         Float maxThreshold = -1.0F;
         String message = MessageFormat.format(
            rb.getString("ads.mail.license_usage.unused_components"), rb.getString("ads.help.document.quick_enrollment_link")
         );
         Criteria c = new Criteria(Column.getColumn("ADSLicUsageAlarmConfig", "COMPONENT_ID"), params.getLong("COMPONENT_ID"), 0);
         Criteria cri = new Criteria(Column.getColumn("ADSLicUsageAlarmConfig", "IS_PRIMARY"), false, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSLicUsageAlarmConfig", cri);
         if (!dObj.isEmpty()) {
            c = c.and(cri);
         }

         DataObject dO = CommonUtil.getPersistence().get("ADSLicUsageAlarmConfig", c);
         Row setRow = new Row();
         if (!dO.isEmpty()) {
            Iterator iter = dO.getRows("ADSLicUsageAlarmConfig");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               int limitCount = !dObj.isEmpty() ? (Integer)row.get("LIMIT_COUNT") : -10;
               if (limitCount == -1) {
                  return statJSON;
               }

               Float threshold = limitCount != -10 ? purchasedCount - limitCount : 1.0F - ((BigDecimal)row.get("LIMIT_PERCENT")).floatValue();
               Float checkVal = limitCount != -10 ? purchasedCount - limitCount : threshold * purchasedCount;
               if (usedCount >= checkVal) {
                  message = rb.getString("ads.mail.license_usage.approaching_limit");
                  propStat = "approaching_limit";
                  if (threshold > maxThreshold) {
                     maxThreshold = threshold;
                     status = (Boolean)row.get("IS_SET");
                     templateId = (Long)row.get("TEMPLATE_ID");
                     setRow = row;
                  }
               }
            }

            if (status && compareDate(null) > 0L) {
               return statJSON;
            }

            if (!status) {
               UpdateQuery s = new UpdateQueryImpl("ADSLicUsageAlarmConfig");
               s.setUpdateColumn("IS_SET", false);
               CommonUtil.getPersistence().update(s);
            }

            statJSON.put("TEMPLATE_ID", templateId);
            if (setRow.toString().length() != 0) {
               setRow.set("IS_SET", true);
               dO.updateRow(setRow);
               CommonUtil.getPersistence().update(dO);
            }

            setAttemptStatus(maxThreshold, status, params);
         }

         if (unusedCount <= 0) {
            message = rb.getString("ads.mail.license_usage.limit_reached");
            propStat = "limit_reached";
            templateId = HtmlUtil.getTemplateId("limit_reached");
            statJSON.put("TEMPLATE_ID", templateId);
         }

         statJSON.put("THRESHOLD", maxThreshold);
         statJSON.put("MESSAGE", message);
         statJSON.put("PROP_STATUS", propStat);
         statJSON.put(String.valueOf(params.getLong("COMPONENT_ID")), templateId);
      } catch (Exception var21) {
         out.log(Level.INFO, " ", (Throwable)var21);
      }

      return statJSON;
   }

   public static void setAttemptStatus(Float threshold, Boolean status, JSONObject params) {
      try {
         if (threshold != -1.0F) {
            JSONObject mailerDetails = getLicenseUsageRow();
            Criteria c = new Criteria(Column.getColumn("ADSLicUsageComponents", "COMPONENT_NAME"), params.get("COMPONENT_NAME"), 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSLicUsageComponents", c);
            Row r = dO.getRow("ADSLicUsageComponents");
            int attempts = params.has("ATTEMPTS_LEFT") ? params.getInt("ATTEMPTS_LEFT") : mailerDetails.getInt("ATTEMPTS");
            if (!status) {
               r.set("ATTEMPTS_LEFT", mailerDetails.getInt("ATTEMPTS"));
               DataObject dObj = CommonUtil.getPersistence().get("ADSLicUsageparams", (Criteria)null);
               resetScheduleDate();
            } else if ((Integer)r.get("ATTEMPTS_LEFT") != 0) {
               r.set("ATTEMPTS_LEFT", attempts - 1);
            }

            dO.updateRow(r);
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   private static void resetScheduleDate() {
      try {
         UpdateQuery s = new UpdateQueryImpl("ADSLicUsageParams");
         s.setUpdateColumn("SCHEDULE_DATE", null);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var1) {
         out.log(Level.INFO, "Error during date reset ", (Throwable)var1);
      }
   }

   public static JSONObject getComponentParams(String component) {
      JSONObject params = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLicUsageComponents", "COMPONENT_NAME"), component, 0);
         DataObject comp = CommonUtil.getPersistence().get("ADSLicUsageComponents", c);
         params = JSONUtil.getTableDataAsJSON(comp, "ADSLicUsageComponents").getJSONObject(0);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return params;
   }

   public static JSONObject getUsageCount(String component) {
      JSONObject params = null;

      try {
         Table baseTable = new Table("ADSLicUsageComponents");
         Table srcTable = new Table("ADSLicUsageAlarmConfig");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Column baseCols = Column.getColumn("ADSLicUsageComponents", "*");
         Column srcCols = Column.getColumn("ADSLicUsageAlarmConfig", "*");
         ArrayList colList = new ArrayList();
         colList.add(baseCols);
         colList.add(srcCols);
         query.addSelectColumns(colList);
         query.addJoin(new Join(baseTable, srcTable, new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
         DataObject dO = CommonUtil.getPersistence().get(query);
         if (!dO.isEmpty()) {
            params = new JSONObject();
            Iterator iter = dO.getRows("ADSLicUsageComponents");

            while (iter.hasNext()) {
               Row rw = (Row)iter.next();
               JSONArray jArr = new JSONArray();
               String compName = component != null ? component : (String)rw.get("COMPONENT_NAME");
               Criteria c = new Criteria(Column.getColumn("ADSLicUsageAlarmConfig", "IS_PRIMARY"), false, 0);
               query.setCriteria(c.and(new Criteria(Column.getColumn("ADSLicUsageComponents", "COMPONENT_NAME"), compName, 0)));
               DataObject countObj = CommonUtil.getPersistence().get(query);
               if (!countObj.isEmpty()) {
                  Iterator it = countObj.getRows("ADSLicUsageAlarmConfig");

                  while (it.hasNext()) {
                     Row r = (Row)it.next();
                     jArr.put(r.get("LIMIT_COUNT"));
                  }

                  params.put(compName, jArr);
                  if (component != null) {
                     return params;
                  }
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return params;
   }

   public static JSONObject getLicenseUsageRow() {
      JSONObject jsonSchedule = new JSONObject();

      try {
         String tableName = "ADSLicUsageParams";
         DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         jsonSchedule = JSONUtil.getTableFirstRowAsJSON(dObj, tableName);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return jsonSchedule;
   }

   public static void updateSchedule() {
      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSLicUsageParams", (Criteria)null);
         Row r = dO.getRow("ADSLicUsageParams");
         DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
         Date date = new Date();
         JSONObject jsonSchedule = getLicenseUsageRow();
         Long skipDateFrequency = jsonSchedule.getLong("INTERVAL");
         Long setDate = date.getTime() + TimeUnit.MILLISECONDS.convert(skipDateFrequency, TimeUnit.DAYS);
         r.set("SCHEDULE_DATE", dateFormat.format(new Date(setDate)));
         dO.updateRow(r);
         CommonUtil.getPersistence().update(dO);
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   public static Long compareDate(String dateString) {
      Long difference = 0L;

      try {
         DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
         Date currentDate = new Date();
         if (dateString == null) {
            dateString = getLicenseUsageRow().optString("SCHEDULE_DATE", dateFormat.format(currentDate));
         }

         Date scheduleDate = dateFormat.parse(dateString);
         String currentDateString = dateFormat.format(currentDate);
         difference = scheduleDate.getTime() - dateFormat.parse(currentDateString).getTime();
         return TimeUnit.DAYS.convert(difference, TimeUnit.MILLISECONDS);
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         return difference;
      }
   }

   public static JSONObject getLicenseParamMessage() {
      JSONObject paramMessage = new JSONObject();

      try {
         if (CommonUtil.getProductParamValue("LICENSE_UTIL_IMPL") != null) {
            String className = CommonUtil.getProductParamValue("LICENSE_UTIL_IMPL");
            Class<?> cc = Class.forName(className);
            ADSLicenseUtil util = (ADSLicenseUtil)cc.newInstance();
            JSONObject components = getMailerComponents();
            JSONArray paramArray = util.getLicenseParamDetails(components);
            paramMessage = formatLicenseParamTable(paramArray);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return paramMessage;
   }

   public static JSONObject getMailerComponents() {
      JSONObject components = new JSONObject();

      try {
         DataObject compObj = CommonUtil.getPersistence().get("ADSLicUsageComponents", (Criteria)null);
         components = new JSONObject();
         if (!compObj.isEmpty()) {
            Iterator iter = compObj.getRows("ADSLicUsageComponents");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String checkComp = (String)row.get("COMPONENT_NAME");
               String checkProp = (String)row.get("PROPERTY_NAME");
               Boolean status = !getLicPurchasedCount(checkComp, checkProp).equals("0");
               if (status) {
                  components.put(checkComp, status);
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return components;
   }

   public static Boolean getAttemptStatus() {
      Boolean status = false;

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSLicUsageComponents", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator iter = dO.getRows("ADSLicUsageComponents");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               status = (Integer)row.get("ATTEMPTS_LEFT") != null && (Integer)row.get("ATTEMPTS_LEFT") != 0;
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return status;
   }

   public static void setUsageCount(JSONObject component) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Iterator<String> it = component.keys();

         while (it.hasNext()) {
            String compName = it.next();
            JSONArray compArr = component.getJSONArray(compName);
            Table baseTable = new Table("ADSLicUsageComponents");
            Table srcTable = new Table("ADSLicUsageAlarmConfig");
            SelectQuery query = new SelectQueryImpl(baseTable);
            Column baseCols = Column.getColumn("ADSLicUsageComponents", "*");
            Column srcCols = Column.getColumn("ADSLicUsageAlarmConfig", "*");
            ArrayList colList = new ArrayList();
            colList.add(baseCols);
            colList.add(srcCols);
            query.addSelectColumns(colList);
            Criteria c = new Criteria(Column.getColumn("ADSLicUsageComponents", "COMPONENT_NAME"), compName, 0);
            query.setCriteria(c);
            query.addJoin(new Join(baseTable, srcTable, new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
            query.setCriteria(new Criteria(Column.getColumn("ADSLicUsageAlarmConfig", "IS_PRIMARY"), true, 0));
            DataObject dO = CommonUtil.getPersistence().get(query);
            JSONObject compJson = JSONUtil.getTableDataAsJSON(dO, "ADSLicUsageAlarmConfig", "LIMIT_PERCENT");
            JSONObject compParams = getComponentParams(compName);
            int licenseCount = Integer.parseInt(getLicPurchasedCount(compParams.optString("COMPONENT_NAME", null), compParams.optString("PROPERTY_NAME", null)));

            for (int i = 0; i < compArr.length(); i++) {
               float minThreshold = 1.0F;
               Long templateId = 0L;
               int inputCount = compArr.getInt(i);
               Iterator<String> iter = compJson.keys();

               while (iter.hasNext()) {
                  String key = iter.next();
                  float threshold = Float.parseFloat(key);
                  float percent = (float)inputCount / licenseCount;
                  if (percent <= threshold && threshold <= minThreshold) {
                     minThreshold = threshold;
                     templateId = compJson.getJSONObject(key).getLong("TEMPLATE_ID");
                  }
               }

               Row r = new Row("ADSLicUsageAlarmConfig");
               r.set("COMPONENT_ID", compParams.getLong("COMPONENT_ID"));
               r.set("LIMIT_COUNT", inputCount);
               r.set("TEMPLATE_ID", templateId);
               r.set("IS_SET", false);
               obj.addRow(r);
            }

            Criteria cr = new Criteria(Column.getColumn("ADSLicUsageAlarmConfig", "IS_PRIMARY"), false, 0);
            CommonUtil.getPersistence().delete(cr);
            CommonUtil.getPersistence().add(obj);
         }

         UpdateQuery s = new UpdateQueryImpl("ADSLicUsageAlarmConfig");
         Criteria cri = new Criteria(new Column("ADSLicUsageAlarmConfig", "IS_PRIMARY"), true, 0);
         s.setCriteria(cri);
         s.setUpdateColumn("IS_SET", false);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var24) {
         out.log(Level.INFO, "Error while setting License Usage count ", (Throwable)var24);
      }
   }

   public static JSONObject getComponentParamsFromId(Long compId) {
      JSONObject params = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLicUsageComponents", "COMPONENT_ID"), compId, 0);
         DataObject comp = CommonUtil.getPersistence().get("ADSLicUsageComponents", c);
         params = JSONUtil.getTableDataAsJSON(comp, "ADSLicUsageComponents").getJSONObject(0);
      } catch (Exception var4) {
         out.log(Level.INFO, "Error while getting component name ", (Throwable)var4);
      }

      return params;
   }

   public static String getLicPurchasedCount(String component, String property) {
      String count = null;

      try {
         String className = CommonUtil.getProductParamValue("LICENSE_COUNT_IMPL");
         if (className != null) {
            Class<?> cc = Class.forName(className);
            ADSLicenseUtil util = (ADSLicenseUtil)cc.newInstance();
            count = ADSLicenseUtil.getDetailsFromLicense(component, property);
         } else {
            count = ADSLicenseUtil.getDetailsFromLicense(component, property);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Error while fetching License Details", (Throwable)var6);
      }

      return count;
   }
}
