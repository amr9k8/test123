package com.manageengine.ads.fw.promotion;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLConnection;
import java.util.Collection;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class PromotionHandler implements PromotionConstants {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getFooterPromotion(Long userId) {
      try {
         String productName = CommonUtil.getProductName();
         String countryCriteria = CreatorCriteriaUtil.getCountriesCriteria("COUNTRY", "EXCLUDED_COUNTRIES");
         String productNameCriteria = "PRODUCT_NAME==\"" + productName + "\"";
         String enabledForCriteria = CreatorCriteriaUtil.getRegisterUserCriteria("ENABLED_FOR", false);
         String creatorCriteria = productNameCriteria + " && " + countryCriteria + " && " + enabledForCriteria;
         JSONArray promotionsArray = CreatorAPIHandler.getAllData("FOOTER_PROMOTION", "Web_Notification_Report", creatorCriteria);
         if (promotionsArray != null && promotionsArray.length() > 0) {
            JSONObject viewedData = getAuditDetails(userId, STATUS_VIEWED);
            JSONObject closedData = getAuditDetails(userId, STATUS_CLOSED);

            for (int i = 0; i < promotionsArray.length(); i++) {
               JSONObject promotionData = promotionsArray.getJSONObject(i);
               if (!viewedData.has(promotionData.optString("PROMOTION_ID", null)) && !closedData.has(promotionData.optString("PROMOTION_ID", null))) {
                  storeImage(promotionData);
                  return filterPromotionData(promotionData);
               }
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in PromotionHandler.getFooterPromotion():" + var11.getMessage());
      }

      return null;
   }

   public static void updateFooterViewCount(String promotionId) {
      try {
         String criteria = "PROMOTION_ID==" + promotionId;
         Boolean isLicensedUser = CreatorCriteriaUtil.isLicensedUser();
         String columnName = isLicensedUser ? "CUSTOMERS_VIEW_COUNT" : "LEADS_VIEW_COUNT";
         JSONObject params = new JSONObject();
         params.put(columnName, "-1");
         CreatorAPIHandler.updateData("FOOTER_PROMOTION", "Web_Notification_Report", params, criteria);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in PromotionHandler.updateFooterViewCount():" + var5.getMessage());
      }
   }

   private static void storeImage(JSONObject promotionData) throws Exception {
      String fileName = null;

      try {
         String promotionId = promotionData.optString("PROMOTION_ID", null);
         String imageURL = promotionData.optString("IMAGE_URL", null);
         String extension = imageURL.substring(imageURL.lastIndexOf("."));
         URLConnection connection = ADSURLConnection.openADSURLConnection(promotionData.optString("IMAGE_URL", null));
         InputStream is = connection.getInputStream();
         fileName = "promotion_" + promotionId + extension;
         File file = SecurityFileUtil.getFile(
            System.getProperty("server.home") + File.separator + "images" + File.separator + fileName,
            System.getProperty("server.home") + File.separator + "images" + File.separator
         );
         OutputStream os = new FileOutputStream(file);
         byte[] b = new byte[2048];

         int length;
         while ((length = is.read(b)) != -1) {
            os.write(b, 0, length);
         }

         is.close();
         os.close();
         promotionData.put("IMAGE_URL", fileName);
      } catch (Exception var12) {
         try {
            promotionData.put("IMAGE_URL", (Collection)null);
         } catch (Exception var11) {
            var11.printStackTrace();
         }

         out.log(Level.INFO, "Exception in PromotionHandler.storeImage():" + var12.getMessage());
      }
   }

   public static byte[] getPromotionImage(String promotionImageURL) {
      try {
         String fileLocation = "/images/" + promotionImageURL;
         File file = new File(System.getProperty("server.home"), fileLocation);
         return FileUtils.readFileToByteArray(file);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in PromotionHandler.getPromotionImage():" + var3.getMessage());
         return null;
      }
   }

   public static void addPromotionAudit(Long userId, String promotionId, Long status) {
      try {
         Persistence persistence = CommonUtil.getPersistence();
         DataObject dO = persistence.constructDataObject();
         Row row = new Row("ADSPromotionAudit");
         row.set("USER_ID", userId);
         row.set("PROMOTION_ID", Long.parseLong(promotionId));
         row.set("PRODUCT_ID", CommonUtil.getProductId());
         row.set("STATUS_FLAG", status);
         dO.addRow(row);
         persistence.add(dO);
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in PromotionHandler.addPromotionAudit():" + var6.getMessage());
      }
   }

   public static JSONObject getAuditDetails(Long userId, Long statusFlag) {
      JSONObject result = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSPromotionAudit", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         criteria = criteria.and(Column.getColumn("ADSPromotionAudit", "USER_ID"), userId, 0);
         criteria = criteria.and(Column.getColumn("ADSPromotionAudit", "STATUS_FLAG"), statusFlag, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSPromotionAudit", criteria);
         Iterator iterator = dO.getRows("ADSPromotionAudit");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            JSONObject auditEntry = new JSONObject();
            auditEntry.put("AUDIT_ID", row.get("AUDIT_ID"));
            auditEntry.put("PROMOTION_ID", row.get("PROMOTION_ID"));
            auditEntry.put("STATUS_FLAG", row.get("STATUS_FLAG"));
            auditEntry.put("PRODUCT_ID", row.get("PRODUCT_ID"));
            result.put(row.get("PROMOTION_ID").toString(), auditEntry);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in PromotionHandler.getViewedDetails():" + var8.getMessage());
      }

      return result;
   }

   public static JSONObject getPromotionAudit() {
      JSONObject result = new JSONObject();

      try {
         result.put("VIEWED_COUNT", getPromotionAuditCount(STATUS_VIEWED));
         result.put("CLOSED_COUNT", getPromotionAuditCount(STATUS_CLOSED));
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in PromotionHandler.getPromotionAudit():" + var2.getMessage());
      }

      return result;
   }

   public static JSONObject getPromotionAuditCount(Long status) {
      JSONObject result = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSPromotionAudit", "STATUS_FLAG"), status, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSPromotionAudit", criteria);
         Iterator iterator = dO.getRows("ADSPromotionAudit");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String promotionId = row.get("PROMOTION_ID").toString();
            if (result.has(promotionId)) {
               result.put(promotionId, result.getInt(promotionId) + 1);
            } else {
               result.put(promotionId, 1);
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in PromotionHandler.getPromotionAuditCount():" + var7.getMessage());
      }

      return result;
   }

   private static JSONObject filterPromotionData(JSONObject data) {
      JSONObject promotionData = new JSONObject();
      promotionData.put("IMAGE_URL", data.optString("IMAGE_URL"));
      promotionData.put("PROMOTION_ID", data.optString("PROMOTION_ID"));
      promotionData.put("ONCLICK_URL", data.optString("ONCLICK_URL"));
      promotionData.put("PRODUCT_NAME", data.optString("PRODUCT_NAME"));
      promotionData.put("TITLE_TEXT", data.optString("TITLE_TEXT"));
      return promotionData;
   }
}
