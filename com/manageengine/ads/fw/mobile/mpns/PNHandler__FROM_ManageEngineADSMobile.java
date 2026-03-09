package com.manageengine.ads.fw.mobile.mpns;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PNHandler implements PNConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private static String retrieveValue(String columnName) {
      String value = "";

      try {
         DataObject mpnsSettingsObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPNSSettings", (Criteria)null);
         Iterator settingsIterator = mpnsSettingsObj.getRows("ADSMPNSSettings");
         if (settingsIterator.hasNext()) {
            Row settingsRow = (Row)settingsIterator.next();
            value = settingsRow.get(columnName) + "";
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return value;
   }

   public static PNInterface getPushNotificationInstance(String platform) throws Exception {
      return (PNInterface)Class.forName(platform).getConstructor(null).newInstance(null);
   }

   public static JSONObject fetchKeys(String appConfigID) throws ClassNotFoundException {
      JSONObject fetchedKeys = null;

      try {
         String[] keys = appConfigID.split("-");
         Criteria platformCrit = new Criteria(Column.getColumn("ADSMPNSPlatformDetails", "MPNS_PLATFORM"), keys[1].trim(), 0);
         DataObject platformDataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPNSPlatformDetails", platformCrit);
         if (!platformDataObj.isEmpty()) {
            Row platformDetRow = platformDataObj.getFirstRow("ADSMPNSPlatformDetails");
            platformCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_PLATFORM"), keys[1], 0);
            Criteria bunldIdCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_BUNDLE_ID"), keys[0], 0);
            bunldIdCrit = bunldIdCrit.and(platformCrit);
            DataObject applicationDataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileApplications", bunldIdCrit);
            if (!applicationDataObj.isEmpty()) {
               fetchedKeys = new JSONObject();
               Row applicationDetFirstRow = applicationDataObj.getFirstRow("ADSMobileApplications");
               fetchedKeys.put("MAPP_SECURITY_KEY", decryptParams(applicationDetFirstRow.get("MAPP_SECURITY_KEY").toString()));
               fetchedKeys.put("MPNS_IMPL_CLASS", platformDetRow.get("MPNS_IMPL_CLASS"));
               fetchedKeys.put("MAPP_CERTIFICATE_DIR", applicationDetFirstRow.get("MAPP_CERTIFICATE_DIR"));
               fetchedKeys.put("MAPP_BUNDLE_ID", applicationDetFirstRow.get("MAPP_BUNDLE_ID"));
               fetchedKeys.put("MAPP_PROJECT_ID", applicationDetFirstRow.get("MAPP_PROJECT_ID"));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return fetchedKeys;
   }

   public static JSONObject getThreadLimit(JSONObject configData) {
      try {
         int deviceTokenCount = Integer.parseInt(retrieveValue("DEVICE_TOKEN_COUNT"));
         int threadPoolSize = Integer.parseInt(retrieveValue("THREAD_POOL_SIZE"));
         configData.put("DEVICE_TOKEN_LIMIT", deviceTokenCount);
         configData.put("THREAD_POOL_SIZE", threadPoolSize);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return configData;
   }

   public static String decryptParams(String receivedParams) throws Exception {
      byte[] receivedDataByte = Base64.decodeBase64(receivedParams);
      String receivedDataString = new String(ADSNativeHandler.decryptBytes(receivedDataByte));
      return receivedDataString.trim();
   }

   public static List<String> convertJSONArray2List(JSONArray inputArray) throws JSONException {
      List<String> outputList = new ArrayList<>();
      int length = inputArray.length();

      for (int i = 0; i < length; i++) {
         outputList.add(inputArray.optString(i).toString());
      }

      return outputList;
   }
}
