package com.manageengine.ads.fw.iamapps.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.IAMConstants;
import com.manageengine.ads.fw.iamapps.interfaces.AttributesInterface;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IAMAttributes extends IAMConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getAttributeDetails(String attribName, String objectType, Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getAttributeDetails(attribName, objectType) : null;
   }

   public static JSONObject getAttributeDetails(Long attribId, Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getAttributeDetails(attribId) : null;
   }

   public static JSONObject getAttributeDetails(Long[] attribIds, Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getAttributeDetails(attribIds) : null;
   }

   public static JSONArray getAttributes(Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getAttributes() : null;
   }

   public static JSONArray getAttributes(String objectType, Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getAttributes(objectType) : null;
   }

   public static JSONArray getCustomAttributes(Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getCustomAttributes() : null;
   }

   public static JSONArray getCustomAttributes(String objectType, Long appId) {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.getCustomAttributes(objectType) : null;
   }

   public static Long addCustomAttribute(JSONObject attributeProperties, Long appId) throws Exception {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      return attribFetcherInstance != null ? attribFetcherInstance.addCustomAttribute(attributeProperties) : null;
   }

   public static void deleteCustomAttribute(Long attribId, Long appId) throws Exception {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      if (attribFetcherInstance != null) {
         attribFetcherInstance.deleteCustomAttribute(attribId);
      }
   }

   public static void updateCustomAttribute(JSONObject attributeProperties, Long appId) throws Exception {
      AttributesInterface attribFetcherInstance = (AttributesInterface)IAMAppHandler.getClassInstance(appId, "GET_ATTRIB_API");
      if (attribFetcherInstance != null) {
         attribFetcherInstance.updateCustomAttribute(attributeProperties);
      }
   }

   public static JSONArray getProductAttributes() {
      try {
         DataObject productAttribObj = CommonUtil.getCachedPersistence().get("ADSIAMProductAttributes", (Criteria)null);
         if (!productAttribObj.isEmpty()) {
            return JSONUtil.getTableDataAsJSON(productAttribObj, "ADSIAMProductAttributes");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return null;
   }

   public static JSONArray getProductAttributes(String objectType) {
      try {
         Criteria objectTypeMatchCrit = new Criteria(Column.getColumn("ADSIAMProductAttributes", "OBJECT_TYPE"), objectType, 0);
         DataObject productAttribObj = CommonUtil.getCachedPersistence().get("ADSIAMProductAttributes", objectTypeMatchCrit);
         if (!productAttribObj.isEmpty()) {
            return JSONUtil.getTableDataAsJSON(productAttribObj, "ADSIAMProductAttributes");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return null;
   }

   public static JSONObject getMappedAttributes(Long prodAttributeId, Long appId) {
      try {
         Criteria prodAttribIdMatch = new Criteria(Column.getColumn("ADSIAMAttributeMapping", "PRODUCT_ATTRIB_ID"), prodAttributeId, 0);
         prodAttribIdMatch = prodAttribIdMatch.and(new Criteria(Column.getColumn("ADSIAMAttributeMapping", "APP_ID"), appId, 0));
         DataObject productMappingDO = CommonUtil.getCachedPersistence().get("ADSIAMAttributeMapping", prodAttribIdMatch);
         if (!productMappingDO.isEmpty()) {
            Row matchedAttribRow = productMappingDO.getFirstRow("ADSIAMAttributeMapping");
            Long attribId = (Long)matchedAttribRow.get("APP_ATTRIB_ID");
            return getAttributeDetails(attribId, appId);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return null;
   }

   public static JSONObject getMappedAttributes(Long[] prodAttributeIds, Long appId) {
      JSONObject mappedAttribProp = new JSONObject();

      try {
         int len = prodAttributeIds.length;
         if (len < 0) {
            return null;
         } else {
            for (int i = 0; i < len; i++) {
               Long prodAttribId = prodAttributeIds[i];
               mappedAttribProp.put(String.valueOf(prodAttribId), getMappedAttributes(prodAttribId, appId));
            }

            return mappedAttribProp;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
         return null;
      }
   }
}
