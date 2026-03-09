package com.manageengine.ads.fw.sso;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class GlobalLogout extends DispatchAction {
   private static Logger out = Logger.getLogger("ADSLogger");

   public ActionForward logoutAll(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettingsWOPC();
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            boolean isIntegrated = settings.has("IS_INTEGRATED") ? settings.getBoolean("IS_INTEGRATED") : false;
            if (isIntegrated) {
               Long productId = settings.getLong("PRODUCT_ID");

               try {
                  RestAPI api = new RestAPI();
                  api.execute(productId, "GLOBAL_LOGOUT");
               } catch (Exception var12) {
                  out.log(Level.INFO, "Unable to logout - ", settings.optString("PRODUCT_NAME", null));
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return mapping.findForward("logoutPage");
   }

   public ActionForward logout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return mapping.findForward("logoutPage");
   }
}
