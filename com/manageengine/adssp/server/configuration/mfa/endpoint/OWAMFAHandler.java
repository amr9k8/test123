package com.manageengine.adssp.server.configuration.mfa.endpoint;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod;
import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.ZipUtility;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import java.util.zip.ZipOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class OWAMFAHandler {
   private static Logger logger = Logger.getLogger(OWAMFAHandler.class.getName());
   public static final String OWA_MFA_TABLE = "SSPOWAMFAVerificationsSettings";
   private static final String SIGN_PREFIX = "ADSSPAUTH";
   public static final String TFATRUST_TABLE = "SSPTFATrust";
   public static final String OWA_MFA_TRUST_VALIDITY = "OWA_MFA_TRUST_VALIDITY";
   public static final String IISMFAMODULE_LOCATION = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "resources"
      + File.separator
      + "Dependencies"
      + File.separator
      + "IISMFAModule";
   private static final Long[] UNSUPPORED_AUTHIDS = new Long[]{MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID};

   public static String getSecretKey(String key, boolean generateIfNotExists) {
      try {
         if (!StringUtil.isEmpty(key)) {
            String tableName = "SSPProtectedAppAPIs";
            Criteria criteria = new Criteria(Column.getColumn("SSPProtectedAppAPIs", "APP_NAME"), key, 0);
            DataObject dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", criteria);
            if (dataObject.isEmpty() && generateIfNotExists) {
               logger.log(Level.SEVERE, "OWAMFAHandler :: getSecretKey : Generating new API secret key for " + key);
               String secretKey = StrUtil.generateUniqueCode(
                  40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", SecureRandomDRBGType.CTR_DRBG
               );
               Row row = new Row("SSPProtectedAppAPIs");
               row.set("APP_NAME", key);
               row.set("SECRET_KEY", secretKey);
               dataObject.addRow(row);
               DBUtil.getPersistenceLite().add(dataObject);
               dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", criteria);
            }

            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow("SSPProtectedAppAPIs");
               return (String)row.get("SECRET_KEY");
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "OWAMFAHandler :: getSecretKey : Exception - ", (Throwable)var7);
      }

      return null;
   }

   public static void downloadOWAIISModule(HttpServletResponse response) throws Exception {
      BufferedReader reader = null;
      FileWriter writer = null;
      ByteArrayOutputStream baos = null;
      ZipOutputStream zipos = null;

      try {
         JSONObject accessURLProps = AccessURLHandler.getAccessURLProperties();
         String secretKey = getSecretKey("OWA_SKEY", true);
         Boolean bypassConnErr = (Boolean)AgentSchedulerHandler.getCustomPropValue("OWA_MFA_BYPASS_CONNECTIONERROR");
         bypassConnErr = bypassConnErr != null ? bypassConnErr : false;
         Map<String, String> owaExtProps = new HashMap<>();
         owaExtProps.put("%ServerName%", accessURLProps.optString("SERVER_NAME", null));
         owaExtProps.put("%ServerPortNo%", accessURLProps.optString("PORT_NO", null));
         owaExtProps.put("%ServerContextPath%", accessURLProps.optString("CONTEXT", ""));
         owaExtProps.put("%SecretKey%", secretKey);
         owaExtProps.put("%BypassMFAOnConnectionError%", bypassConnErr.toString());
         File tempDir = new File(FileUtil.WEBAPP_HOME + File.separator + "temp");
         if (!tempDir.exists()) {
            tempDir.mkdirs();
         }

         File tempOwaDir = new File(tempDir.getAbsolutePath() + File.separator + "OwaExtension");
         if (tempOwaDir.exists()) {
            tempOwaDir.delete();
         }

         tempOwaDir.mkdirs();
         File owaExtLibrary = new File(
            System.getProperty("user.dir") + File.separator + ".." + File.separator + "lib" + File.separator + "native" + File.separator + "ADSSPOWAModule.dll"
         );
         File owaVirFile = new File(IISMFAMODULE_LOCATION + File.separator + "ADSSPWebLoader.aspx");
         File owaExtSetupScript = new File(IISMFAMODULE_LOCATION + File.separator + "setupIISMFAModule.ps1");
         File owaExtTempSetupScript = new File(tempOwaDir.getAbsolutePath() + File.separator + "setupIISMFAModule.ps1");
         File owaErrorImage = new File(IISMFAMODULE_LOCATION + File.separator + "error.png");
         FileUtils.copyFile(owaExtSetupScript, owaExtTempSetupScript);
         reader = new BufferedReader(new FileReader(owaExtTempSetupScript));
         String line = reader.readLine();

         StringBuilder scriptConterBuilder;
         for (scriptConterBuilder = new StringBuilder(""); line != null; line = reader.readLine()) {
            scriptConterBuilder.append(line);
            scriptConterBuilder.append(System.lineSeparator());
         }

         reader.close();
         String scriptContent = scriptConterBuilder.toString();

         for (Entry<String, String> prop : owaExtProps.entrySet()) {
            String key = prop.getKey();
            String value = prop.getValue();
            scriptContent = scriptContent.replaceAll(key, value == null ? "" : value);
         }

         writer = new FileWriter(owaExtTempSetupScript);
         writer.write(scriptContent);
         writer.flush();
         writer.close();
         baos = new ByteArrayOutputStream();
         zipos = new ZipOutputStream(baos);
         ZipUtility.compressFiles("AdsspOWAIISModule", zipos, new File[]{owaExtLibrary, owaVirFile, owaExtTempSetupScript, owaErrorImage});
         zipos.close();
         byte[] zipBytes = baos.toByteArray();
         response.setHeader("Content-Disposition", "attachment; filename=\"AdsspOWAIISModule.zip\"");
         response.setContentType("application/zip");
         response.setContentLength(zipBytes.length);
         response.getOutputStream().write(zipBytes);
         response.flushBuffer();
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "OWAMFAHandler :: downloadOWAIISModule : Exception - ", (Throwable)var26);
      } finally {
         CommonUtil.closeResources(reader, writer, zipos, baos);
      }
   }

   public static String signResponse(String sysMfaKey, String sysMfaResult, JSONObject cookieData) {
      try {
         long time = System.currentTimeMillis();
         long seconds = time / 1000L;
         String skey = getSecretKey("OWA_SKEY", false);
         String cookieValue = "";
         if (cookieData != null) {
            cookieValue = cookieData.get("COOKIE_VALUE") + ":" + cookieData.get("AGE") + ":" + cookieData.get("SECURE") + ":" + cookieData.get("PATH");
         }

         String response = sysMfaResult + "|" + sysMfaKey + "|" + seconds + "|" + cookieValue;
         String encodedString = Base64.getEncoder().encodeToString(response.getBytes());
         String responseData = "ADSSPAUTH|" + encodedString;
         String sig_response = SecurityHandler.getHMACHash(skey, responseData, "HmacSHA256");
         return responseData + "|" + sig_response;
      } catch (Exception var13) {
         var13.printStackTrace();
         return "";
      }
   }

   public static JSONObject createMFATrust(String loginName, String domainName, Long policyId, HttpServletRequest request) {
      try {
         JSONObject requestObject = new JSONObject();
         MFAUtil.parseRequest(request, requestObject);
         String userAgent = request.getHeader("User-Agent");
         Long time = System.currentTimeMillis();
         String ip = request.getRemoteAddr();
         JSONObject reqHostDetails = CommonUtil.getHostDetails(requestObject.getString("IP_ADDRESS"));
         int accessModuleId = MFAAudit.getMFAAccessModuleId("LOGIN", MFAAudit.getMFAAccessEndPointID(requestObject));
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), MFAUtil.TRUST_MODE_OWA_LOGIN, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "IP"), ip, 0));
         CommonUtil.getPersistence().delete(crit);
         long expiryTimePeriod = MFAUtil.getMFACookieValidity(policyId, MFAUtil.TRUST_MODE_OWA_LOGIN);
         Long userLoginId = ADMPUserHandler.getLoginId(loginName, domainName);
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         logger.log(
            Level.INFO,
            "Entered in OWAMFAHandler createMFATrust  Method ::  Policy Id ::"
               + policyId
               + "  Login Id ::"
               + userLoginId
               + "  MFA Type :: OWAMFA         Host::"
               + request.getRemoteHost()
               + "   User Agent ::"
               + userAgent
         );
         Row r = new Row("SSPTFATrust");
         r.set("MODE_ID", MFAUtil.TRUST_MODE_OWA_LOGIN);
         r.set("LOGIN_NAME", loginName);
         r.set("DOMAIN_NAME", domainName);
         r.set("USER_AGENT", userAgent);
         r.set("IP", ip);
         r.set("HOST", reqHostDetails.optString("host", "-"));
         r.set("TIME", time);
         r.set("EXPIRY_TIME", System.currentTimeMillis() + expiryTimePeriod);
         r.set("MODULE_ID", accessModuleId);
         r.set("ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId(requestObject));
         obj.addRow(r);
         CommonUtil.getPersistence().update(obj);
         JSONObject cookieParams = new JSONObject();
         cookieParams.put("MODE_ID", MFAUtil.TRUST_MODE_OWA_LOGIN);
         cookieParams.put("LOGIN_NAME", loginName);
         cookieParams.put("DOMAIN_NAME", domainName);
         cookieParams.put("USER_AGENT", userAgent);
         JSONObject cookieData = new JSONObject();
         cookieData.put("COOKIE_VALUE", AuthUtil.getEncryptedPassword(cookieParams.toString(), String.valueOf(time), "MD5"));
         cookieData.put("PATH", "/");
         cookieData.put("SECURE", true);
         cookieData.put("AGE", expiryTimePeriod / 1000L);
         return cookieData;
      } catch (Exception var18) {
         var18.printStackTrace();
         return null;
      }
   }

   public static Boolean isValidMFATrustPresent(HttpServletRequest request, String loginName, String domainName, String tfaCookie) {
      try {
         if (tfaCookie != null && !tfaCookie.equals("")) {
            String userAgent = request.getHeader("user-agent");
            Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), MFAUtil.TRUST_MODE_OWA_LOGIN, 0));
            DataObject trustDO = CommonUtil.getPersistence().get("SSPTFATrust", crit);
            if (!trustDO.isEmpty()) {
               Row r = trustDO.getRow("SSPTFATrust");
               String time = String.valueOf(r.get("TIME"));
               JSONObject cookieParams = new JSONObject();
               cookieParams.put("MODE_ID", r.get("MODE_ID"));
               cookieParams.put("LOGIN_NAME", r.get("LOGIN_NAME"));
               cookieParams.put("DOMAIN_NAME", domainName);
               cookieParams.put("USER_AGENT", userAgent);
               if (tfaCookie.equals(AuthUtil.getEncryptedPassword(cookieParams.toString(), time, "MD5"))) {
                  return true;
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return false;
   }

   public static JSONArray getOWAMfaConfiguration(Long policyId, JSONObject requestObject, boolean checkNonSup, boolean getOnlyEnabled) {
      JSONArray owaMfaDetails = new JSONArray();

      try {
         owaMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "OWA", getOnlyEnabled);
         if (!getOnlyEnabled) {
            JSONArray authArray = new JSONArray();

            for (int i = 0; i < owaMfaDetails.length(); i++) {
               JSONObject authDetail = owaMfaDetails.getJSONObject(i);
               if (isOWASupportedAuth(authDetail.getLong("AUTHENTICATOR_ID"))) {
                  authArray.put(authDetail);
               }
            }

            return authArray;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "OWAMFAHandler :: getOWAMfaConfiguration : Exception - ", (Throwable)var8);
      }

      return owaMfaDetails;
   }

   public static boolean isOWASupportedAuth(Long authId) throws Exception {
      return authId == null || !Arrays.asList(UNSUPPORED_AUTHIDS).contains(authId);
   }

   public static Boolean isDeprecatedAPIsRestricted() {
      return Boolean.valueOf(ADSSPPersUtil.getSyMParameter("RESTRICT_OWA_AGENT_DEPRECATED_VERSIONS"));
   }

   public static int[] parseModuleVersion(String moduleVersion) {
      ArrayList<Integer> versionMap = new ArrayList<>();
      if (moduleVersion != null) {
         String[] versionSplit = moduleVersion.split("\\.");

         for (int i = 0; i < versionSplit.length && i < 4; i++) {
            versionMap.add(Integer.parseInt(versionSplit[i]));
         }
      }

      return versionMap.stream().mapToInt(Integer::intValue).toArray();
   }

   public static boolean isModuleVersionSupported(int[] inputVersionMap, int[] supportedVersionArr) {
      for (int i = 0; i < inputVersionMap.length; i++) {
         if (inputVersionMap[i] != supportedVersionArr[i]) {
            return inputVersionMap[i] > supportedVersionArr[i];
         }
      }

      return true;
   }

   public static boolean isAPIAuthorized(HttpServletRequest request) throws Exception {
      try {
         String authScheme = "Basic ";
         String authHash = request.getHeader("Authorization") != null ? request.getHeader("Authorization") : request.getParameter("authzHash");
         if (StringUtil.isEmpty(authHash) || !authHash.startsWith("Basic ")) {
            throw new IllegalArgumentException("INVALID_AUTH_REQUEST_DATA");
         }

         authHash = authHash.substring("Basic ".length());
         StringBuilder apiRequestData = new StringBuilder();
         if (!HTTPMethod.POST.toString().equalsIgnoreCase(request.getMethod()) && !HTTPMethod.GET.toString().equalsIgnoreCase(request.getMethod())) {
            logger.log(Level.SEVERE, "OWAMFAHandler :: getAuthHashData : Invalid HTTP method");
            throw new Exception("AUTH_FAILED");
         }

         String date = request.getHeader("X-Adssp-Date") != null ? request.getHeader("X-Adssp-Date") : request.getParameter("timestamp");
         if (StringUtil.isEmpty(date)) {
            logger.log(Level.SEVERE, "OWAMFAHandler :: getAuthHashData : Invalid Date header");
            throw new Exception("INVALID_AUTH_REQUEST_DATA");
         }

         SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
         rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
         Date dateObj = rfc2822DateFormat.parse(date);
         long timeDelay = Math.abs(new Date().getTime() - dateObj.getTime());
         if (timeDelay >= 90000L) {
            logger.log(
               Level.SEVERE,
               "OWAMFAHandler :: getAuthHashData : Time varies more than 5 mins: Invalid request or the time is not in sync between the client and ADSelfService Plus server"
            );
            throw new Exception("AUTH_FAILED");
         }

         apiRequestData.append(date);
         apiRequestData.append(request.getMethod());
         String apiURI = Stream.of("/owa/RestAPI/WindowsLogonTFA", "/owa/jsp/showLogin.jsp")
            .filter(request.getRequestURI()::endsWith)
            .findFirst()
            .orElseThrow(() -> {
               return new Exception("URI_NOT_ALLOWED");
            });
         apiRequestData.append(apiURI);
         String authHashData = apiRequestData.toString();
         String secretKey = getSecretKey("OWA_SKEY", false);
         if (StringUtil.isEmpty(secretKey)) {
            logger.log(Level.SEVERE, "OWAMFAHandler :: isAPIAuthorized : Permission denied since invalid Secret key ");
            throw new Exception("INVALID_AUTH_REQUEST_DATA");
         }

         String hmacHash = SecurityHandler.getHMACHash(secretKey, authHashData, "HmacSHA256");
         if (!StringUtil.isEmpty(hmacHash) && authHash.equals(org.apache.commons.codec.binary.Base64.encodeBase64String(hmacHash.getBytes()))) {
            if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_OWA_MFA)) {
               logger.log(Level.SEVERE, "OWAMFAHandler :: isAPIAuthorized  : Professional License is required");
               throw new ADSSPException("LICENSE_INSUFFICIENT");
            }

            return true;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "OWAMFAHandler :: isAPIAuthorized : Exception - ", (Throwable)var9);
      }

      return false;
   }
}
