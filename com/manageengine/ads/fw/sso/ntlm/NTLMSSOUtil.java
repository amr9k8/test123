package com.manageengine.ads.fw.sso.ntlm;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NTLMSSOUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean isSSOEnabled() {
      boolean result = false;

      try {
         String ntlmEnabledProducts = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS");
         if (ntlmEnabledProducts != null) {
            JSONObject ntlmProducts = new JSONObject(ntlmEnabledProducts);
            Iterator keys = ntlmProducts.keys();
            String tagName = CommonUtil.getADSProductDetails(CommonUtil.getProductName()).optString("TAG_NAME", null);

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (key.equalsIgnoreCase(tagName)) {
                  result = (Boolean)ntlmProducts.get(key);
               }
            }

            if (result) {
               result = isSSOEnabledForDomains();
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in CommonUtil: getCentralizedSettings() " + var6.getMessage());
      }

      return result;
   }

   public static boolean isSSOEnabledForDomains() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSSOConfig", "IS_ENABLED"), true, 0, false);
         DataObject dO = CommonUtil.getPersistence().get("ADSSSOConfig", c);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in isSSOEnabledForDomains:" + var2.getMessage());
      }

      return false;
   }

   public static boolean setSSOSettings(JSONObject products) {
      return CommonUtil.setCentralizedSettings("NTLM_ENABLED_PRODUCTS", products.toString());
   }

   public static void setSSOConfiguration(JSONObject ssoSettings, boolean... flags) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), ssoSettings.optString("DOMAIN_DNS_NAME", null), 0, false);
         DataObject dO = CommonUtil.getPersistence(flags).get("ADSSSOConfig", c);
         Row row = !dO.isEmpty() ? dO.getFirstRow("ADSSSOConfig") : new Row("ADSSSOConfig");

         for (String col : row.getColumns()) {
            if (ssoSettings.has(col)) {
               if (!ssoSettings.optString(col).equalsIgnoreCase("") && !ssoSettings.optString(col).equals("null")) {
                  row.set(col, MetaDataUtil.convert(ssoSettings.optString(col, null), row.getColumnType(col)));
               } else {
                  row.set(col, null);
               }
            }
         }

         if (!dO.isEmpty()) {
            dO.updateRow(row);
            CommonUtil.getPersistence(flags).update(dO);
         } else {
            dO.addRow(row);
            CommonUtil.getPersistence(flags).add(dO);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
         throw new Exception(var8);
      }
   }

   public static boolean setNTLMConfiguredProducts(JSONArray configuredProducts) {
      try {
         JSONObject configuredStatus = new JSONObject();

         for (int i = 0; i < configuredProducts.length(); i++) {
            JSONObject product = (JSONObject)configuredProducts.get(i);
            String tagName = product.optString("ID", null);
            boolean isEnabled = product.getBoolean("IS_ENABLED");
            configuredStatus.put(tagName, isEnabled);
         }

         setSSOSettings(configuredStatus);
         return true;
      } catch (Exception var6) {
         var6.printStackTrace();
         return false;
      }
   }

   public static JSONArray getNTLMConfiguredProducts() {
      JSONArray productDetails = new JSONArray();

      try {
         String productName = CommonUtil.getProductName();
         String productsList = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS");
         JSONObject features = FeatureUtil.getFeatures("CENTRALIZED_NTLM_SSO");
         JSONObject configuredProducts = productsList != null ? new JSONObject(productsList) : new JSONObject();
         JSONObject prodDetails = JumpToHandler.getProductSettingsWOC(null);
         Iterator it = prodDetails.keys();
         ArrayList<Long> priority = new ArrayList<>();

         while (it.hasNext()) {
            String key = (String)it.next();
            priority.add(Long.parseLong(key));
         }

         if (priority.size() > 0) {
            Collections.sort(priority);

            for (Long pId : priority) {
               JSONObject settings = prodDetails.getJSONObject(pId.toString());
               String tagName = settings.optString("TAG_NAME", null);
               Long productId = settings.getLong("PRODUCT_ID");
               boolean isIntegrated = settings.has("IS_INTEGRATED") ? settings.getBoolean("IS_INTEGRATED") : false;
               boolean isAlreadyEnabled = false;
               if (CommonUtil.getProductName().equalsIgnoreCase(settings.optString("PRODUCT_NAME", null))) {
                  isIntegrated = true;
                  isAlreadyEnabled = true;
               } else if (configuredProducts.has(tagName)) {
                  isAlreadyEnabled = configuredProducts.optString(tagName).equalsIgnoreCase("true");
               }

               JSONObject featureDetails = features.has(productId.toString()) ? features.getJSONObject(productId.toString()) : new JSONObject();
               boolean isFeatureEnabled = featureDetails.has("IS_ENABLED") ? featureDetails.getBoolean("IS_ENABLED") : false;
               if (!isFeatureEnabled) {
                  isFeatureEnabled = featureDetails.has("IS_DB_SYNC_ENABLED") ? featureDetails.getBoolean("IS_DB_SYNC_ENABLED") : false;
               }

               if (isIntegrated && isFeatureEnabled && isAlreadyEnabled) {
                  JSONObject details = new JSONObject();
                  details.put("DISPLAY_NAME", settings.optString("DISPLAY_NAME", null));
                  details.put("ID", tagName);
                  if (configuredProducts.has(tagName)) {
                     details.put("IS_ENABLED", configuredProducts.optString(tagName).equalsIgnoreCase("true"));
                  } else {
                     details.put("IS_ENABLED", false);
                  }

                  if (productName.equalsIgnoreCase(settings.optString("PRODUCT_NAME", null))) {
                     details.put("SAME_PRODUCT", productName);
                  }

                  productDetails.put(details);
               }
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return productDetails;
   }

   public static boolean getSSOStatus() {
      boolean result = false;

      try {
         String productsList = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS");
         if (productsList != null) {
            JSONObject configuredProducts = new JSONObject(productsList);
            Iterator it = configuredProducts.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               if (configuredProducts.getBoolean(key)) {
                  result = true;
               }
            }

            if (result) {
               result = isSSOEnabledForDomains();
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return result;
   }

   public static JSONObject getMETrackDetails() {
      JSONObject ssoDetails = null;

      try {
         ssoDetails = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS") != null
            ? new JSONObject(CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS"))
            : new JSONObject();
         if (!ssoDetails.has(CommonUtil.getProductTagName())) {
            ssoDetails.put(CommonUtil.getProductTagName(), false);
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "Error in Fetching NTLM MeTrack Details " + var2.getMessage());
      }

      return ssoDetails;
   }

   public static JSONArray getNTLMConfigurationDetails() {
      JSONArray productDetails = new JSONArray();

      try {
         String productsList = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS");
         if (productsList != null) {
            new JSONObject(productsList);
         } else {
            new JSONObject();
         }

         JSONObject prodDetails = CommonUtil.getADSProductDetails(CommonUtil.getProductName());
         String tagName = prodDetails.optString("TAG_NAME", null);
         JSONObject details = new JSONObject();
         details.put("DISPLAY_NAME", prodDetails.optString("DISPLAY_NAME", null));
         details.put("ID", tagName);
         details.put("IS_ENABLED", true);
         details.put("SAME_PRODUCT", prodDetails.optString("PRODUCT_NAME", null));
         productDetails.put(details);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return productDetails;
   }

   public static JSONArray syncResult(JSONArray configuredProducts) {
      JSONArray syncResult = new JSONArray();

      try {
         JSONObject syncProductId = new JSONObject();

         for (int i = 0; i < configuredProducts.length(); i++) {
            JSONObject product = (JSONObject)configuredProducts.get(i);
            String tagName = product.optString("ID", null);
            Long prodId = CommonUtil.getADSProductDetails("TAG_NAME", tagName).getLong("PRODUCT_ID");
            if (prodId != null && !prodId.equals(CommonUtil.getProductId())) {
               syncProductId.put(prodId.toString(), true);
            }
         }

         if (syncProductId.length() > 0) {
            syncResult = DBSynchronizer.syncWithSubscribers(syncProductId);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return syncResult;
   }

   public static JSONArray failedSyncDetails(JSONArray configuredProducts) {
      JSONArray failedDetails = new JSONArray();

      try {
         JSONArray syncResult = syncResult(configuredProducts);

         for (int i = 0; i < syncResult.length(); i++) {
            JSONObject syncstatus = syncResult.getJSONObject(i);
            if (syncstatus.has("EXCEPTION")) {
               failedDetails.put(syncstatus);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return failedDetails;
   }

   public static boolean isNTLMJarPresent() {
      try {
         Class.forName("jespa.ntlm.NtlmSecurityProvider");
         return true;
      } catch (ClassNotFoundException var1) {
         out.log(Level.INFO, "JESPA jar not found");
         return false;
      }
   }
}
