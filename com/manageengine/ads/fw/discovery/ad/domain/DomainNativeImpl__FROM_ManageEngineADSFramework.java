package com.manageengine.ads.fw.discovery.ad.domain;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DomainNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate && domainDB != null) {
         domainDB.deleteDetails(domainDetails);
      }

      boolean domainExists = (Boolean)domainDetails.get("IS_DOMAIN_EXISTS");
      if (!domainExists) {
         domainDetails = this.getDomainDetails(domainDetails);
         if (domainDB != null) {
            domainDB.addDetails(domainDetails);
         }
      } else {
         throw new Exception("Given Domain is already exists");
      }
   }

   public Properties getDomainDetails(Properties domainDetails) throws Exception {
      String userName = "";
      String userDNName = (String)domainDetails.get("USER_DISTINGUISHED_NAME");
      String userDomain = (String)domainDetails.get("DOMAIN_NAME");
      if (userDNName != null) {
         if (userDNName.contains("@")) {
            int pos = userDNName.indexOf(64);
            userName = userDNName.substring(0, pos);
            userDomain = userDNName.substring(pos + 1, userDNName.length());
            domainDetails.put("USER_NAME", userName);
         } else if (userDNName.contains("\\")) {
            int pos = userDNName.indexOf(92);
            userDomain = userDNName.substring(0, pos);
            userName = userDNName.substring(pos + 1, userDNName.length());
            userDNName = userDomain + "\\" + userName;
            domainDetails.put("USER_NAME", userName);
         } else {
            domainDetails.put("USER_NAME", userDNName);
         }
      }

      domainDetails.put("USER_DOMAIN_NAME", userDomain);
      Properties details = ADSNativeHandler.getDomainDetails(domainDetails);
      domainDetails.putAll(details);
      String domainName = (String)domainDetails.get("DOMAIN_NAME");
      ArrayList dcs = new ArrayList();
      ADSADErrorHandler nativeError = (ADSADErrorHandler)domainDetails.get("ERROR");
      Hashtable domainError = nativeError.getError(domainName);
      if (domainError != null) {
         logger.log(Level.INFO, "Error : " + domainError.get("ERROR_MESSAGE"));
         domainDetails.put("STATUS_MESSAGE", domainError.get("ERROR_MESSAGE"));
         if (nativeError.getSeverityLevel(domainDetails.get("DOMAIN_NAME")).equalsIgnoreCase("SEVERE")) {
            throw new Exception((String)domainError.get("ERROR_MESSAGE"));
         }
      } else {
         domainDetails.put("STATUS_MESSAGE", "admp.domain_settings.common.statmsg.success");
      }

      ArrayList dcDetails = (ArrayList)domainDetails.remove("DOMAIN_CONTROLLER_LIST");
      int priorityId = 1;

      for (int i = 0; i < dcDetails.size(); i++) {
         String domainControllerName = (String)dcDetails.get(i);
         Properties p = new Properties();
         p.put("DOMAIN_CONTROLLER_NAME", domainControllerName);
         p.put("DOMAIN_NAME", domainName);
         Hashtable error = nativeError.getError(domainControllerName);
         if (error != null) {
            p.put("MESSAGE", (String)error.get("ERROR_MESSAGE"));
            p.put("PRIORITY_ID", new Long(dcDetails.size() - i + (priorityId - 1)));
         } else {
            p.put("PRIORITY_ID", new Long(priorityId));
            priorityId++;
         }

         dcs.add(p);
      }

      domainDetails.put("DOMAIN_CONTROLLER_LIST", dcs);
      return domainDetails;
   }
}
