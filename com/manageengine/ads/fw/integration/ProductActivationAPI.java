package com.manageengine.ads.fw.integration;

import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ProductActivationAPI {
   private static volatile ProductActivationAPI instance = null;

   public static ProductActivationAPI getInstance() {
      if (instance == null) {
         synchronized (ProductActivationAPI.class) {
            if (instance == null) {
               instance = new ProductActivationAPI();
            }
         }
      }

      return instance;
   }

   public String activateProduct(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();
      String pName = request.getParameter("pName");
      if (ProductActivationHandler.activateProduct(pName)) {
         status.put("sSTATUS", rb.getString("ads.common.text.success"));
      } else {
         status.put("eSTATUS", rb.getString("ads.common.text.fail"));
      }

      response.getWriter().write(status.toString());
      return null;
   }

   public String startProduct(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();
      String productName = request.getParameter("productName");
      if (HAHandler.isHAEnabled() && !HAHandler.isMasterServer()) {
         status.put("eSTATUS", rb.getString("ads.home.layout.promotion.ha.activated.failed.msg"));
      } else if (ProductActivationHandler.startProduct(productName)) {
         status.put("sSTATUS", rb.getString("ads.admin.personalize.message.success"));
      } else {
         String supportMailId = rb.getString("ads.common.text.email");
         status.put(
            "eSTATUS", MessageFormat.format(rb.getString("ads.home.layout.promotion.startup_failed"), CommonUtil.getProductDisplayName(), supportMailId)
         );
      }

      response.getWriter().write(status.toString());
      return null;
   }
}
