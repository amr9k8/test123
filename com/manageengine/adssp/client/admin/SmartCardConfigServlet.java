package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import java.util.ArrayList;
import java.util.HashSet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SmartCardConfigServlet extends HttpServlet {
   private static volatile SmartCardConfigServlet instance = null;

   public static SmartCardConfigServlet getInstance() {
      if (instance == null) {
         synchronized (SmartCardConfigServlet.class) {
            if (instance == null) {
               instance = new SmartCardConfigServlet();
            }
         }
      }

      return instance;
   }

   public void enableDisableSmartCardConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();

      try {
         Long smartCardId = Long.valueOf(request.getParameter("SMARTCARD_ID"));
         Boolean isEnabled = Boolean.valueOf(request.getParameter("IS_ENABLED"));
         Boolean isSmartCardConfigEnabledOld = SmartCardHandler.isAnySmartCardConfigEnabled();
         HashSet<String> allowedDomainList = new HashSet<>(ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId()));
         ArrayList<String> linkedDomainList = SmartCardHandler.getAllLinkedDomains(smartCardId);
         if (!allowedDomainList.containsAll(linkedDomainList)) {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.multiple_domain_match.enable_disable_failed");
            CommonUtil.setResponseJSON(response, result.toString());
            return;
         }

         if (SmartCardHandler.enableDisableSmartCardConfig(smartCardId, isEnabled)) {
            Boolean isSmartCardConfigEnabledNew = SmartCardHandler.isAnySmartCardConfigEnabled();
            if (isEnabled) {
               result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_success");
            } else {
               result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.disable_success");
            }

            if (isSmartCardConfigEnabledOld != isSmartCardConfigEnabledNew) {
               FeatureUtil.setProductFeatureStatus("SMARTCARD_AUTHENTICATION", isEnabled);
            }

            if (isEnabled && isSmartCardConfigEnabledOld != isSmartCardConfigEnabledNew && !SmartCardConfigHandler.isSmartCardAssociatedForTFA()) {
               SmartCardHandler.enableDisableSmarCard(isEnabled);
               result.put("SMARTCARD_NEEDS_RESTART", SmartCardHandler.getIsRestartRequired());
            } else if (!isEnabled && !isSmartCardConfigEnabledNew && !SmartCardConfigHandler.isSmartCardAssociatedForTFA()) {
               SmartCardHandler.enableDisableSmarCard(isEnabled);
               result.put("SMARTCARD_NEEDS_RESTART", SmartCardHandler.getIsRestartRequired());
            }

            result.put("SMARTCARD_ID", smartCardId);
            result.put("IS_ENABLED", isEnabled);
         } else {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_disable_failed");
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, result.toString());
   }

   public void deleteSmartCardConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();

      try {
         Long smartCardId = Long.valueOf(request.getParameter("SMARTCARD_ID"));
         ArrayList<String> linkedDomainList = SmartCardHandler.getAllLinkedDomains(smartCardId);
         ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
         HashSet<String> allowedDomainsListSet = new HashSet<>(allowedDomainsList);
         boolean isDeleteAll = allowedDomainsListSet.containsAll(linkedDomainList);
         if (isDeleteAll) {
            SmartCardHandler.deleteSmartCardDetails(smartCardId);
         } else {
            SmartCardHandler.deleteSmartCardDetails(smartCardId, allowedDomainsList);
         }

         if (SmartCardHandler.getTotalSmartCardCount() == 0L && !SmartCardConfigHandler.isSmartCardAssociatedForTFA()) {
            SmartCardHandler.enableDisableSmarCard(Boolean.FALSE);
         }

         result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.delete_smartcard_success");
         result.put("SMARTCARD_ID", smartCardId);
      } catch (Exception var9) {
         result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.delete_smartcard_failed");
      }

      CommonUtil.setResponseText(response, result.toString());
   }
}
