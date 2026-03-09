package com.manageengine.ads.fw.onpremise.resetpassword;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ResetPasswordHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String resetPasswordURI = null;

   public static String getResetPasswordURI() {
      try {
         if (resetPasswordURI != null) {
            return resetPasswordURI;
         }

         String tableName = "ADSProductAPIs";
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), CommonUtil.getProductId("ManageEngine ADSelfService Plus"), 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "API_NAME"), "RESET_PASSWORD_REDIRECT_URL", 0));
         DataObject dO = CommonUtil.getPersistence().get(tableName, c);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows(tableName);
            if (it.hasNext()) {
               Row row = (Row)it.next();
               resetPasswordURI = (String)row.get("API_URL");
               return resetPasswordURI;
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Error in getResetPasswordURI", (Throwable)var5);
      }

      return resetPasswordURI;
   }

   public static boolean isResetPasswordFeatureEnabled() {
      try {
         JSONObject featuredProducts = FeatureUtil.getFeatures("RESET_PASSWORD");
         Long productId = CommonUtil.getProductId("ManageEngine ADSelfService Plus");
         return featuredProducts.has(String.valueOf(productId))
            && featuredProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED")
            && RestAPIUtil.checkApiExists(productId, "RESET_PASSWORD_REDIRECT_URL");
      } catch (Exception var2) {
         out.log(Level.INFO, "Error in isResetPasswordFeatureEnabled", (Throwable)var2);
         return false;
      }
   }
}
