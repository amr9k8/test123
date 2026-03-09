package com.manageengine.ads.fw.mobile.mobilemanager.enrollment;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang.StringEscapeUtils;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class DeviceEnrollment extends DispatchAction {
   private static Logger logger = Logger.getLogger(DeviceEnrollment.class.getName());

   public ActionForward unspecified(ActionMapping actionMapping, ActionForm actionForm, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         int localPort = request.getLocalPort();
         if (localPort == -1) {
            int var7 = false;
         }

         request.setAttribute("URL", DeviceEnrollHandler.getUrl(request.getLocalPort()));
         request.setAttribute("selected_mdm_step", IOSProfileConfigHandler.getStepfromDB());
      } catch (Exception var6) {
         logger.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return actionMapping.findForward("pmConfig");
   }

   public ActionForward sendMailToUsers(ActionMapping actionMapping, ActionForm actionForm, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray jArr = new JSONArray(StringEscapeUtils.unescapeHtml(request.getParameter("userGUID")));
         String[] userGuids = new String[jArr.length()];

         for (int i = 0; i < jArr.length(); i++) {
            userGuids[i] = jArr.get(i).toString();
         }

         String domainName = request.getParameter("DOMAIN_NAME");
         request.setAttribute("RESPONSE", DeviceEnrollHandler.sendMailToUsers(userGuids, domainName, new JSONObject(), rb).toString());
      } catch (Exception var9) {
         logger.log(Level.WARNING, Arrays.toString((Object[])var9.getStackTrace()));
      }

      return actionMapping.findForward("success");
   }
}
