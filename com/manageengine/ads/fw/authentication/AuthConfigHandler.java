package com.manageengine.ads.fw.authentication;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AuthConfigHandler {
   public static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getBlockUserSettings() {
      JSONObject settings = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSBlockUserConfig", (Criteria)null);
         if (!dO.isEmpty()) {
            settings = JSONUtil.getTableFirstRowAsJSON(dO, "ADSBlockUserConfig");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception while get Block user details: ", (Throwable)var2);
      }

      return settings;
   }

   public static JSONObject updateBlockUserSettings(JSONObject params) {
      JSONObject status = new JSONObject();

      try {
         if (params.length() != 0) {
            String tableName = "ADSBlockUserConfig";
            DataObject dO = CommonUtil.getPersistence().get(tableName, (Criteria)null);
            Row r = dO.getRow(tableName);
            r.set("IS_ENABLED", params.getBoolean("IS_ENABLED"));
            r.set("MAX_ATTEMPTS", Long.valueOf(params.optString("MAX_ATTEMPTS", null)));
            r.set("RESET_TIME", Long.valueOf(params.optString("RESET_TIME", null)));
            r.set("BLOCKING_DURATION", Long.valueOf(params.optString("BLOCKING_DURATION", null)));
            dO.updateRow(r);
            CommonUtil.getPersistence().update(dO);
            status.put("sSTATUS", "ads.admin.logon.captcha.settings.success");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while setting logon captcha settings: ", (Throwable)var5);
      }

      return status;
   }
}
