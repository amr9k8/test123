package com.manageengine.ads.fw.onpremise.resetpassword;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ForcePasswordResetUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static JSONObject forcePswdResetParams = null;

   public static JSONObject getResetPasswordParamValue(Long productId) {
      JSONObject params = new JSONObject();

      try {
         if (forcePswdResetParams == null) {
            forcePswdResetParams = getResetPasswordParams(productId);
         }

         params = forcePswdResetParams.getJSONObject(String.valueOf(productId));
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in ForcePswdResetUtil : ", (Throwable)var3);
      }

      return params;
   }

   public static String getResetPasswordParamValue(String paramName) {
      try {
         JSONObject params = getResetPasswordParamValue(CommonUtil.getProductId());
         return params.optString(paramName, null);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in ForcePswdResetUtil : ", (Throwable)var2);
         return null;
      }
   }

   public static void refreshDataSet() {
      forcePswdResetParams = null;
   }

   public static String getResetPasswordParamValue(Long productId, String paramName) {
      try {
         JSONObject params = getResetPasswordParamValue(productId);
         if (params.has(paramName)) {
            return params.optString(paramName, null);
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in ForcePswdResetUtil : ", (Throwable)var3);
      }

      return null;
   }

   public static String getResetPasswordParamValue(String paramName, String defaultValue) {
      String value = getResetPasswordParamValue(paramName);
      return value != null ? value : defaultValue;
   }

   public static JSONObject getResetPasswordParams(Long productId) {
      JSONObject eachParams = new JSONObject();
      JSONObject params = new JSONObject();

      try {
         Criteria criteria = new Criteria(new Column("ADSForcePasswordResetParams", "PRODUCT_ID"), productId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSForcePasswordResetParams", criteria);
         Iterator it = dObj.getRows("ADSForcePasswordResetParams", criteria);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            eachParams.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
         }

         params.put(String.valueOf(productId), eachParams);
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in ForcePswdResetUtil : ", (Throwable)var7);
      }

      return params;
   }

   public static boolean setResetPasswordParamValue(String productId, String paramName, String paramValue) {
      try {
         boolean isNew = false;
         Criteria criteria = new Criteria(Column.getColumn("ADSForcePasswordResetParams", "PRODUCT_ID"), productId, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSForcePasswordResetParams", "PARAM_NAME"), paramName, 0));
         DataObject dObj = DBHandler.getPersistenceObject().get("ADSForcePasswordResetParams", criteria);
         Row row = dObj.getRow("ADSForcePasswordResetParams");
         if (row == null) {
            row = new Row("ADSForcePasswordResetParams");
            row.set("PRODUCT_ID", productId);
            row.set("PARAM_NAME", paramName);
            isNew = true;
         }

         row.set("PARAM_VALUE", paramValue);
         if (isNew) {
            dObj.addRow(row);
         } else {
            dObj.updateRow(row);
         }

         DBHandler.getPersistenceObject().update(dObj);
         forcePswdResetParams = null;
         return true;
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in ForcePswdResetUtil : ", (Throwable)var7);
         return false;
      }
   }

   public static void sendPasswordChangeMailAlert() {
      if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET") && !ForcePasswordResetHandler.isDefaultAdminPasswordChanged()) {
         Long productId = CommonUtil.getProductId();
         String mailSubject = getResetPasswordParamValue("PASSWORD_RESET_ALERT_MAIL_SUBJECT");
         String mailContent = getResetPasswordParamValue("PASSWORD_RESET_ALERT_MAIL_CONTENT");
         ForcePasswordResetHandler.sendAlertMail(mailSubject, mailContent);
      }
   }
}
