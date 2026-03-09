package com.adventnet.sym.adsm.common.webclient.api.tfa;

import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.mfa.MFAServlet;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import java.io.PrintWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;
import sun.misc.BASE64Decoder;

public class WLTFAAction extends DispatchAction {
   private static Logger logger = Logger.getLogger(WLTFAAction.class.getName());

   public static ActionForward isTFAEnabled(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
         response.setStatus(403);
         response.getWriter().println("MFA_STATUS=EXCEPTION");
         return mapping.findForward(null);
      } else {
         String typeOfOS = request.getParameter("OS");
         String version = request.getParameter("version");
         int[] versionMapInt = LogonAgentInstallationHandler.parseAgentVersion(version);
         boolean isResponseChangedAgent = LogonAgentInstallationHandler.isAgentVersionSupported(
            versionMapInt, typeOfOS, new int[]{5, 8, 0}, new int[]{2, 2, 0}, new int[]{1, 4, 0}
         );
         String result = isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE";
         String machineMFAUsageScenario = request.getParameter("mfaUsageScenario");
         Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(machineMFAUsageScenario);
         boolean isLicensed = LicenseComponentUtil.isFeatureLicensed(LogonAgentUtils.getWindowsFeatureType(mfaUsageScenarioBitVal));
         String domainName = request.getParameter("domain");
         byte[] decodedDomain = new BASE64Decoder().decodeBuffer(domainName);
         domainName = new String(decodedDomain);
         if (isLicensed
            && LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0
            && LogonAgentInstallationHandler.isWindowServer(request.getParameter("machineName"), domainName)) {
            isLicensed = isLicensed && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_WINDOWS_SERVER_MFA);
         }

         if (!isLicensed) {
            logger.log(Level.INFO, "MFAServlet :: doPreAuth : feature is not allowed for the current license : Windows MFA");
            response.getWriter().println(result);
            return mapping.findForward(null);
         } else {
            MFAServlet.getInstance().checkForTFA(request, response);
            return mapping.findForward(null);
         }
      }
   }

   public static ActionForward isOWAMFAEnabled(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      boolean isEMFAModuleLicensed = LicenseManager.getInstance().isModuleLicensed("ENDPOINT_MFA");
      if (isEMFAModuleLicensed && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_OWA_MFA)) {
         MFAServlet.getInstance().checkForOWAMFA(request, response);
         return mapping.findForward(null);
      } else {
         logger.log(Level.INFO, "MFAServlet :: doPreAuth : feature is not allowed for the current license : OWA MFA");
         CommonUtil.setResponseJSON(response, new JSONObject().put("status", "FALSE").toString());
         return mapping.findForward(null);
      }
   }

   public static ActionForward isSSLEnabled(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
         response.sendError(403);
         return mapping.findForward(null);
      } else {
         PrintWriter out = response.getWriter();

         try {
            boolean enableSSLCurrent = ADSMPersUtil.checkSSL();
            int currentSSLPort = SDInstallUtil.getSSLPort();
            if (enableSSLCurrent) {
               out.println("T" + currentSSLPort);
            } else {
               out.println("F" + currentSSLPort);
            }
         } catch (Exception var7) {
            var7.printStackTrace();
         }

         return mapping.findForward(null);
      }
   }
}
