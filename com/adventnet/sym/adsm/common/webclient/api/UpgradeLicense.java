package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import com.manageengine.ads.fw.license.LicenseManager;
import java.io.File;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class UpgradeLicense extends Action {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String SUCCESS = "Success";

   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         String licenseContent = request.getParameter("license");
         String serverHome = System.getProperty("user.dir");
         new String(serverHome + File.separator + "license");
         LicenseManager licenseManager = new LicenseManager("ManageEngine ADSelfService Plus", licenseContent);
         String upgradeStatus = LicenseUtil.upgradeLicense(request, licenseManager.getLicenseFileLocation());
         if (upgradeStatus.equals("adssp.tabcomponents.license.upgraded")) {
            upgradeStatus = "Success";
         }

         request.setAttribute("RESPONSE", upgradeStatus);
      } catch (Exception var10) {
         request.setAttribute("RESPONSE", var10.getMessage());
      }

      return mapping.findForward("result");
   }
}
