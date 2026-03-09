package com.manageengine.ads.fw.jni;

import com.manageengine.ads.fw.authentication.UserUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.ldap.LDAPUtil;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.ldap.ad.ADSADListener;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSNativeHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private static native void InitializeClassIDs();

   private static native void CleanupClassIDs();

   public static native void GetLocalDomain();

   public static native void GetAllForestWideDomains();

   public static native void GetAllValidDomains();

   public static native ArrayList GetDCName(String var0);

   private static native Properties GetDomainDetails(Properties var0, ADSADErrorHandler var1);

   private static native ArrayList GetGCs(Properties var0, ADSADErrorHandler var1);

   private static native void GetDomainFunctionalLevel(Properties var0, ADSADErrorHandler var1);

   public static native Properties GetFSMORoleOwners(String var0, String var1, String var2, String var3);

   private static native Properties GetPasswordPolicy(Properties var0, ADSADErrorHandler var1);

   private static native Properties GetAccountLockOutPolicy(Properties var0, ADSADErrorHandler var1);

   private static native ArrayList GetPasswordSettingObjects(Properties var0, ADSADErrorHandler var1);

   private static native void GetObjects(Properties var0, String var1, ArrayList var2, String var3, ADSADListener var4, ADSADErrorHandler var5);

   private static native long RestoreDeletedObject(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native ArrayList GetDeletedObjectsWithOutListener(Properties var0, ArrayList var1, String var2, ADSADErrorHandler var3);

   private static native void InitializeClassIDsManaged();

   public static native Properties GetDotNetFrameworkRegValue();

   private static native String GetLocalRootDomainNamingContext() throws Exception;

   private static native ArrayList UpdatePolicyName(ArrayList var0, Properties var1, String var2, String var3, boolean var4) throws Exception;

   private static native ArrayList UpdatePoolsName(Properties var0, String var1, String var2, boolean var3) throws Exception;

   private static native ArrayList GetObjectsWithOutListener(Properties var0, String var1, ArrayList var2, String var3, boolean var4, ADSADErrorHandler var5);

   private static native ArrayList GetSortedObjectsWithOutListener(
      Properties var0, String var1, ArrayList var2, String var3, String var4, boolean var5, int var6, ADSADErrorHandler var7
   );

   private static native ArrayList GetObjectsFromGc(Properties var0, String var1, ArrayList var2, String var3, ADSADErrorHandler var4);

   private static native long AD_AddComputer(
      Properties var0, String var1, String var2, String var3, String var4, ArrayList var5, ArrayList var6, ArrayList var7, ADSADErrorHandler var8
   );

   private static native long AD_UpdateComputer(Properties var0, String var1, ArrayList var2, ADSADListener var3, ADSADErrorHandler var4);

   private static native Properties AD_AuthenticateADLogon(String var0, String var1, Properties var2, ADSADErrorHandler var3, String var4);

   private native String GetDecryptedText(int[] var1, String var2);

   private native String[] GetRSAKeyPair();

   private native String GetDecryptedTextRSA(String var1, String var2, int var3);

   private native String GetEncryptedTextRSA(String var1, String var2, int var3);

   private static native byte[] GetDecryptedBytes(byte[] var0);

   private static native byte[] GetEncryptedBytes(byte[] var0);

   private static native void CleanupClassIDsManaged();

   private static native int GetCount(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native long SearchAndModifyUser(
      Properties var0,
      String var1,
      String var2,
      String var3,
      ArrayList var4,
      ArrayList var5,
      ArrayList var6,
      ArrayList var7,
      ArrayList var8,
      ADSADErrorHandler var9
   );

   private static native long SearchAndModifyComputer(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifyContact(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifyDnsNode(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifyDnsZone(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifyOU(Properties var0, String var1, String var2, ArrayList var3, ADSADErrorHandler var4);

   private static native long SearchAndModifyGroup(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifyDynamicDLGroup(Properties var0, String var1, String var2, ArrayList var3, ArrayList var4, ADSADErrorHandler var5);

   private static native long SearchAndModifySchemaClass(Properties var0, String var1, String var2, ArrayList var3, ADSADErrorHandler var4);

   private static native long SearchAndModifySchemaAttribute(Properties var0, String var1, String var2, ArrayList var3, ADSADErrorHandler var4);

   private static native void SetLogonHours(Properties var0, String var1, byte[] var2, ArrayList var3, ADSADErrorHandler var4);

   private static native boolean ForceReplicate(Properties var0, String var1, ADSADErrorHandler var2);

   private static native boolean PreservePropertyOnDelete(Properties var0, String var1, boolean var2, ADSADErrorHandler var3);

   public static native ArrayList GetWindowsDirectory(
      String var0,
      String var1,
      String var2,
      String var3,
      String[] var4,
      String var5,
      Hashtable var6,
      int var7,
      int var8,
      String[][] var9,
      int[][] var10,
      ADSADErrorHandler var11
   );

   public static native void CopyFile(String var0, String var1, String var2, String var3, String var4, boolean var5, ADSADErrorHandler var6);

   public static native void DeleteFile(String var0, String var1, String var2, String var3, ADSADErrorHandler var4);

   private static native long MoveObject(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native long DeleteObject(Properties var0, String var1, ADSADErrorHandler var2);

   private static native long ModifyFullName(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native long GetTimeZoneBias(ADSADErrorHandler var0);

   private static native Properties GetObjectFromGUID(Properties var0, String var1, ArrayList var2, ADSADErrorHandler var3);

   private static native long AddUser(Properties var0, String var1, String var2, String var3, String var4, ArrayList var5, String var6, ADSADErrorHandler var7);

   private static native long AddContact(Properties var0, String var1, String var2, ADSADErrorHandler var3);

   private static native long AddGroup(Properties var0, String var1, String var2, ArrayList var3, ADSADErrorHandler var4);

   private static native long AddOU(Properties var0, String var1, String var2, String var3, ADSADErrorHandler var4);

   private static native long AddDynamicDLGroup(Properties var0, String var1, String var2, ArrayList var3, ADSADErrorHandler var4);

   private static native boolean AuthenticateADCredentials(String var0, String var1, String var2);

   private static native String GetDomainAdminsName();

   private static native boolean PingIP(String var0);

   private static native boolean CheckInstalled(String var0);

   public static native Properties GetNicDetails();

   public static native Properties GetSystemDetails();

   private static native long DeleteUser(Properties var0, String var1, ADSADErrorHandler var2);

   private static native int GetConsoleCodePage();

   public static native boolean CreateNewWMIProcess(String var0, String var1, String var2, String var3, String var4, String var5, ADSADErrorHandler var6);

   public String getDecryptedText(int[] encryptedBytes, String encryptionKey) {
      return this.GetDecryptedText(encryptedBytes, encryptionKey);
   }

   public String[] getRSAKeyPair() {
      return this.GetRSAKeyPair();
   }

   public String getDecryptedTextRSA(String encryptedText, String key, int type) {
      return this.GetDecryptedTextRSA(encryptedText, key, type);
   }

   public String getEncryptedTextRSA(String data, String key, int type) {
      return this.GetEncryptedTextRSA(data, key, type);
   }

   public static byte[] encryptBytes(byte[] rawData) {
      return GetEncryptedBytes(rawData);
   }

   public static byte[] decryptBytes(byte[] encryptedbytes) {
      return GetDecryptedBytes(encryptedbytes);
   }

   public static void getDomainFunctionalLevel(Properties domainDetails) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      GetDomainFunctionalLevel(domainDetails, errHdlr);
      handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
   }

   private static void handleError(ADSADErrorHandler errHdlr, Object objectName) throws Exception {
      errHdlr.checkForException(objectName);
   }

   public static ArrayList getObjectsWithOutListener(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, boolean excludeSubTreeSearch
   ) throws Exception {
      ArrayList list = null;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         paramCheck(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, errHdlr);
         list = GetObjectsWithOutListener(domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, excludeSubTreeSearch, errHdlr);
         handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
         return list;
      } catch (Exception var9) {
         var9.printStackTrace();
         logger.log(Level.INFO, "ADS Error:" + errHdlr.toString());
         ArrayList error_message = errHdlr.getErrorMessage(domainDetails.get("DOMAIN_NAME"));
         throw new Exception((String)error_message.get(0));
      }
   }

   public static ArrayList getObjectsWithOutListener(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, ADSADErrorHandler errHdlr
   ) throws Exception {
      paramCheck(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, errHdlr);
      return GetObjectsWithOutListener(domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, false, errHdlr);
   }

   public static ArrayList getObjectsWithOutListener(Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString) throws Exception {
      return getObjectsWithOutListener(domainDetails, distinguishedName, attributeList, searchString, false);
   }

   public static ArrayList getObjectsWithOutListener(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, boolean excludeSubTreeSearch, ADSADErrorHandler errHdlr
   ) throws Exception {
      paramCheck(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, errHdlr);
      return GetObjectsWithOutListener(domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, excludeSubTreeSearch, errHdlr);
   }

   public static void paramCheck(Properties domainDetails, String distinguishedName, String searchString, ADSADErrorHandler errHdlr) throws Exception {
      if (distinguishedName == null) {
         errHdlr.setErrorList(domainDetails.get("DOMAIN_NAME"), "SEVERE", String.valueOf(-1), "ads.error.distinguishedName_is_null", null);
         throw new Exception("ads.error.distinguishedName_is_null");
      } else if (searchString == null) {
         errHdlr.setErrorList(domainDetails.get("DOMAIN_NAME"), "SEVERE", String.valueOf(-1), "ads.error.searchString_is_null", null);
         throw new Exception("ads.error.searchString_is_null");
      }
   }

   public static ArrayList getSortedObjectsWithOutListener(
      Properties domainDetails,
      String distinguishedName,
      ArrayList attributeList,
      String searchString,
      String sortAttribute,
      boolean isReverseSort,
      int searchLimit
   ) throws Exception {
      ArrayList list = null;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         list = GetSortedObjectsWithOutListener(
            domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, sortAttribute, isReverseSort, searchLimit, errHdlr
         );
         handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
         return list;
      } catch (Exception var11) {
         var11.printStackTrace();
         logger.log(Level.INFO, "ADS Error:" + errHdlr.toString());
         ArrayList error_message = errHdlr.getErrorMessage(domainDetails.get("DOMAIN_NAME"));
         throw new Exception((String)error_message.get(0));
      }
   }

   public static ArrayList getSortedObjectsWithOutListener(
      Properties domainDetails,
      String distinguishedName,
      ArrayList attributeList,
      String searchString,
      String sortAttribute,
      boolean isReverseSort,
      int searchLimit,
      ADSADErrorHandler errHdlr
   ) throws Exception {
      return GetSortedObjectsWithOutListener(
         domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, sortAttribute, isReverseSort, searchLimit, errHdlr
      );
   }

   public static ArrayList GetObjectsFromGc(Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString) throws Exception {
      ArrayList list = null;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         list = GetObjectsFromGc(domainDetails, LDAPUtil.escapeDN(distinguishedName), attributeList, searchString, errHdlr);
         handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
         return list;
      } catch (Exception var8) {
         var8.printStackTrace();
         logger.log(Level.INFO, "ADS Error:" + errHdlr.toString());
         ArrayList error_message = errHdlr.getErrorMessage(domainDetails.get("DOMAIN_NAME"));
         throw new Exception((String)error_message.get(0));
      }
   }

   public static Properties getDomainDetails(Properties domainDetails) throws Exception {
      String domainName = (String)domainDetails.get("DOMAIN_NAME");
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      domainDetails = GetDomainDetails(domainDetails, errHdlr);
      domainDetails.put("ERROR", errHdlr);
      return domainDetails;
   }

   public static ArrayList GetDeletedObjectsWithOutListener(Properties domainDetails, ArrayList attributeList, String searchString) throws Exception {
      ArrayList list = null;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      list = GetDeletedObjectsWithOutListener(domainDetails, attributeList, searchString, errHdlr);
      handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
      return list;
   }

   public static long restoreDeletedObject(Properties domainDetails, String deletedDN, String restoreDN) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return RestoreDeletedObject(domainDetails, deletedDN, restoreDN, errHdlr);
   }

   public static ArrayList getGCs(Properties domainDetails) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetGCs(domainDetails, errHdlr);
   }

   public static Properties getPasswordPolicy(Properties domainDetails) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetPasswordPolicy(domainDetails, errHdlr);
   }

   public static Properties getAccountLockOutPolicy(Properties domainDetails) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetAccountLockOutPolicy(domainDetails, errHdlr);
   }

   public static ArrayList getPasswordSettingObjects(Properties domainDetails) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetPasswordSettingObjects(domainDetails, errHdlr);
   }

   public static ADSADErrorHandler getObjects(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, ADSADListener listener
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      GetObjects(domainDetails, distinguishedName, attributeList, searchString, listener, errHdlr);
      return errHdlr;
   }

   public static String getRootDomainNamingContext() throws Exception {
      String returnVal = GetLocalRootDomainNamingContext();
      if (returnVal == null) {
         returnVal = "";
      }

      return returnVal;
   }

   public static ArrayList updatePolicyName(ArrayList policyList, Properties domainDetails, String serverName, String connectionUri, boolean isCrossForest) throws Exception {
      ArrayList list = new ArrayList();
      Properties dotNetRegvalue = GetDotNetFrameworkRegValue();
      boolean dllLoaded = ADSDomainHandler.loadLyncDll(dotNetRegvalue);
      if (dllLoaded) {
         InitializeClassIDsManaged();
         return UpdatePolicyName(policyList, domainDetails, serverName, connectionUri, isCrossForest);
      } else {
         logger.log(Level.SEVERE, "Managed DLL is not loaded correctly");
         return list;
      }
   }

   public static ArrayList updatePoolsName(Properties domainDetails, String serverName, String connectionUri, boolean isCrossForest) throws Exception {
      ArrayList list = new ArrayList();
      Properties dotNetRegvalue = GetDotNetFrameworkRegValue();
      boolean dllLoaded = ADSDomainHandler.loadLyncDll(dotNetRegvalue);
      if (dllLoaded) {
         InitializeClassIDsManaged();
         return UpdatePoolsName(domainDetails, serverName, connectionUri, isCrossForest);
      } else {
         logger.log(Level.SEVERE, "Managed DLL is not loaded correctly");
         return list;
      }
   }

   public static Properties getDomainDetails(String domainName, Long loginId) throws Exception {
      return getDomainDetails(domainName, loginId, null);
   }

   public static Properties getDomainDetails(String domainName, Long loginId, String oldPassword) throws Exception {
      return ADSDomainHandler.getDomainCredentialValues(domainName);
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery, String ouDN) throws Exception {
      logger.log(Level.INFO, "Inside ExecuteQuery");
      new ArrayList();

      try {
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);

         ArrayList list;
         try {
            list = getObjectsWithOutListener(domainDetails, ouDN, attributeList, searchQuery);
         } catch (ADSADException var8) {
            logger.log(Level.INFO, "ADSADException:" + var8.getMessage());
            var8.printStackTrace();
            throw var8;
         } catch (Exception var9) {
            logger.log(Level.INFO, "Exception:" + var9.getMessage());
            var9.printStackTrace();
            throw var9;
         }

         logger.log(Level.INFO, "Success");
         return list;
      } catch (Exception var10) {
         var10.printStackTrace();
         throw var10;
      }
   }

   public static ArrayList executeADQuery(Properties domainDetails, String[] props, String searchQuery, String ouDN) throws Exception {
      new ArrayList();

      try {
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         try {
            return getObjectsWithOutListener(domainDetails, ouDN, attributeList, searchQuery);
         } catch (ADSADException var7) {
            var7.printStackTrace();
            throw var7;
         } catch (Exception var8) {
            var8.printStackTrace();
            throw var8;
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         throw var9;
      }
   }

   public static ADSADErrorHandler addComputer(
      String domainName,
      Long loginId,
      String containerName,
      String compName,
      String samAccountName,
      String password,
      ArrayList propList,
      ArrayList modifyList,
      ArrayList groupList
   ) throws Exception {
      long val = 0L;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      containerName = LDAPUtil.escapeDN(containerName);
      val = AD_AddComputer(getDomainDetails(domainName, loginId), containerName, compName, samAccountName, password, propList, modifyList, groupList, errHdlr);
      handleError(errHdlr, containerName);
      handleError(errHdlr, compName);
      return errHdlr;
   }

   public static ADSADErrorHandler addComputer(
      Properties domainDetails,
      String containerName,
      String compName,
      String samAccountName,
      String password,
      ArrayList propList,
      ArrayList modifyList,
      ArrayList groupList
   ) throws Exception {
      long val = 0L;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      containerName = LDAPUtil.escapeDN(containerName);
      val = AD_AddComputer(domainDetails, containerName, compName, samAccountName, password, propList, modifyList, groupList, errHdlr);
      handleError(errHdlr, containerName);
      handleError(errHdlr, compName);
      return errHdlr;
   }

   public static long updateComputer(String domainName, Long loginId, String sid, ArrayList attributeList, ADSADListener listener) throws Exception {
      long val = 0L;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      val = AD_UpdateComputer(getDomainDetails(domainName, loginId), sid, attributeList, listener, errHdlr);
      ArrayList messageList = errHdlr.getErrorMessage(sid);
      if (messageList != null) {
         logger.log(Level.INFO, messageList.toString());
      }

      handleError(errHdlr, domainName);
      return val;
   }

   public static Properties DomainUserADAuth(String serverName, String domainName, String loginName, String password, String isSSL) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);
      String dnName = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
      String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StrUtil.ldapEscape(loginName) + "))";
      Properties retVal = AD_AuthenticateADLogon(loginName, password, domainDetails, errHdlr, searchString);
      handleError(errHdlr, domainName);
      return retVal;
   }

   public static Properties DomainUserADAuth(String serverName, String loginName, String password, String isSSL) throws Exception {
      JSONArray domainList = ADSDomainHandler.getAllDomainDetails();
      return DomainUserADAuth(serverName, domainList, loginName, password, isSSL);
   }

   public static Properties DomainUserADAuth(String serverName, JSONArray domainList, String loginName, String password, String isSSL) throws Exception {
      JSONObject userDetails = UserUtil.getUserDetailsFromAD(loginName, domainList);
      String domainName = null;
      if (userDetails != null && userDetails.has("domainName")) {
         List userProps = (List)userDetails.get("userDetails");
         Properties p = (Properties)userProps.get(0);
         loginName = (String)((ArrayList)p.get("sAMAccountName")).get(0);
         domainName = userDetails.optString("domainName", null);
      }

      if (domainName == null) {
         throw new Exception("ads.login.authentication_error_no_such_account_configured_for_the_user");
      } else {
         Properties retVal = DomainUserADAuth(serverName, domainName, loginName, password, isSSL);
         retVal.setProperty("domainName", domainName);
         retVal.setProperty("loginName", loginName);
         return retVal;
      }
   }

   public static String getLoginStatusMsg(String key) {
      String val = "";
      if (key.equals("ads.login.common.error.invalid_login")) {
         val = "ads.login.common.error.invalid_login";
      }

      if (key.equals("ads.login.common.error.acc_has_locked")) {
         val = "ads.login.common.error.acc_has_locked";
      } else if (key.equals("ads.login.common.error.acc_has_expired")) {
         val = "ads.login.common.error.acc_has_expired";
      } else if (key.equals("ads.login.common.error.acc_has_disabled")) {
         val = "ads.login.common.error.acc_has_disabled";
      } else if (key.equals("ads.login.common.error.acc_has_restricted")) {
         val = "ads.login.common.error.acc_has_restricted";
      } else if (key.equals("ads.login.common.error.pwd_expired")) {
         val = "ads.login.common.error.pwd_expired";
      } else {
         val = "ads.login.common.error.invalid_login";
      }

      return val;
   }

   public static Properties getFSMORoleOwners(String domainName) {
      return GetFSMORoleOwners(domainName, null, null, null);
   }

   public static Properties getFSMORoleOwners(String domainName, String userName, String password, String dcToBindWith) {
      return GetFSMORoleOwners(domainName, userName, password, dcToBindWith);
   }

   public static int getObjectCount(Properties domainDetails, String defaultNamingContext, String domainName, String searchString) {
      int count = 0;

      try {
         ADSADErrorHandler errHdlr = new ADSADErrorHandler();
         if (defaultNamingContext == null) {
            defaultNamingContext = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
         }

         count = GetCount(domainDetails, defaultNamingContext, searchString, errHdlr);
         if (errHdlr.getError(domainName) != null) {
            count = -1;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return count;
   }

   public static ADSADErrorHandler searchAndModifyUser(
      Properties domainDetails,
      String distinguishedName,
      String searchString,
      String password,
      ArrayList propList,
      ArrayList modifyList,
      ArrayList tsList,
      ArrayList winNTAttributeList,
      ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyUser(
         domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, password, propList, modifyList, tsList, winNTAttributeList, groupList, errHdlr
      );
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyComputer(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyComputer(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyContact(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyContact(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyDnsNode(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyDnsNode(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyDnsZone(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyDnsZone(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyOU(Properties domainDetails, String distinguishedName, String searchString, ArrayList propList) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyOU(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyGroup(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyGroup(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifyDynamicDLGroup(
      Properties domainDetails, String distinguishedName, String searchString, ArrayList propList, ArrayList groupList
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifyDynamicDLGroup(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, groupList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifySchemaClass(Properties domainDetails, String distinguishedName, String searchString, ArrayList propList) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifySchemaClass(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler searchAndModifySchemaAttribute(Properties domainDetails, String distinguishedName, String searchString, ArrayList propList) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SearchAndModifySchemaAttribute(domainDetails, LDAPUtil.escapeDN(distinguishedName), searchString, propList, errHdlr);
      return errHdlr;
   }

   public static ADSADErrorHandler setLogonHours(Properties domainDetails, String sid, byte[] logonHourBytes, ArrayList attributeList) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      SetLogonHours(domainDetails, sid, logonHourBytes, attributeList, errHdlr);
      handleError(errHdlr, sid);
      return errHdlr;
   }

   public static boolean forceReplicate(Properties domainDetails, String domainName, String dcName) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         return ForceReplicate(domainDetails, dcName, errHdlr);
      } catch (Exception var5) {
         logger.log(Level.INFO, "ADS Error: forceReplicate " + errHdlr.toString());
         return false;
      }
   }

   public static boolean preservePropertyOnDelete(Properties domainDetails, String domainName, String propertyName, boolean isPreserve) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         return PreservePropertyOnDelete(domainDetails, propertyName, isPreserve, errHdlr);
      } catch (Exception var6) {
         logger.log(Level.INFO, "ADS Error: preservePropertyOnDelete " + errHdlr.toString());
         return false;
      }
   }

   public static ArrayList getWindowsDirectory(
      String computerName, String domainName, String userName, String password, String[] prop, String wmiClass, Hashtable retHash, int machineType, int isGPO
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      String[][] excludeRules = (String[][])null;
      int[][] excludeOpList = (int[][])null;
      long x = 0L;
      System.currentTimeMillis();
      ArrayList winProp = GetWindowsDirectory(
         computerName, domainName, userName, password, prop, wmiClass, retHash, machineType, isGPO, excludeRules, excludeOpList, errHdlr
      );
      long y = 0L;
      System.currentTimeMillis();
      handleError(errHdlr, computerName);
      return winProp;
   }

   public static void copyFile(String srcPath, String destPath, String computerName, String userName, String password, boolean isAppend) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      CopyFile(srcPath, destPath, computerName, userName, password, isAppend, errHdlr);
      handleError(errHdlr, computerName);
   }

   public static void deleteFile(String destPath, String computerName, String userName, String password) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      DeleteFile(destPath, computerName, userName, password, errHdlr);
      handleError(errHdlr, computerName);
   }

   public static ADSADErrorHandler moveObject(Properties domainDetails, String sourceDN, String destinationDN) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         MoveObject(domainDetails, LDAPUtil.escapeDN(sourceDN), LDAPUtil.escapeDN(destinationDN), errHdlr);
      } catch (Exception var5) {
         logger.log(Level.INFO, "ADS Error: preservePropertyOnDelete " + errHdlr.toString());
      }

      return errHdlr;
   }

   public static ADSADErrorHandler deleteObject(Properties domainDetails, String distinguishedName) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();

      try {
         DeleteObject(domainDetails, LDAPUtil.escapeDN(distinguishedName), errHdlr);
      } catch (Exception var4) {
         logger.log(Level.INFO, "ADS Error: preservePropertyOnDelete " + errHdlr.toString());
      }

      return errHdlr;
   }

   public static long modifyFullName(Properties domainDetails, String objectDN, String modifyValue, boolean isOU) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      long val = 0L;
      modifyValue = LDAPUtil.escapeUserName(modifyValue);
      if (isOU) {
         modifyValue = "OU=" + modifyValue;
      } else {
         modifyValue = "CN=" + modifyValue;
      }

      val = ModifyFullName(domainDetails, LDAPUtil.escapeDN(objectDN), modifyValue, errHdlr);
      handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
      return val;
   }

   public static long getTimezone() throws Exception {
      long val = 0L;
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return GetTimeZoneBias(errHdlr);
   }

   public static Properties getObjectFromGUID(Properties domainDetails, String guid, ArrayList attributeList) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      Properties properties = GetObjectFromGUID(domainDetails, guid, attributeList, errHdlr);
      if (errHdlr != null) {
         handleError(errHdlr, domainDetails.get("DOMAIN_NAME"));
      }

      return properties;
   }

   public static long addUser(
      Properties domainDetails, String containerName, String username, String samAccountName, String password, ArrayList essenAttrList, String upn
   ) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AddUser(domainDetails, containerName, username, samAccountName, password, essenAttrList, upn, errHdlr);
   }

   public static long addContact(Properties domainDetails, String containerName, String contactName) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AddContact(domainDetails, containerName, contactName, errHdlr);
   }

   public static long addComputer(Properties domainDetails, String containerName, String computerName, String samAccountName, String password) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AD_AddComputer(domainDetails, containerName, computerName, samAccountName, password, new ArrayList(), new ArrayList(), new ArrayList(), errHdlr);
   }

   public static long addGroup(Properties domainDetails, String containerName, String groupName, ArrayList essenAttrList) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AddGroup(domainDetails, containerName, groupName, essenAttrList, errHdlr);
   }

   public static long addOU(Properties domainDetails, String objectClass, String objectName, String containerName) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AddOU(domainDetails, objectClass, objectName, containerName, errHdlr);
   }

   public static synchronized boolean authenticateADCredentials(String domain, String userName, String password) {
      return AuthenticateADCredentials(domain, userName, password);
   }

   public static String getDomainAdminsName() {
      return GetDomainAdminsName();
   }

   public static boolean pingIP(String publicIP) {
      return PingIP(publicIP);
   }

   public static long addDynamicDLGroup(Properties domainDetails, String containerName, String groupName, ArrayList essenAttrList) {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      return AddDynamicDLGroup(domainDetails, containerName, groupName, essenAttrList, errHdlr);
   }

   public static boolean isServiceInstalled(String serviceName) {
      return CheckInstalled(serviceName);
   }

   public static String createUserSearchQuery(String loginName, ArrayList<String> loginAttributes) {
      String ldpStr = "";
      StringBuilder query = new StringBuilder();

      try {
         loginName = StrUtil.ldapEscape(loginName);
         query.append("(&(objectClass=user)(objectCategory=person)");

         for (int i = 0; i < loginAttributes.size(); i++) {
            if (i == 0) {
               query.append("(|");
            }

            ldpStr = "(" + loginAttributes.get(i) + "=" + loginName + ")";
            query.append(ldpStr);
            if (i == loginAttributes.size() - 1) {
               query.append("))");
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error Creating LDAP String : " + var5.getMessage());
         var5.printStackTrace();
      }

      return query.toString();
   }

   public static void deleteUser(Properties domainProps, String dn) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      DeleteUser(domainProps, dn, errHdlr);
      handleError(errHdlr, dn);
      handleError(errHdlr, domainProps.getProperty("DOMAIN_NAME"));
   }

   public static int getConsoleCodePage() {
      return GetConsoleCodePage();
   }

   static {
      try {
         logger.log(Level.INFO, "ADSNativeHandler loadLibrary : ManageEngineADSFramework.dll");
         System.loadLibrary("ManageEngineADSFramework");
         InitializeClassIDs();
         logger.log(Level.INFO, "Calling Initialize classIDs from java in Static Block..");
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
