package com.manageengine.ads.fw.agent.passwordmanager;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class PMHandler {
   private static Logger logger = Logger.getLogger(PMHandler.class.getName());
   public static final String ACCESS_KEY_CHAR_SET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   public static final String AES_256_ALGORITHM = "AES256";
   public static final String AES_128_ALGORITHM = "AES";

   public static String getClassName() {
      try {
         DataObject o = CommonUtil.getPersistence().get("ADSPSAgentSettings", (Criteria)null);
         Row r = null;
         if (!o.isEmpty()) {
            r = o.getFirstRow("ADSPSAgentSettings");
            return (String)r.get("PWD_MGR_IMPL_CLASS");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "No rows Found for Agent ID 1");
      }

      return null;
   }

   public static boolean isNewUserAllowed() {
      try {
         String tableName = "ADSPSAgentSettings";
         DataObject dObj = CommonUtil.getPersistence().get("ADSPSAgentSettings", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("ADSPSAgentSettings");
            return (Boolean)r.get("IS_NEW_USER_ALLOWED");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static JSONObject getOTPAlgorithm() {
      try {
         JSONObject otpDetails = new JSONObject();
         DataObject obj = CommonUtil.getPersistence().get("ADSPSAgentSettings", (Criteria)null);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSPSAgentSettings");
            otpDetails.put("ALGORITHM", (String)r.get("ALGORITHM"));
            otpDetails.put("SECRET_KEY", (String)r.get("SECRET_KEY"));
            return otpDetails;
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occured during retrieval of secretKey and Algorithm");
      }

      return null;
   }

   public static String getSyncAgentAccessKey(Boolean regenerateAccessKey) {
      try {
         Row r = DBUtil.getFirstRow("ADSPSAgentSettings", (Criteria)null);
         if (r != null) {
            regenerateAccessKey = StrUtil.isEmpty((String)r.get("SECRET_KEY")) ? true : regenerateAccessKey;
            if (regenerateAccessKey) {
               logger.log(Level.INFO, "getSyncAgentAccessKey :: Generating new Access key for sync Agent");
               String accessKey = StrUtil.generateUniqueCode(
                  40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", StringUtil.SecureRandomDRBGType.CTR_DRBG
               );
               DBUtil.updateColumn("ADSPSAgentSettings", (Criteria)null, "SECRET_KEY", accessKey);
               return accessKey;
            }

            return (String)r.get("SECRET_KEY");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occured while updating or getting accessKey  for sync agent");
         var3.printStackTrace();
      }

      return null;
   }

   public static void deleteAgentDetails(String domainName, String machineName) {
      try {
         logger.log(
            Level.INFO, "deleteAgentDetails :: Going to remove the Encryption key configured for the agent running in " + machineName + " of the" + domainName
         );
         Criteria crit = new Criteria(Column.getColumn("ADSAgentDetails", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSAgentDetails", "MACHINE_NAME"), machineName, 0));
         CommonUtil.getPersistence().delete(crit);
         logger.log(
            Level.INFO,
            "deleteAgentDetails :: Encryption key configured for the agent running in " + machineName + "of the" + domainName + "has been removed from DB."
         );
      } catch (Exception var3) {
         logger.log(Level.INFO, "deleteAgentDetails :: Exception occured in removeEntry. No rows Found for IP_ADDRESS given");
      }
   }

   public static void addAgentDetails(String ipAddr, String machineName, String domainName, String encryptionType, String encryptionSalt, String version) {
      try {
         logger.log(Level.INFO, "addAgentDetails :: Going to add the agent details for the " + machineName + " of the" + domainName);
         DataObject dObj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSAgentDetails");
         r.set("IP_ADDRESS", ipAddr);
         r.set("MACHINE_NAME", machineName);
         r.set("DOMAIN_NAME", domainName);
         r.set("ENCRYPTION_TYPE", encryptionType);
         r.set("ENCRYPTION_SALT", encryptionSalt);
         r.set("VERSION", version);
         dObj.addRow(r);
         CommonUtil.getPersistence().update(dObj);
         logger.log(Level.INFO, "addAgentDetails :: Successfully added the agent details for the " + machineName + " of the" + domainName);
      } catch (Exception var8) {
         logger.log(Level.INFO, "addAgentDetails :: Exception occured in addEntry. No rows Found for IP_ADDRESS given");
      }
   }

   public static String getEncryptionKey(String domainName, String machineName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSAgentDetails", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSAgentDetails", "MACHINE_NAME"), machineName, 0));
         DataObject o = CommonUtil.getPersistence().get("ADSAgentDetails", crit);
         Row r = null;
         if (!o.isEmpty()) {
            r = o.getFirstRow("ADSAgentDetails");
            return (String)r.get("ENCRYPTION_SALT");
         } else {
            return null;
         }
      } catch (Exception var5) {
         return null;
      }
   }

   public static boolean isValidKey(String key, String salt) {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSPSAgentSettings", (Criteria)null);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSPSAgentSettings");
            Mac mac = Mac.getInstance((String)r.get("ALGORITHM"));
            SecretKeySpec secret = new SecretKeySpec(salt.getBytes("US-ASCII"), mac.getAlgorithm());
            mac.init(secret);
            String signature = new String(Base64.encodeBase64(mac.doFinal(salt.getBytes("US-ASCII"))));
            return signature.equals(key);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception occured during Sercret key validation");
      }

      return false;
   }
}
