package com.manageengine.ads.fw.common.service.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONException;
import org.json.JSONObject;

public class ProductUniqueSeqGenerator {
   private static final Logger LOGGER = Logger.getLogger(ProductUniqueSeqGenerator.class.getName());
   private static String seqNumber = null;
   private static final String SEQ_PARAM_NAME = "PRODUCT_SEQ_NO";
   protected static final String FORMAT = "%s-%d-%s-%d";
   protected static final String LIMITEDSTR = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   protected static final Integer LENGTH = 8;
   private static final SecureRandom RAMDOM = new SecureRandom();

   public static String getCurrentSeqNumber() {
      if (seqNumber == null) {
         rePopulateProductSeqNumber();
      }

      return seqNumber;
   }

   public static void rePopulateProductSeqNumber() {
      try {
         checkAndLoadSeqNumber();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while re-populating product sequence No. :", (Throwable)var1);
      }
   }

   private static void checkAndLoadSeqNumber() throws DataAccessException, JSONException {
      Criteria criteria = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "PRODUCT_SEQ_NO", 0);
      DataObject dobj = DBHandler.getPersistenceObject().get("ADSProductParams", criteria);
      if (dobj.isEmpty()) {
         Long productID = CommonUtil.getProductId();
         seqNumber = createNewSequenceNumber(productID);
         CommonUtil.setProductParamValue(String.valueOf(productID), "PRODUCT_SEQ_NO", seqNumber);
      } else {
         seqNumber = dobj.getFirstValue("ADSProductParams", "PARAM_VALUE").toString();
      }
   }

   private static String createNewSequenceNumber(Long productID) throws DataAccessException, JSONException {
      String tag_Name = null;
      JSONObject productDetails = CommonUtil.getADSProductDetails(CommonUtil.getProductName());
      if (productDetails != null && productDetails.has("TAG_NAME")) {
         tag_Name = productDetails.optString("TAG_NAME", null);
      }

      Long decimal = System.nanoTime();
      char[] fields = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
      return String.format("%s-%d-%s-%d", tag_Name != null ? tag_Name : "ADS", productID, getRandomText(LENGTH, fields, RAMDOM), decimal);
   }

   public static String getRandomText(int count, char[] chars, SecureRandom random) {
      int start = 0;
      int end = chars.length;
      if (count == 0) {
         return "";
      } else {
         StringBuffer buffer = new StringBuffer();

         for (int gap = end - start; count != 0; count--) {
            buffer.append(chars[random.nextInt(gap) + start]);
         }

         return buffer.toString();
      }
   }

   public static String generateUniqueIdentifier() {
      try {
         String timestamp = String.valueOf(System.currentTimeMillis());
         String randNumber = UUID.randomUUID().toString();
         return DigestUtils.shaHex(timestamp + randNumber);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while generating UID", (Throwable)var2);
         return null;
      }
   }
}
