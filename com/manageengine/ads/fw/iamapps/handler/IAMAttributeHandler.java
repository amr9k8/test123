package com.manageengine.ads.fw.iamapps.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.IAMConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IAMAttributeHandler extends IAMConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static long getAttributeId(String attrName) {
      long attribId = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMADAttributes", "ATTRIB_NAME"), attrName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMADAttributes", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMADAttributes");
            attribId = (Long)r.get("ATTRIB_ID");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return attribId;
   }

   public static JSONObject getAttributeDetails(Long attrId) {
      JSONObject attributeDetails = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMADAttributes", "ATTRIB_ID"), attrId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMADAttributes", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMADAttributes");
            attributeDetails.put("ATTRIB_NAME", r.get("ATTRIB_NAME"));
            attributeDetails.put("DISPLAY_NAME", r.get("DISPLAY_NAME"));
            attributeDetails.put("OBJECT_TYPE", r.get("OBJECT_TYPE"));
            attributeDetails.put("DATA_TYPE", r.get("DATA_TYPE"));
            attributeDetails.put("IS_CUSTOM", r.get("IS_CUSTOM"));
            attributeDetails.put("IS_MANDATORY", r.get("IS_MANDATORY"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return attributeDetails;
   }

   public static JSONObject getProductAttributes() {
      JSONObject ADAttributes = new JSONObject();
      JSONObject ADAttributesDN = new JSONObject();
      JSONObject ADAttributesLDAPN = new JSONObject();

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMADAttributes", (Criteria)null);
         if (!dataobject.isEmpty()) {
            Iterator attr = dataobject.getRows("ADSIAMADAttributes");

            while (attr.hasNext()) {
               Row r = (Row)attr.next();
               ADAttributesDN.put(String.valueOf(r.get("ATTRIB_ID")), (String)r.get("DISPLAY_NAME"));
               ADAttributesLDAPN.put(String.valueOf(r.get("ATTRIB_ID")), (String)r.get("ATTRIB_NAME"));
            }
         }

         ADAttributes.put("DISPLAY", ADAttributesDN);
         ADAttributes.put("LDAP", ADAttributesLDAPN);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ADAttributes;
   }

   public static JSONObject getADAttributes() {
      JSONObject ADAttributesLDAPN = new JSONObject();

      try {
         Criteria ct = new Criteria(Column.getColumn("ADSIAMADAttributes", "ATTRIB_NAME"), new String[]{".", "-", "_"}, 9);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMADAttributes", ct);
         if (!dataobject.isEmpty()) {
            Iterator attr = dataobject.getRows("ADSIAMADAttributes");

            while (attr.hasNext()) {
               Row r = (Row)attr.next();
               ADAttributesLDAPN.put(String.valueOf(r.get("ATTRIB_ID")), (String)r.get("ATTRIB_NAME"));
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return ADAttributesLDAPN;
   }

   public static void setAppConfigParam(Long appConfigId, String paramName, String paramValue) {
      try {
         Row row = null;
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), paramName, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", crit);
         if (!dO.isEmpty()) {
            row = dO.getFirstRow("ADSIAMAppConfigParams");
            row.set("PARAM_VALUE", paramValue);
            dO.updateRow(row);
            CommonUtil.getPersistence().update(dO);
         } else {
            row = new Row("ADSIAMAppConfigParams");
            row.set("APP_CONFIG_ID", appConfigId);
            row.set("PARAM_NAME", paramName);
            row.set("PARAM_VALUE", paramValue);
            dO = CommonUtil.getPersistence().constructDataObject();
            dO.addRow(row);
            CommonUtil.getPersistence().add(dO);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while setExcludeHostName : " + var6.getMessage());
         var6.printStackTrace();
      }
   }

   public static boolean isAlreadyMapped(Long app_config_id, Long priority, String tableName) {
      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "APP_CONFIG_ID"), app_config_id, 0);
         c = c.and(Column.getColumn(tableName, "PRIORITY"), priority, 0);
         DataObject dataobject = CommonUtil.getPersistence().get(tableName, c);
         if (dataobject.isEmpty()) {
            return false;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in checking mapping details");
         var5.printStackTrace();
      }

      return true;
   }

   public static void mapAppAccDetails(Long appConfigId, Long attrId, Long priority) {
      try {
         if (isAlreadyMapped(appConfigId, priority, "ADSIAMAppAttribMapping")) {
            return;
         }

         Row row = new Row("ADSIAMAppAttribMapping");
         row.set("APP_CONFIG_ID", appConfigId);
         row.set("APP_ATTRIBUTE_ID", attrId);
         row.set("PRIORITY", priority);
         DataObject dO = CommonUtil.getPersistence().constructDataObject();
         dO.addRow(row);
         CommonUtil.getPersistence().add(dO);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while mapAppAccDetails : " + var5.getMessage());
      }
   }

   public static JSONObject getAppAttribList(Long appId) {
      JSONObject appAttribList = null;

      try {
         if (IAMAppHandler.getAppName(appId).equalsIgnoreCase("ad")) {
            return getADAttributes();
         }

         Criteria crit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMApplicationsProps", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMApplicationsProps");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               appAttribList = new JSONObject((String)row.get("TARGET_ATTRIBUTES"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while getAppAttribList : " + var6.getMessage());
      }

      return appAttribList;
   }

   public static String getDefaultAppAttribute(Long appId) {
      String defaultAppAttribute = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMApplicationsProps", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMApplicationsProps");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject appAttribList = new JSONObject((String)row.get("TARGET_ATTRIBUTES"));
               defaultAppAttribute = appAttribList.optString("1", null);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while getAppAttribList : " + var7.getMessage());
      }

      return defaultAppAttribute;
   }

   public static void flushAppAttribMapping(Long appConfigId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppAttribMapping", "APP_CONFIG_ID"), appConfigId, 0);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception while setAppAttribMapping : " + var2.getMessage());
      }
   }

   public static long getAppAttribId(String attribName, JSONObject appAttribs) {
      long attrId = 1L;

      try {
         Iterator<?> keys = appAttribs.keys();

         while (keys.hasNext()) {
            attrId = Long.parseLong((String)keys.next());
            if (appAttribs.optString(String.valueOf(attrId), null).equals(attribName)) {
               return attrId;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while getAppAttribId : " + var5.getMessage());
      }

      return attrId;
   }

   public static void setAppAttribMapping(Long appId, Long appConfigId, String[] selAppAttribs) {
      try {
         JSONObject appAttribs = getAppAttribList(appId);

         for (int i = 0; i < selAppAttribs.length; i++) {
            Long attrId = getAppAttribId(selAppAttribs[i], appAttribs);
            Row row = new Row("ADSIAMAppAttribMapping");
            row.set("APP_CONFIG_ID", appConfigId);
            row.set("APP_ATTRIBUTE_ID", attrId);
            row.set("PRIORITY", i + 1L);
            DataObject dO = CommonUtil.getPersistence().constructDataObject();
            dO.addRow(row);
            CommonUtil.getPersistence().add(dO);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception while setAppAttribMapping : " + var8.getMessage());
      }
   }

   public static String getAppAttribMapping(Long appConfigId, Long appId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppAttribMapping", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMAppAttribMapping", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMAppAttribMapping");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long appAttribId = (Long)row.get("APP_ATTRIBUTE_ID");
               return getAppAttribName(appId, appAttribId);
            }
         }

         return getDefaultAppAttribute(appId);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while getAppAttribMapping : " + var7.getMessage());
         return null;
      }
   }

   public static String getAppAttribName(Long appId, Long appAttribId) {
      try {
         JSONObject appAttribList = getAppAttribList(appId);
         return appAttribList.optString(String.valueOf(appAttribId), null);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while getAppAttribName : " + var3.getMessage());
         return null;
      }
   }
}
