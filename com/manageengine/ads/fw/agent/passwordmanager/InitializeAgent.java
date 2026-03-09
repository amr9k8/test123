package com.manageengine.ads.fw.agent.passwordmanager;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class InitializeAgent extends DispatchAction {
   private static Logger logger = Logger.getLogger(InitializeAgent.class.getName());

   public static ActionForward getChangeStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String domainName = request.getParameter("domainName");
         String machineName = request.getParameter("machineName");
         String encryptionKeyinDB = PMHandler.getEncryptionKey(domainName, machineName);
         String methodToCall = PMHandler.getClassName();
         Class<?> classObj = Class.forName(methodToCall);
         PasswordManager passwordResetInterface = (PasswordManager)classObj.newInstance();
         if (encryptionKeyinDB != null) {
            String key = request.getParameter("key");
            if (PMHandler.isValidKey(key, encryptionKeyinDB)) {
               boolean isPwdPolEnabled = passwordResetInterface.isPwdPolicyEnabled(domainName);
               boolean isHIBPEnabled = passwordResetInterface.isHIBPEnabled();
               responseObject.put("STATUS", "success");
               responseObject.put("STATUS_MSG", rb.getString("ads.pwd_sync_agent.edit_settings.success"));
               responseObject.put("RESPONSE", "status:success|ispwdpolenabled:" + String.valueOf(isPwdPolEnabled) + "|HIBPEnabled:" + isHIBPEnabled);
            } else {
               responseObject.put("STATUS", "Mismatch");
               responseObject.put("STATUS_MSG", rb.getString("ads.pwd_sync_agent.edit_settings.key_mismatch"));
            }
         } else {
            responseObject.put("STATUS", "Mismatch");
            responseObject.put("STATUS_MSG", rb.getString("ads.pwd_sync_agent.edit_settings.key_mismatch"));
         }
      } catch (Exception var15) {
         responseObject.put("STATUS", "Failed");
         responseObject.put("STATUS_MSG", rb.getString("ads.pwd_sync_agent.edit_settings.unexpected_error"));
         logger.log(Level.SEVERE, "passwordSync :: Exception occured during passwordSync edit setting proccess" + var15.getMessage(), (Throwable)var15);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
      return mapping.findForward(null);
   }

   public static ActionForward getHashCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String hostID = request.getRemoteHost();
         String domainName = request.getParameter("domainName");
         String machineName = request.getParameter("machineName");
         String version = request.getParameter("version");
         version = StrUtil.isEmpty(version) ? "0" : version;
         String req = request.getParameter("action");
         String encryptionKeyinDB = PMHandler.getEncryptionKey(domainName, machineName);
         String result = "";
         String methodToCall = PMHandler.getClassName();
         Class<?> classObj = Class.forName(methodToCall);
         PasswordManager passwordResetInterface = (PasswordManager)classObj.newInstance();
         String[] versionParts = version.split("\\.");
         Boolean isAES256Supported = Integer.parseInt(versionParts[0]) >= 2 && Integer.parseInt(versionParts[1]) >= 4;
         if (req.equals("gethashcode")) {
            int blockSize = isAES256Supported ? 24 : 12;
            String uniqueKey = StringUtil.generateRandomString(blockSize);
            result = result + "key:" + uniqueKey;
            boolean isPwdPolEnabled = passwordResetInterface.isPwdPolicyEnabled(domainName);
            boolean isHIBPEnabled = passwordResetInterface.isHIBPEnabled();
            result = result + "|type:" + (isAES256Supported ? "AES256" : "AES") + "|pwdpolenabled:" + isPwdPolEnabled + "|HIBPEnabled:" + isHIBPEnabled;
            if (encryptionKeyinDB != null) {
               logger.log(
                  Level.INFO,
                  "getHashCode :: Encryption key already exist, so that Going to update the agent details for the " + machineName + " of the " + domainName
               );
               Criteria crit = new Criteria(Column.getColumn("ADSAgentDetails", "DOMAIN_NAME"), domainName, 0);
               crit = crit.and(new Criteria(Column.getColumn("ADSAgentDetails", "MACHINE_NAME"), machineName, 0));
               com.manageengine.ads.fw.common.util.CommonUtil.getPersistence().delete(crit);
            }

            PMHandler.addAgentDetails(hostID, machineName, domainName, "AES256", uniqueKey, version);
            responseObject.put("STATUS", "success");
            responseObject.put("RESPONSE", result);
         } else if (req.equals("invalidate")) {
            String key = request.getParameter("key");
            if (PMHandler.isValidKey(key, encryptionKeyinDB) || Boolean.valueOf(String.valueOf(request.getParameter("forceDelete")))) {
               PMHandler.deleteAgentDetails(domainName, machineName);
            }
         }
      } catch (Exception var23) {
         responseObject.put("STATUS", "Failed");
         responseObject.put("STATUS_MSG", rb.getString("ads.pwd_sync_agent.edit_settings.unexpected_error"));
         logger.log(Level.SEVERE, "passwordSync :: Exception occured during validating agent request proccess" + var23.getMessage(), (Throwable)var23);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
      return mapping.findForward(null);
   }
}
