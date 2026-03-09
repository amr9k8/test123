package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class Applications extends DispatchAction {
   Logger log = Logger.getLogger(Applications.class.getName());

   public ActionForward unspecified(ActionMapping actionMapping, ActionForm actionForm, HttpServletRequest request, HttpServletResponse response) throws Exception {
      request.setAttribute("selected_mdm_step", IOSProfileConfigHandler.getStepfromDB());
      request.setAttribute("TOTAL_RECORDS", ApplicationHandler.getAppCount(null));
      return actionMapping.findForward("appcatalog");
   }

   public ActionForward sync(ActionMapping actionMapping, ActionForm actionForm, HttpServletRequest request, HttpServletResponse response) throws Exception {
      this.log.log(Level.INFO, "Starting to Sync all devices' status");
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      JSONObject jSTATUS = ApplicationHandler.syncAll();
      request.setAttribute("RESPONSE", ApplicationHandler.getI18NStatus(rb, jSTATUS).toString());
      return actionMapping.findForward("success");
   }
}
