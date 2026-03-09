package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class AgentNativeHandler {
   private static final String LIBRARY_NAME = "ManageEngineADSAgent";
   private static AgentNativeHandler handler = null;

   public static native String ReadRegistry(Properties var0, String var1, String var2, String var3, String var4, ADSADErrorHandler var5);

   private static native boolean WriteRegistry(Properties var0, String var1, String var2, String var3, String var4, String var5, ADSADErrorHandler var6);

   private static native boolean DeleteRegistry(Properties var0, String var1, Long var2, String var3, ADSADErrorHandler var4);

   public static native String GetUninstallString(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native void InitializeClassIDs();

   private static native boolean CreateNewWMIProcess(String var0, String var1, String var2, String var3, String var4, String var5, ADSADErrorHandler var6);

   public static String readRegistry(String workstationName, String domainName, String hKey, String subKey, String key) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return ReadRegistry(ADSDomainHandler.getDomainCredentialValues(domainName), workstationName, hKey, subKey, key, errHdlr);
   }

   public static String getUninstallString(Properties workstationProp, String domainName, String productName) throws Exception {
      String machineName = workstationProp.getProperty("WORKSTATION_NAME");
      Properties prop = new Properties();
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      String userName = workstationProp.getProperty("USERNAME");
      String password = workstationProp.getProperty("PASSWORD");
      if (userName.contains("###")) {
         String[] parts = userName.split("###");
         userName = parts[0];
         password = parts[1];
      }

      String domain = workstationProp.getProperty("DOMAIN_NAME");
      String[] splitdomain = userName.split("\\\\");
      String userAlone = splitdomain[1];
      String result;
      if (userName != null && !userName.isEmpty()) {
         List<String> list = new ArrayList<>();
         prop.put("USER_DISTINGUISHED_NAME", userName);
         prop.put("PASSWORD", password);
         prop.put("USER_NAME", userAlone);
         prop.put("DOMAIN_NAME", domain);
         prop.put("USER_DOMAIN_NAME", domain);
         prop.put("DOMAIN_CONTROLLER_LIST", list);
         prop.put("DEFAULT_NAMING_CONTEXT", "");
         prop.put("ROOT_DOMAIN_NAMING_CONTEXT", "");
         prop.put("SCHEMA_NAMING_CONTEXT", "");
         prop.put("CONFIGURATION_NAMING_CONTEXT", "");
         prop.put("DOMAIN_FUNCTIONAL_LEVEL", "");
         prop.put("SSL", "false");
         if (!userName.equals("-\\-")) {
            prop.put("IS_AUTHENTICATION_REQUIRED", "true");
         } else {
            prop.put("IS_AUTHENTICATION_REQUIRED", "false");
         }

         result = GetUninstallString(prop, machineName, productName, errHdlr);
      } else {
         result = getUninstallString(machineName, domainName, productName);
      }

      return result;
   }

   public static String getUninstallString(String workstationName, String domainName, String productName) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetUninstallString(ADSDomainHandler.getDomainCredentialValues(domainName), workstationName, productName, errHdlr);
   }

   public static boolean writeRegistry(String workstationName, String domainName, String hKey, String subKey, String key, String value) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return WriteRegistry(ADSDomainHandler.getDomainCredentialValues(domainName), workstationName, hKey, subKey, key, value, errHdlr);
   }

   public static boolean deleteRegistry(String workstationName, String domainName, Long hKey, String subKey) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return DeleteRegistry(ADSDomainHandler.getDomainCredentialValues(domainName), workstationName, hKey, subKey, errHdlr);
   }

   public static String createNewWMIProcess(String machineName, String userName, String domainName, String password, String command, String workingDirectory) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      boolean result = ADSNativeHandler.CreateNewWMIProcess(machineName, userName, domainName, password, command, workingDirectory, errHdlr);
      if (!result) {
         try {
            return (String)errHdlr.getError(machineName.toUpperCase()).get("ERROR_CODE");
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      return "0";
   }

   static {
      try {
         System.loadLibrary("ManageEngineADSAgent");
         InitializeClassIDs();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
