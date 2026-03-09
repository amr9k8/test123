package com.manageengine.ads.fw.security;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SecretHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String tableName = "ADSSecretKeys";
   private static JSONObject secretKeys = new JSONObject();

   public static String getSecret(String key) {
      String secretKey = null;

      try {
         if (secretKeys.has(key)) {
            secretKey = secretKeys.optString(key, null);
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in getSecret" + var3.getMessage());
      }

      return secretKey;
   }

   private static JSONObject getSecretKeys() {
      JSONObject secretKeys = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               secretKeys.put((String)row.get("SECRET_KEY"), row.get("SECRET_VALUE"));
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in getSecretKeys" + var4.getMessage());
      }

      return secretKeys;
   }

   public static void removeADSSecretKeysNonUVHValues() {
      try {
         String ADSSECRETKEY_TABLE = "ADSSecretKeys";
         String SECRET_ID = "SECRET_ID";
         String SECRET_KEY = "SECRET_KEY";
         ArrayList<Long> uvhSecretIds = new ArrayList<>();
         Criteria uvhCri = new Criteria(Column.getColumn("UVHValues", "TABLE_NAME"), "ADSSecretKeys", 0);
         uvhCri = uvhCri.and(new Criteria(Column.getColumn("UVHValues", "COLUMN_NAME"), "SECRET_ID", 0, false));
         DataObject uvhDo = CommonUtil.getPersistence().get("UVHValues", uvhCri);
         if (!uvhDo.isEmpty()) {
            Iterator it = uvhDo.getRows("UVHValues");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               uvhSecretIds.add((Long)row.get("GENVALUES"));
            }
         }

         Criteria uvhSecKeyCri = new Criteria(Column.getColumn("ADSSecretKeys", "SECRET_ID"), uvhSecretIds.toArray(), 8);
         DataObject uvhSecKeyDo = CommonUtil.getPersistence().get("ADSSecretKeys", uvhSecKeyCri);
         Criteria nonuvhSecKeyCri = new Criteria(Column.getColumn("ADSSecretKeys", "SECRET_ID"), uvhSecretIds.toArray(), 9);
         DataObject nonuvhSecKeyDo = CommonUtil.getPersistence().get("ADSSecretKeys", nonuvhSecKeyCri);
         if (!nonuvhSecKeyDo.isEmpty() && !uvhSecKeyDo.isEmpty() && uvhSecretIds.size() > 0) {
            Iterator it = secretKeys.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               Criteria cri = new Criteria(Column.getColumn("ADSSecretKeys", "SECRET_KEY"), key, 0);
               Row uvhRow = uvhSecKeyDo.getRow("ADSSecretKeys", cri);
               Row nonuvhRow = nonuvhSecKeyDo.getRow("ADSSecretKeys", cri);
               if (uvhRow != null && nonuvhRow != null) {
                  CommonUtil.getPersistence().delete(nonuvhRow);
               }
            }
         }

         secretKeys = getSecretKeys();
      } catch (Exception var15) {
         out.log(Level.INFO, "Exception in updateADSSecretKeys:" + var15.getMessage());
      }
   }

   static {
      secretKeys = getSecretKeys();
   }
}
