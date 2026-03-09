package com.manageengine.ads.fw.onpremise.roboupdate;

import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.URLConnection;
import java.net.Proxy.Type;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public class RoboUpdateUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String PATCH_LOCATION = "/Patch/Roboupdate";

   public static String processCreatorURL(String creatorURL) {
      URLConnection connection = null;
      BufferedReader br = null;
      String patchString = null;

      try {
         URL url = new URL(creatorURL);
         String protocolType = url.getProtocol();
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         if (proxySettings != null && proxySettings.length() > 0) {
            Proxy proxy = new Proxy(
               Type.HTTP, new InetSocketAddress((String)proxySettings.get("SERVER_NAME"), Integer.parseInt((String)proxySettings.get("PORT")))
            );
            if (protocolType.equals("https")) {
               connection = (HttpsURLConnection)url.openConnection(proxy);
            } else {
               connection = (HttpURLConnection)url.openConnection(proxy);
            }

            if (proxySettings.has("USER_NAME")) {
               String encodedUserPwd = MimeUtility.encodeText((String)proxySettings.get("USER_NAME") + ":" + (String)proxySettings.get("PASSWORD"));
               connection.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
            }
         } else if (protocolType.equals("https")) {
            connection = (HttpsURLConnection)url.openConnection();
         } else {
            connection = (HttpURLConnection)url.openConnection();
         }

         if (protocolType.equals("https")) {
            ((HttpsURLConnection)connection).setRequestMethod("POST");
         } else {
            ((HttpURLConnection)connection).setRequestMethod("POST");
         }

         br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
         patchString = br.readLine();
         br.close();
      } catch (Exception var17) {
         logger.log(Level.INFO, "Error in parsing the URL :" + var17.getMessage());
      } finally {
         try {
            if (br != null) {
               br.close();
            }
         } catch (Exception var16) {
            logger.log(Level.INFO, " ", (Throwable)var16);
         }
      }

      return patchString;
   }

   public static void setPatchFolderPermission() throws Exception {
      String command = null;
      String params = null;
      File patch = new File(com.manageengine.ads.fw.roboupdate.RoboUpdateUtil.createFolder("\\Patch"));
      String patchFolder = patch.getAbsolutePath();

      try {
         if (!patch.exists()) {
            command = "cmd";
            params = "/c mkdir '" + patchFolder + "'";
            ProcessUtil.execute(true, command, params);
         }

         String icacls = System.getenv("WINDIR") + File.separator + "system32\\icacls.exe";
         File icaclsExe = new File(icacls);
         String cacls = System.getenv("WINDIR") + File.separator + "system32\\cacls.exe";
         File caclsExe = new File(cacls);
         if (icaclsExe.exists()) {
            params = "'" + patchFolder + "' /grant *S-1-5-11:(NP)(RX)";
            ProcessUtil.execute(true, icacls, params);
            params = "'" + patchFolder + "' /T /grant:r *S-1-5-11:(OI)(CI)F";
            ProcessUtil.execute(true, icacls, params);
            params = "'" + patchFolder + "' /T /C /grant *S-1-5-11:(OI)(CI)(F)";
            ProcessUtil.execute(true, icacls, params);
         } else if (caclsExe.exists()) {
            File convertSID = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "ConvertSIDTOAccountName.exe");
            command = convertSID.getAbsolutePath();
            String accountName = ProcessUtil.execute(command);
            if (accountName != null) {
               params = "'" + patchFolder + "' /E /G " + accountName + ":R";
               ProcessUtil.execute(true, cacls, params);
               params = "'" + patchFolder + "' /E /T /C /G " + accountName + ":F";
               ProcessUtil.execute(true, cacls, params);
            }
         }
      } catch (Exception var10) {
         throw var10;
      }
   }

   public static String createFolder(String folderName) {
      String homeDir = System.getProperty("server.home");
      String folder = homeDir + folderName;
      File file = new File(folder);
      if (!file.exists()) {
         file.mkdirs();
      }

      return folder;
   }

   public static JSONObject constructCriteria(
      String productName, String buildNumber, Long patchNo, String[] emailId, String customerId, String country, String productLocale
   ) {
      JSONObject criteriaObject = new JSONObject();
      criteriaObject.put("downloadCountCriteria", "((DOWNLOAD_LIMIT>=0) ||(CX_DOWNLOAD_LIMIT>=0))");
      criteriaObject.put("productCriteria", "(PRODUCT_NAME==\"" + productName + "\"|| PRODUCT_NAME = \"ALL\")");
      criteriaObject.put("sameBuildNumberCriteria", "(BUILD_NO==" + buildNumber + " && !EXCLUDED_BUILDS.contains(\"" + buildNumber + "\"))");
      criteriaObject.put("higherBuildNumberCriteria", "(BUILD_NO>" + buildNumber + " && !EXCLUDED_BUILDS.contains(\"" + buildNumber + "\"))");
      String subscriberCriteria = "(REGISTERED_USERS==\"ALL\"";
      String excludedEmailCriteria = "(";
      if (emailId != null && emailId.length > 0) {
         for (String email : emailId) {
            subscriberCriteria = subscriberCriteria + "|| REGISTERED_USERS.contains(\"" + email + "\")";
            excludedEmailCriteria = excludedEmailCriteria.equals("(")
               ? excludedEmailCriteria + "!EXCLUDED_MAIL_IDS.contains(\"" + email + "\")"
               : excludedEmailCriteria + "&& !EXCLUDED_MAIL_IDS.contains(\"" + email + "\")";
         }

         subscriberCriteria = subscriberCriteria + ")";
         excludedEmailCriteria = excludedEmailCriteria + ")";
         criteriaObject.put("subscriberCriteria", subscriberCriteria);
         criteriaObject.put("excludedEmailCriteria", excludedEmailCriteria);
      }

      if (customerId != null) {
         criteriaObject.put("excludedCustomerIdCriteria", "(!EXCLUDED_CX_IDS.contains(\"" + customerId + "\"))");
      }

      if (patchNo != null) {
         criteriaObject.put("higherPatchNumberCriteria", "(PATCH_NO>" + patchNo + ")");
      }

      if (productLocale != null) {
         String includedCountryCriteria = country != null ? " || INCLUDED_COUNTRIES.contains(\"" + country + "\")" : "";
         String excludedCountryCriteria = country != null ? " && !EXCLUDED_COUNTRIES.contains(\"" + country + "\")" : "";
         criteriaObject.put(
            "localeIncludedCriteria", "(INCLUDED_COUNTRIES==\"ALL\" || INCLUDED_COUNTRIES.contains(\"" + productLocale + "\")" + includedCountryCriteria + ")"
         );
         criteriaObject.put("localeExcludedCriteria", "(!EXCLUDED_COUNTRIES.contains(\"" + productLocale + "\")" + excludedCountryCriteria + ")");
      }

      return criteriaObject;
   }
}
