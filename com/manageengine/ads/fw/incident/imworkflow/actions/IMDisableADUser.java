package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.incident.imworkflow.IMCacheManager;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;

public class IMDisableADUser extends IMBlockAction {
   @Override
   public void execute(HashMap input, Properties status) {
      ADSADErrorHandler errHdlr = null;

      try {
         String domainName = new String();
         String userName = (String)input.get("userName");
         if (userName.contains("/")) {
            String[] components = userName.split("/");
            userName = components[1];
            domainName = components[0];
         } else if (userName.contains("\\")) {
            String[] components = userName.split("\\\\");
            userName = components[1];
            domainName = components[0];
         }

         if (userName == null || userName.length() == 0 || userName.equals("%USERNAME%")) {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_username_provided"));
            status.put("status", "false");
            return;
         }

         if (domainName == null || domainName.length() == 0 || domainName.equals("%DOMAIN%")) {
            domainName = (String)input.get("domainName");
            if (domainName == null || domainName.length() == 0 || domainName.equals("%DOMAIN%")) {
               if (input.get("destinationDevice") == null) {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_domain_provided"));
                  status.put("status", "false");
                  return;
               }

               String destinationDevice = (String)input.get("destinationDevice");
               Properties credentialDetails = new Properties();
               credentialDetails.setProperty("credentialType", "windows");
               credentialDetails.setProperty("destinationDevice", destinationDevice);
               Properties credentials = IMUtil.getCredentials(credentialDetails, false);
               if (credentials.get("DOMAIN_NAME") == null || credentials.get("DOMAIN_NAME").toString().length() <= 0) {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_domain_provided"));
                  status.put("status", "false");
                  return;
               }

               domainName = (String)credentials.get("DOMAIN_NAME");
            }
         }

         if (IMCacheManager.getInstance().presentInExcludeList("USER", userName)) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.present_in_exclude_list", new String[]{userName}));
            return;
         }

         String escapedUsername = CommonUtil.escapeSpecialCharacters(userName);
         String searchString = "(&(objectClass=user)(objectCategory=user)(|(samAccountName="
            + escapedUsername
            + ")(distinguishedName="
            + escapedUsername
            + ")))";
         new Properties();

         Properties var19;
         try {
            var19 = ADSDomainHandler.getDomainCredentialValues(domainName);
         } catch (Exception var11) {
            logger.log(Level.INFO, "", (Throwable)var11);
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.exception_occurred_domain_cred"));
            status.put("status", "false");
            return;
         }

         ArrayList modifyAttributeList = new ArrayList();
         Properties prop = new Properties();
         prop.put("DATA_HANDLER_TYPE", new Long(7L));
         prop.put("ATTRIB_VALUE_COUNT", new Long(1L));
         prop.put("ATTRIB_LDAP_NAME", "userAccountControl");
         prop.put("ATTRIB_VALUE", String.valueOf(2));
         modifyAttributeList.add(prop);
         errHdlr = ADSNativeHandler.searchAndModifyUser(
            var19,
            var19.getProperty("DEFAULT_NAMING_CONTEXT"),
            searchString,
            null,
            new ArrayList(),
            modifyAttributeList,
            new ArrayList(),
            new ArrayList(),
            new ArrayList()
         );
         errHdlr.checkForException(searchString);
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.disable_user_success", new String[]{domainName + "\\" + userName}));
         status.put("status", "true");
      } catch (ADSADException var12) {
         this.addExecutionAudit(3, rb.getString(var12.getExceptionMsg()));
         status.put("status", "false");
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         this.addExecutionAudit(3, var13.toString());
         status.put("status", "false");
      }
   }
}
