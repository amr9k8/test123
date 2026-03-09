package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.URLEncoder;
import java.util.HashSet;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProductComponentUtil {
   private static final Logger LOGGER = Logger.getLogger(ProductComponentUtil.class.getName());
   private static final ADSCache<Long, Boolean> PRODUCT_COMP_CACHE = new ADSCache<>();
   private static final ADSCache<Long, Long> CHILD_PROD_COUNT_CACHE = new ADSCache<>();
   private static final HashSet<Long> INVALID_PROD_CACHE = new HashSet<>();

   public static boolean hasChildComponents(Long productId) {
      Boolean retVal;
      try {
         retVal = PRODUCT_COMP_CACHE.get(productId);
         if (retVal == null) {
            retVal = false;
            Criteria cri = new Criteria(Column.getColumn("ADSProductComponents", "PRODUCT_ID"), productId, 0);
            DataObject dao = CommonUtil.getPersistenceLite().get("ADSProductComponents", cri);
            if (!dao.isEmpty()) {
               retVal = dao.size("ADSProductComponents") > 1 || (Integer)dao.getFirstValue("ADSProductComponents", "TYPE") != 1;
            }

            PRODUCT_COMP_CACHE.put(productId, retVal);
         }
      } catch (DataAccessException var4) {
         retVal = false;
         LOGGER.log(Level.SEVERE, "Exception while checking for hasChildComponents : " + var4.getMessage());
      }

      return retVal;
   }

   public static long getChildProductsCount(Long productId) {
      Long retVal;
      try {
         retVal = CHILD_PROD_COUNT_CACHE.get(productId);
         if (retVal == null) {
            retVal = 0L;
            Criteria cri = new Criteria(Column.getColumn("ADSProductComponents", "PRODUCT_ID"), productId, 0);
            cri = cri.and(new Criteria(Column.getColumn("ADSProductComponents", "TYPE"), 3, 0));
            DataObject dao = CommonUtil.getPersistenceLite().get("ADSProductComponents", cri);
            if (!dao.isEmpty()) {
               retVal = (long)dao.size("ADSProductComponents");
            }

            CHILD_PROD_COUNT_CACHE.put(productId, retVal);
         }
      } catch (DataAccessException var4) {
         retVal = 0L;
         LOGGER.log(Level.SEVERE, "Exception while checking for isDistributed : " + var4.getMessage());
      }

      return retVal;
   }

   public static void clearChildComponentsCache() {
      LOGGER.log(Level.INFO, "Clearing product child component cache");
      PRODUCT_COMP_CACHE.clear();
      CHILD_PROD_COUNT_CACHE.clear();
      INVALID_PROD_CACHE.clear();
   }

   public static boolean isChildProdCompRunning(Long productId, JSONObject requestJson, long selectedComp) {
      boolean isChildProdCompRunning = false;
      if (selectedComp != -1L) {
         try {
            RestAPI restAPI = new RestAPI();
            Properties params = new Properties();
            params.put("request", URLEncoder.encode(requestJson.toString()));
            params.put("selectedProdComp", selectedComp);
            restAPI.execute(productId, "GET_CHILD_PROD_COMP_DETAILS", params);
            JSONObject response = restAPI.getResponseJSON();
            isChildProdCompRunning = response.optBoolean("IS_CHILD_PROD_COMP_RUNNING", false);
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception Checking child product running status : " + var8.getMessage());
            var8.printStackTrace();
         }
      }

      return isChildProdCompRunning;
   }

   public static String getProdCompName(Long origCompId) {
      String name = null;

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProductComponents", "CHILD_COMPONENT_ID"), origCompId, 0);
         DataObject dao = CommonUtil.getPersistenceLite().get("ADSProductComponents", cri);
         if (!dao.isEmpty()) {
            Row row = dao.getFirstRow("ADSProductComponents");
            name = (String)row.get("NAME");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getProdCompName", var5.getMessage());
      }

      return name;
   }

   public static boolean isValidProduct(Long productId) {
      try {
         if (INVALID_PROD_CACHE.contains(productId)) {
            return false;
         }

         JSONObject productSettings = JumpToHandler.getProductSettings(CommonUtil.getProductName(productId.toString()));
         productSettings = productSettings.optJSONObject(String.valueOf(productSettings.keys().next()));
         if (!IntegrationUtil.isIntegratedProduct(productSettings)) {
            INVALID_PROD_CACHE.add(productId);
            return false;
         }
      } catch (Exception var2) {
         LOGGER.warning("Exception checking isComponentValid for Product : " + productId + ". Exception : " + var2.getMessage());
      }

      return true;
   }

   public static boolean isProductRunning(Long productId) {
      return JumpToHandler.testConnection(CommonUtil.getProductURL(productId));
   }

   public static final class ADSPRODUCTCOMPONENTS {
      public static final String TABLE = "ADSProductComponents";
      public static final String NAME = "NAME";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String TYPE = "TYPE";
      public static final String CHILD_COMPONENT_ID = "CHILD_COMPONENT_ID";
   }
}
