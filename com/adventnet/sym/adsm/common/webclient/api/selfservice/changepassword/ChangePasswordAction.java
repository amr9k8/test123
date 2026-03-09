package com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword;

import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.ChangePasswordImpl;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.UserMustChangePwdImpl;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.security.SecurityHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangePasswordAction extends DispatchAction implements ChangePasswordConstants {
   private static Logger logger = Logger.getLogger(ChangePasswordAction.class.getName());

   public static ActionForward changePassword(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String moduleName = "DirectoryUpdate";
      JSONObject responseObj = new JSONObject();

      try {
         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            ADSSPAPIUtil.setLicenseError(request);
            return mapping.findForward("success");
         }

         logger.log(Level.INFO, "API:ChangePassword calling ChangePasswordImpl");
         request.setAttribute("MOBILE_API_ACCESS", true);
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            responseObj.put(
               "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
            );
            return mapping.findForward("success");
         }

         if (MobileUtil.isNativeApp(request)) {
            MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
         }

         ChangePasswordImpl cImpl = new ChangePasswordImpl();
         responseObj = cImpl.excute(request, response);
         if (request.getParameter("OK") == null && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
            SecurityHandler.setEncryptionKeyDetails(request.getSession(), responseObj);
         }

         if (MobileUtil.isAutoLoginEnabled()) {
            JSONArray statusArray = responseObj.getJSONArray("STATUS");
            if (statusArray.length() > 0) {
               JSONObject adStatus = statusArray.getJSONObject(0);
               if (com.manageengine.adssp.server.mobile.MobileUtil.isADEnable(request) && adStatus.optString("TYPE", null).equals("SUCCESS")) {
                  String agent = request.getHeader("user-agent");
                  if (agent.contains("NAPP")) {
                     HttpSession session = request.getSession();
                     Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
                     if (loginId != null) {
                        AuthTokenHandler.expireAndGenerateAuthToken(loginId, session, request, responseObj, false, true);
                     }
                  }
               }
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      responseObj.put("BUILD_NO", CommonUtil.getBuildNumber());
      ChangePasswordUtil.changePasswordResponse(request, responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward UMCP(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String moduleName = "DirectoryUpdate";

      try {
         logger.log(Level.INFO, "API:UMCP calling ChangePasswordImpl");
         request.setAttribute("MOBILE_API_ACCESS", true);
         Boolean isUMCPRequest = request.getSession().getAttribute("IS_UMCP_REQUEST") != null
            ? (Boolean)request.getSession().getAttribute("IS_UMCP_REQUEST")
            : false;
         if (!isUMCPRequest) {
            logger.log(Level.SEVERE, "API:UMCP calling without auth context");
            throw new Exception();
         }

         if (request.getParameter("umcp") == null) {
            logger.log(Level.INFO, "API:UMCP calling View");
            responseObj.put("FORWARD", "UMCP");
            UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
            umcpImpl.fillRequest(request, responseObj);
            if (MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
               SecurityHandler.setEncryptionKeyDetails(request.getSession(), responseObj);
            }
         } else {
            logger.log(Level.INFO, "API:UMCP calling ChangePassword");
            UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
            responseObj = umcpImpl.changePassword(request, response);
            responseObj.put("FORWARD", "UMCP");
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      responseObj.put("BUILD_NO", CommonUtil.getBuildNumber());
      ChangePasswordUtil.UMCPResponse(request, responseObj);
      return mapping.findForward("success");
   }
}
