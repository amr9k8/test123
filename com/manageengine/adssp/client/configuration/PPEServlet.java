package com.manageengine.adssp.client.configuration;

import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PPEServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(PPEServlet.class.getName());
   private static volatile PPEServlet instance = null;

   public static PPEServlet getInstance() {
      if (instance == null) {
         synchronized (PPEServlet.class) {
            if (instance == null) {
               instance = new PPEServlet();
            }
         }
      }

      return instance;
   }

   public void getCustomPPESettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         boolean isSelectedPolicyPresent = false;
         Long policyId = request.getParameter("POLICY_ID") != null
            ? Long.parseLong(request.getParameter("POLICY_ID"))
            : PolicyHandler.getDefaultDomainPolicyID();
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONArray policyDetails = PolicyHandler.getPolicyProps(rb);
         JSONObject selectPolicyData = new JSONObject();

         for (int i = 0; i < policyDetails.length(); i++) {
            JSONObject policyData = policyDetails.getJSONObject(i);
            if ((policyData.getBoolean("CHANGE_PASSWORD") || policyData.getBoolean("RESET_PASSWORD")) && policyId == policyData.optLong("POLICY_ID")) {
               isSelectedPolicyPresent = true;
            }

            if (policyData.getBoolean("CHANGE_PASSWORD") || policyData.getBoolean("RESET_PASSWORD")) {
               selectPolicyData.put(policyData.optString("POLICY_ID", null), policyData.optString("POLICY_NAME", null));
            }
         }

         if (!isSelectedPolicyPresent) {
            Iterator iterator = selectPolicyData.keys();
            if (iterator.hasNext()) {
               policyId = Long.parseLong((String)iterator.next());
            }
         }

         responseObj.put("POLICY_NAMES_LIST", selectPolicyData);
         responseObj.put("SELECTED_POLICY_ID", policyId);
         responseObj.put("DEFAULT_DICTIONARY_NAME", "defaultDictionary.txt");
         JSONObject passwordPolicyDetails = new JSONObject();
         PPEHandler.getPasswordPolicyDetails(policyId, passwordPolicyDetails);
         responseObj.put("PASSWORD_POLICY_DETAILS", passwordPolicyDetails);
         responseObj.put("IS_MOB_SITE_PERMITTED", !MobileUtil.isMobileSiteAccessRestricted(""));
         responseObj.put("IS_MOB_APP_PERMITTED", !MobileUtil.isMobileAppAccessRestricted());
         LicenseManager licenseMgr = LicenseManager.getInstance();
         Boolean isModuleLicensed = "T".equals(licenseMgr.getUserType()) || !LicenseUtil.isLicenseMessageNeeded();
         responseObj.put("RP_UA_LICENSE_RESTRICT", !isModuleLicensed);
      } catch (ADSSPException var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getCustomPPESettings :: " + var12.getMessage(), (Throwable)var12);
         responseObj.put("eSTATUS", StringUtil.isEmpty(var12.getMessage()) ? "adssp.common.text.unexpected_error" : var12.getMessage());
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getCustomPPESettings :: " + var13.getMessage(), (Throwable)var13);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void saveCustomPPESettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         JSONObject ppeParams = new JSONObject(request.getParameter("PPE_PARAMS"));
         if (ADSSPRoleHandler.isOperationAllowed(policyId)) {
            JSONObject passwordPolicyDetails = new JSONObject();
            if (com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getPolicyName(policyId).equals("SystemPolicy")
               && (
                  ppeParams.optString("SHOW_POLICY").equals("0")
                     || ppeParams.optString("WEB_ENFORCE").equals("0")
                     || ppeParams.optString("MOB_ENFORCE").equals("0")
               )) {
               ppeParams.remove("SHOW_POLICY");
               ppeParams.put("SHOW_POLICY", "1");
               ppeParams.remove("WEB_ENFORCE");
               ppeParams.put("WEB_ENFORCE", "1");
               ppeParams.remove("MOB_ENFORCE");
               ppeParams.put("MOB_ENFORCE", "1");
            }

            PPEHandler.isValidPPEValues(ppeParams, policyId);
            responseObj = PPEHandler.savePPEValues(policyId, ppeParams);
            PPEHandler.getPasswordPolicyDetails(policyId, passwordPolicyDetails);
            if (!responseObj.has("eSTATUS")) {
               if (com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getPolicyName(policyId).equals("SystemPolicy")) {
                  JSONObject advancedPolicyDetails = new JSONObject();
                  advancedPolicyDetails.put("PASSWORD_STRENGTH", ppeParams.getLong("PASSWORD_STRENGTH"));
                  MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", advancedPolicyDetails);
                  passwordPolicyDetails.put("PASSWORD_STRENGTH", ppeParams.getLong("PASSWORD_STRENGTH"));
               }

               responseObj.put("PASSWORD_POLICY_DETAILS", passwordPolicyDetails);
            }
         }
      } catch (ADSSPException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveCustomPPESettings :: " + var8.getMessage(), (Throwable)var8);
         responseObj.put("eSTATUS", StringUtil.isEmpty(var8.getMessage()) ? "adssp.common.text.unexpected_error" : var8.getMessage());
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveCustomPPESettings :: " + var9.getMessage(), (Throwable)var9);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getCustomPPEMessage(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         PPEHandler.getCustomMsgText(policyId, "ALL", responseObj, rb);
      } catch (ADSSPException var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getCustomPPEMessage :: " + var6.getMessage(), (Throwable)var6);
         responseObj.put("eSTATUS", StringUtil.isEmpty(var6.getMessage()) ? "adssp.common.text.unexpected_error" : var6.getMessage());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getCustomPPEMessage :: " + var7.getMessage(), (Throwable)var7);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getDefCustomPPEMessage(HttpServletRequest request, HttpServletResponse response) throws Exception {
      new JSONObject();

      try {
         String msgMode = request.getParameter("MSG_MODE");
         JSONObject responseObj = PPEHandler.getDefaultCustomMsg(msgMode);
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getDefCustomPPEMessage:: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public void saveCustomPPEMessage(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         JSONObject ppeCustomMsg = new JSONObject(request.getParameter("PPE_CUSTOM_MESSAGE"));
         JSONObject ppeCustomMsgPriority = new JSONObject(request.getParameter("PPE_CUSTOM_MSG_PRIORITY"));
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         responseObj = PPEHandler.savePPECustomMessage(policyId, ppeCustomMsg, ppeCustomMsgPriority, rb);
      } catch (ADSSPException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveCustomPPEMessage:: " + var8.getMessage(), (Throwable)var8);
         responseObj.put("eSTATUS", StringUtil.isEmpty(var8.getMessage()) ? "adssp.common.text.unexpected_error" : var8.getMessage());
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveCustomPPEMessage:: " + var9.getMessage(), (Throwable)var9);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void saveDictFile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String policyId = request.getParameter("POLICY_ID");
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(Long.parseLong(policyId))) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         File dictFile = ClientUtil.getFileFromRequest(request, "DICT_FILE");
         String dictFileName = ClientUtil.getUploadedFileName(request, "DICT_FILE");
         if (dictFileName != null && !dictFileName.isEmpty()) {
            if (!ClusterUtil.isFileUpdateAllowed()) {
               responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
               CommonUtil.setResponseText(response, responseObj.toString());
               return;
            }

            dictFileName = dictFileName.substring(0, dictFileName.length() - 4) + "___" + policyId + ".txt";
            String dictDirectory = FileUtil.WEBAPP_HOME + File.separator + "resources" + File.separator + "dictionaries";
            FileUtil.storeFile(dictFile, dictDirectory, dictFileName, WHITE_LISTED_FILE_PATHS.PASSWORD_POLICY_ENFORCER);
         }

         responseObj.put("sSTATUS", "Success");
         responseObj.put("POLICY_ID", policyId);
      } catch (ADSSPException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveDictFile:: " + var8.getMessage(), (Throwable)var8);
         responseObj.put("eSTATUS", StringUtil.isEmpty(var8.getMessage()) ? "adssp.common.text.unexpected_error" : var8.getMessage());
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveDictFile:: " + var9.getMessage(), (Throwable)var9);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
   }

   public void deleteDictFile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String dictToDelete = request.getParameter("DICTIONARY_TO_DEL");
         dictToDelete = StringUtil.htmlUnescape(dictToDelete);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = "";
         if (!ADMPRoleHandler.isADSSPUser(loginId)) {
            domainName = DomainHandler.getDomainName(loginId);
         }

         if (!domainName.equals("") && !domainName.equals(PPEHandler.getDomainNameForDictionaryFile(dictToDelete))) {
            responseObj.put("status", "adssp.common.error.access_denied");
         } else {
            PPEHandler.deleteDict(dictToDelete);
            responseObj.put("status", "success");
         }
      } catch (ADSSPException var8) {
         responseObj.put("status", "adssp.common.error.access_denied");
      } catch (Exception var9) {
         responseObj.put("status", "failed");
         LOGGER.log(Level.SEVERE, "Exception occurred in deleteDictFile :: " + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      if (request.getRequestURI().contains("/validatePPE")) {
         try {
            this.validatePPE(request, response);
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception occurred :: " + var4.getMessage(), (Throwable)var4);
         }
      }
   }

   public void validatePPE(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (request.getParameter("POLICY_ID") != null) {
            HttpSession session = request.getSession();
            Long policyId;
            if (session.getAttribute("POLICY_ID") != null) {
               policyId = Long.parseLong(request.getSession().getAttribute("POLICY_ID").toString());
            } else {
               policyId = ((JSONObject)session.getAttribute("PSS_PROPS")).optLong("POLICY_ID");
            }

            String pwd = "";
            String oldPwd = "";
            String loginName = request.getParameter("LOGIN_NAME");
            pwd = request.getParameter("NEW_PASSWORD");
            pwd = StringUtil.htmlUnescape(pwd);
            oldPwd = request.getParameter("OLD_PASSWORD");
            oldPwd = StringUtil.htmlUnescape(oldPwd);
            oldPwd = StringUtil.decodeURIComponent(ClientEncryptionHandler.getPlainText(oldPwd));
            pwd = StringUtil.decodeURIComponent(ClientEncryptionHandler.getPlainText(pwd));
            responseObj = PPEHandler.validatePasswordPolicy(policyId, pwd, oldPwd, loginName);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in validatePPE:: " + var9.getMessage(), (Throwable)var9);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
