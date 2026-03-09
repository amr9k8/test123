package com.adventnet.authentication.util;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADUtils {
   private Logger logger = Logger.getLogger(ADUtils.class.getName());

   public native String[] getDomains();

   public native String[] getDomainUsers(String var1, String var2, String var3);

   public native String[] getComputersInDomain(String var1, String var2, String var3, String var4);

   public native Hashtable discoverWorkStation(String var1, String var2, String var3, String var4) throws Exception;

   public native Hashtable getProgramsInformation(String var1, String var2, String var3, String var4) throws Exception;

   public native String[] getADUsers(String var1, String var2, String var3, String var4, String var5, boolean var6) throws Exception;

   public native String[] getComputersInOU(String var1, String var2, String var3, String var4, String var5, boolean var6) throws Exception;

   public native String[] getADComputers(String var1, String var2, String var3, String var4) throws Exception;

   public native String getRootDNC(String var1, String var2, String var3, String var4) throws Exception;

   public native boolean authenticateUser(String var1, String var2, String var3, String var4, boolean var5) throws Exception;

   public native ArrayList getOUsInDomain(String var1, String var2, String var3, String var4, boolean var5);

   public native Properties getSysInfoFromADServer(String var1, String var2, String var3, String var4) throws Exception;

   public native int installStartDiscoveryAgent(String var1, String var2, String var3, String var4) throws Exception;

   public native Properties getADUserInfo(String var1, String var2, String var3, String var4, String var5, ArrayList var6, boolean var7) throws Exception;

   public native ArrayList getUserGroupsInDomain(String var1, String var2, String var3, String var4, boolean var5);

   public native ArrayList getUsersFromGroup(String var1, String var2, String var3, String var4, String var5, boolean var6, boolean var7);

   public void agentLog(String str) {
      this.logger.log(Level.INFO, "Log message from Agent : {0}", str);
   }

   public static Properties getADUserProps(String domain, String dc, String userName, String pword, boolean ssl) {
      try {
         ArrayList list = new ArrayList();
         list.add("displayName");
         list.add("mail");
         list.add("telephoneNumber");
         list.add("mobile");
         list.add("department");
         list.add("title");
         list.add("sAMAccountName");
         list.add("manager");
         list.add("accountExpires");
         list.add("streetAddress");
         list.add("badPasswordTime");
         list.add("badPwdCount");
         list.add("codePage");
         list.add("info");
         list.add("cn");
         list.add("company");
         list.add("countryCode");
         list.add("c");
         list.add("description");
         list.add("facsimileTelephoneNumber");
         list.add("givenName");
         list.add("initials");
         list.add("instanceType");
         list.add("lastLogoff");
         list.add("lastLogon");
         list.add("l");
         list.add("logonCount");
         list.add("distinguishedName");
         list.add("objectCategory");
         list.add("objectClass");
         list.add("objectGUID");
         list.add("objectSid");
         list.add("homePhone");
         list.add("ipPhone");
         list.add("pager");
         list.add("physicalDeliveryOfficeName");
         list.add("postOfficeBox");
         list.add("postalCode");
         list.add("primaryGroupID");
         list.add("pwdLastSet");
         list.add("name");
         list.add("sAMAccountType");
         list.add("st");
         list.add("sn");
         list.add("co");
         list.add("userAccountControl");
         list.add("userPrincipalName");
         list.add("uSNChanged");
         list.add("uSNCreated");
         list.add("whenChanged");
         list.add("whenCreated");
         list.add("wWWHomePage");
         list.add("ADsPath");
         ADUtils wdUtil = new ADUtils();
         Properties userProp = wdUtil.getADUserInfo(domain, dc, userName, userName, pword, list, ssl);
         System.out.println("userProp " + userProp);
         return userProp;
      } catch (Exception var8) {
         var8.printStackTrace();
         return null;
      }
   }

   static {
      if (System.getProperty("os.name").indexOf("Windows") != -1) {
         System.loadLibrary("ADAuth");
         System.loadLibrary("ADAuthWmi");
      }
   }
}
