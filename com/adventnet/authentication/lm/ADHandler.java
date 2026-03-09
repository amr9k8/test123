package com.adventnet.authentication.lm;

import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Logger;

public class ADHandler {
   private static ADHandler adHandler = null;
   private static Logger nativeLogger = Logger.getLogger("ADSMLogger");

   private static synchronized native Properties GetUserObjectForNTFormat(Properties var0, String var1, ArrayList var2, boolean var3);

   public Properties getADUserProperty(String ntLogin, String domainName, String serverName, String userName, String passWord, boolean isSSL) {
      Properties prop = new Properties();
      prop.put("DOMAIN_NAME", domainName);
      prop.put("DOMAIN_CONTROLLER_NAME", serverName);
      prop.put("USER_NAME", userName);
      prop.put("PASSWORD", passWord);
      prop.put("IS_LOCAL_DOMAIN", "false");
      prop.put("IS_AUTHENTICATION_REQUIRED", "true");
      prop.put("ROOT_DOMAIN_NAMING_CONTEXT", "");
      prop.put("SCHEMA_NAMING_CONTEXT", "");
      prop.put("CONFIGURATION_NAMING_CONTEXT", "");
      ArrayList list = new ArrayList();
      list.add("General");
      list.add("Address");
      list.add("Account");
      list.add("Profile");
      list.add("Telephones");
      list.add("Organization");
      list.add("Groups");
      return GetUserObjectForNTFormat(prop, domainName + "\\" + ntLogin, list, isSSL);
   }

   static {
      System.loadLibrary("ADHandler");
   }
}
