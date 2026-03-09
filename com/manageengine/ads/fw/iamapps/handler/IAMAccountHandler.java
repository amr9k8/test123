package com.manageengine.ads.fw.iamapps.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.IAMConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IAMAccountHandler extends IAMConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void flushMapDetails(Long appConfigId) {
      Criteria c = null;

      try {
         c = new Criteria(Column.getColumn("ADSIAMAccMapping", "APP_CONFIG_ID"), appConfigId, 0);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Wrong application ID");
         var3.printStackTrace();
      }
   }

   public static boolean isAlreadyMapped(Long app_config_id, Long priority) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAccMapping", "APP_CONFIG_ID"), app_config_id, 0);
         c = c.and(Column.getColumn("ADSIAMAccMapping", "PRIORITY"), priority, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAccMapping", c);
         if (dataobject.isEmpty()) {
            return false;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in checking mapping details");
         var4.printStackTrace();
      }

      return true;
   }

   public static void mapAccDetails(Long appConfigId, String attrId, Long priority) {
      try {
         if (isAlreadyMapped(appConfigId, priority)) {
            return;
         }

         Row r = new Row("ADSIAMAccMapping");
         r.set("APP_CONFIG_ID", appConfigId);
         r.set("ATTRIB_ID", attrId);
         r.set("PRIORITY", priority);
         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static JSONObject getMappedAttributes(Long appConfigId) {
      JSONObject mappedAttributesDetails = new JSONObject();
      JSONObject mappedAttributes = new JSONObject();
      JSONObject mappedAttributesInfo = new JSONObject();
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSIAMADAttributes");
      tablesList.add("ADSIAMAccMapping");
      Long priority = 0L;
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAccMapping", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAccMapping", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("ADSIAMAccMapping");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long attrId = (Long)r.get("ATTRIB_ID");
               JSONObject attDetails = IAMAttributeHandler.getAttributeDetails(attrId);
               String attrName = attDetails.optString("ATTRIB_NAME", null);
               mappedAttributes.put(String.valueOf(r.get("PRIORITY")), attrName);
               mappedAttributesInfo.put(attrName, attDetails.getBoolean("IS_CUSTOM"));
            }
         }

         mappedAttributesDetails.put("ATTRIBUTES", mappedAttributes);
         mappedAttributesDetails.put("ATTRIBUTES_INFO", mappedAttributesInfo);
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return mappedAttributesDetails;
   }

   public static String isAutoLinked(Long app_config_id) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), app_config_id, 0);
         c = c.and(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "AUTO_LINK_USER", 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMAppConfigParams");
            return (String)r.get("PARAM_VALUE");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in checking auto linking");
         var5.printStackTrace();
      }

      return "false";
   }

   public static void setAutoLink(String autoLink, Long appConfigId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         c = c.and(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "AUTO_LINK_USER", 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
         Row r = dataobject.getFirstRow("ADSIAMAppConfigParams");
         r.set("PARAM_VALUE", autoLink);
         dataobject.updateRow(r);
         CommonUtil.getPersistence().update(dataobject);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static String getParamForProvider(String paramName, Long configId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), configId, 0);
         c = c.and(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), paramName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
         if (!dataobject.isEmpty()) {
            return dataobject.getFirstRow("ADSIAMAppConfigParams").get("PARAM_VALUE").toString();
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return null;
   }

   public static boolean isLDAPMapped(String ldapName) {
      boolean isMapped = false;

      try {
         Long attrId = IAMAttributeHandler.getAttributeId(ldapName);
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAccMapping", "ATTRIB_ID"), attrId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSIAMAccMapping", crit);
         if (!obj.isEmpty()) {
            isMapped = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isMapped;
   }
}
