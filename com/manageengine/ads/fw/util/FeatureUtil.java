package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterWideChangeHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class FeatureUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static JSONObject productFeatures = null;
   private static final String ADSFEATUREAUDITTABLE = "ADSProductFeatureAudit";
   private static final String PRODUCTFEATURETABLE = "ADSProductFeatureConfig";

   public static JSONObject getFeatures() {
      return getFeatures(CommonUtil.getProductId());
   }

   public static List<Long> getFeatureEnabledProducts(String featureName) {
      List<Long> productsArray = new ArrayList<>();

      try {
         JSONObject featureDetails = getFeatures(featureName);
         Iterator<?> keys = featureDetails.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            if (featureDetails.getJSONObject(key).optBoolean("IS_ENABLED")) {
               productsArray.add(Long.valueOf(key));
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return productsArray;
   }

   private static JSONObject getFeatures(boolean isDataSet) {
      JSONObject featureDetailsById = new JSONObject();
      JSONObject featureDetailsByName = new JSONObject();

      try {
         if (isDataSet && productFeatures != null) {
            return productFeatures;
         }

         String tableName = "ADSFeatures";
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         query.addSelectColumn(Column.getColumn(null, "*"));
         SortColumn sortCol = new SortColumn(Column.getColumn(tableName, "PRODUCT_ID"), true);
         query.addSortColumn(sortCol);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dO.isEmpty()) {
            Long compareId = 0L;
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               compareId = compareId != 0L ? compareId : productId;
               if (!productId.equals(compareId)) {
                  featureDetailsById.put(String.valueOf(compareId), featureDetailsByName);
                  featureDetailsByName = new JSONObject();
                  compareId = productId;
               }

               List<String> cols = row.getColumns();
               JSONObject featureDetails = new JSONObject();

               for (String col : cols) {
                  if (row.get(col) != null) {
                     featureDetails.put(col, row.get(col));
                  }
               }

               featureDetailsByName.put((String)row.get("FEATURE_NAME"), featureDetails);
            }

            featureDetailsById.put(String.valueOf(compareId), featureDetailsByName);
         }
      } catch (Exception var15) {
         out.log(Level.INFO, " ", (Throwable)var15);
      }

      return featureDetailsById;
   }

   public static JSONObject getFeatures(Long productId) {
      JSONObject featureDetails = new JSONObject();

      try {
         if (productFeatures == null) {
            productFeatures = getFeatures(false);
         }

         String key = String.valueOf(productId);
         return productFeatures.has(key) ? productFeatures.getJSONObject(key) : featureDetails;
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
         return featureDetails;
      }
   }

   public static JSONObject getFeatures(String featureName) {
      JSONObject featureDetails = new JSONObject();

      try {
         productFeatures = productFeatures != null ? productFeatures : getFeatures(false);
         Iterator<?> keys = productFeatures.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            if (productFeatures.get(key) instanceof JSONObject && productFeatures.getJSONObject(key).has(featureName)) {
               featureDetails.put(key, productFeatures.getJSONObject(key).getJSONObject(featureName));
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return featureDetails;
   }

   public static JSONObject getFeatureDetails(String featureName) {
      return getFeatureDetails(CommonUtil.getProductId(), featureName);
   }

   public static JSONObject getFeatureDetails(Long productId, String featureName) {
      JSONObject details = new JSONObject();

      try {
         JSONObject featureDetails = getFeatures(productId);
         if (featureDetails.has(featureName)) {
            details = featureDetails.getJSONObject(featureName);
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return details;
   }

   public static JSONObject getDBSyncModuleDetails(String moduleName) {
      return getDBSyncModuleDetails(CommonUtil.getProductId(), moduleName);
   }

   public static JSONObject getDBSyncModuleDetails(Long productId, String moduleName) {
      JSONObject details = new JSONObject();

      try {
         String tableName = "ADSFeatures";
         Criteria c = new Criteria(Column.getColumn(tableName, "DB_SYNC_MODULE_NAME"), moduleName, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, c);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow(tableName);

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  details.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return details;
   }

   public static void enableFeature(String featureName) {
      setFeatureDetails(CommonUtil.getProductId(), featureName, true, null, null);
   }

   public static void disableFeature(String featureName) {
      setFeatureDetails(CommonUtil.getProductId(), featureName, false, null, null);
   }

   public static void enableDBSync(String featureName) {
      setFeatureDetails(CommonUtil.getProductId(), featureName, null, null, true);
   }

   public static void disableDBSync(String featureName) {
      setFeatureDetails(CommonUtil.getProductId(), featureName, null, null, false);
   }

   public static void setFeatureDetails(
      Long productId, String featureName, Boolean isEnabled, String dbSyncModuleName, Boolean isDBSyncEnabled, boolean... flag
   ) {
      String tableName = "ADSFeatures";

      try {
         Criteria cri = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         cri = cri.and(new Criteria(Column.getColumn(tableName, "FEATURE_NAME"), featureName, 0));
         DataObject dObj = CommonUtil.getPersistence(flag).get(tableName, cri);
         boolean isChanged = false;
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow(tableName);
            if (isEnabled != null && (Boolean)r.get("IS_ENABLED") != isEnabled) {
               isChanged = true;
               r.set("IS_ENABLED", isEnabled);
            }

            if (dbSyncModuleName != null && !dbSyncModuleName.equalsIgnoreCase((String)r.get("DB_SYNC_MODULE_NAME"))) {
               isChanged = true;
               r.set("DB_SYNC_MODULE_NAME", dbSyncModuleName);
            }

            if (isDBSyncEnabled != null && (Boolean)r.get("IS_DB_SYNC_ENABLED") != isDBSyncEnabled) {
               isChanged = true;
               r.set("IS_DB_SYNC_ENABLED", isDBSyncEnabled);
            }

            dObj.updateRow(r);
         } else {
            isChanged = true;
            Row rx = new Row(tableName);
            rx.set("PRODUCT_ID", productId);
            rx.set("FEATURE_NAME", featureName);
            if (isEnabled != null) {
               rx.set("IS_ENABLED", isEnabled);
            }

            if (dbSyncModuleName != null) {
               rx.set("DB_SYNC_MODULE_NAME", dbSyncModuleName);
            }

            if (isDBSyncEnabled != null) {
               rx.set("IS_DB_SYNC_ENABLED", isDBSyncEnabled);
            }

            dObj.addRow(rx);
         }

         if (isChanged) {
            if (isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
               ClusterWideChangeHandler.resetProductFeatures();
            }

            CommonUtil.getPersistence(flag).update(dObj);
            productFeatures = null;
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }
   }

   public static void addFeatureAudit(String featureName, JSONObject auditValue) {
      addFeatureAudit(CommonUtil.getProductId(), featureName, auditValue);
   }

   public static void addFeatureAudit(Long productId, String featureName, JSONObject auditValue) {
      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProductFeatureAudit", "PRODUCT_ID"), productId, 0);
         cri = cri.and(new Criteria(Column.getColumn("ADSProductFeatureAudit", "FEATURE_NAME"), featureName, 0, false));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureAudit", cri);
         Row r = dO.getRow("ADSProductFeatureAudit");
         if (r == null) {
            r = new Row("ADSProductFeatureAudit");
            r.set("PRODUCT_ID", productId);
            r.set("FEATURE_NAME", featureName);
            r.set("AUDIT_VALUE", auditValue);
            dO.addRow(r);
         } else {
            r.set("AUDIT_VALUE", auditValue);
            dO.updateRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var6) {
         out.log(Level.INFO, "", var6.getMessage());
      }
   }

   public static JSONObject getFeatureAudit(String featureName) {
      return getFeatureAudit(CommonUtil.getProductId(), featureName);
   }

   public static JSONObject getFeatureAudit(Long productId, String featureName) {
      JSONObject auditData = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProductFeatureAudit", "PRODUCT_ID"), productId, 0);
         cri = cri.and(new Criteria(Column.getColumn("ADSProductFeatureAudit", "FEATURE_NAME"), featureName, 0, false));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureAudit", cri);
         Iterator it = dO.getRows("ADSProductFeatureAudit");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            auditData = new JSONObject((String)r.get("AUDIT_VALUE"));
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "", var7.getMessage());
      }

      return auditData;
   }

   public static JSONObject getAllFeatureAudit(String featureName) {
      JSONObject auditData = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProductFeatureAudit", "FEATURE_NAME"), featureName, 0, false);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureAudit", cri);
         Iterator it = dO.getRows("ADSProductFeatureAudit");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String productTagName = CommonUtil.getProductTagName((Long)r.get("PRODUCT_ID"));
            JSONObject audit = new JSONObject((String)r.get("AUDIT_VALUE"));
            auditData.put(productTagName, audit.toString());
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "", var8.getMessage());
      }

      return auditData;
   }

   public static boolean getProductFeatureStatus(String featureName) {
      return getProductFeatureStatus(CommonUtil.getProductId(), featureName);
   }

   public static String getProductFeatureParams(Long productId, String featureName) {
      String params = "";

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductFeatureConfig", "FEATURE_NAME"), featureName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductFeatureConfig", "PRODUCT_ID"), productId, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureConfig", c);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSProductFeatureConfig");
            params = row.get("ADDITONAL_PARAMS") != null ? (String)row.get("ADDITONAL_PARAMS") : null;
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Error in getting ProductFeatures : " + var6.getMessage());
      }

      return params;
   }

   public static boolean getProductFeatureStatus(Long productId, String featureName) {
      boolean isEnabled = Boolean.FALSE;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductFeatureConfig", "FEATURE_NAME"), featureName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductFeatureConfig", "PRODUCT_ID"), productId, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureConfig", c);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSProductFeatureConfig");
            isEnabled = (Boolean)row.get("IS_ENABLED");
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Error in getting ProductFeatures : " + var6.getMessage());
      }

      return isEnabled;
   }

   public static void setProductFeatureStatus(String featureName, boolean status) {
      setProductFeatureStatus(featureName, status, null, CommonUtil.getProductId());
   }

   public static void setProductFeatureStatus(String featureName, boolean status, String params) {
      setProductFeatureStatus(featureName, status, params, CommonUtil.getProductId());
   }

   public static void setProductFeatureStatus(String featureName, boolean status, String params, Long productId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSProductFeatureConfig", "FEATURE_NAME"), featureName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSProductFeatureConfig", "PRODUCT_ID"), productId, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSProductFeatureConfig", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getRow("ADSProductFeatureConfig");
            r.set("IS_ENABLED", status);
            r.set("ADDITONAL_PARAMS", params);
            dataObject.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         } else {
            dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            Row row = new Row("ADSProductFeatureConfig");
            row.set("PRODUCT_ID", productId);
            row.set("FEATURE_NAME", featureName);
            row.set("IS_ENABLED", status);
            row.set("ADDITONAL_PARAMS", params);
            dataObject.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Error in Setting ProductFeature");
      }
   }

   public static void resetProductFeatures() {
      productFeatures = null;
   }

   public static boolean isFeatureEnabled(Long productId, String featureName) {
      try {
         JSONObject featureDetail = getFeatureDetails(productId, featureName);
         if (featureDetail.has("IS_ENABLED")) {
            return featureDetail.getBoolean("IS_ENABLED");
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
      }

      return false;
   }

   public static boolean isFeatureEnabled(String featureName) {
      return isFeatureEnabled(CommonUtil.getProductId(), featureName);
   }

   public static boolean isFeatureConfigured(String featureName) {
      try {
         return ObjectFactory.getInstance().getFeatureAdapter().isConfigured(featureName);
      } catch (Exception var2) {
         out.log(Level.INFO, "", (Throwable)var2);
         return false;
      }
   }
}
