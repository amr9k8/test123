package com.manageengine.ads.fw.version;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.onpremise.mssp.util.OnPremMSSPUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class VersionManager {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static HashMap<Long, JSONObject> productVersionDetails = new HashMap<>();

   public static boolean isVersionCompatible(Long productId) throws Exception {
      boolean isVersionCompatible = false;

      try {
         StringBuilder url = getAPIURL(productId);
         return isVersionCompatible(productId, url);
      } catch (Exception var3) {
         throw var3;
      }
   }

   public static boolean isVersionCompatibleForFeature(Long productId, String feature) {
      boolean isVersionCompatible = false;

      try {
         JSONObject versionDetails = getProductVersion(productId);
         isVersionCompatible = isVersionCompatible(productId, versionDetails);
         Long fVersion = CommonUtil.getSupportedVersion(productId, feature);
         isVersionCompatible = isVersionCompatible && fVersion <= versionDetails.getLong("BUILD_NUMBER");
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while checking version compatibility", (Throwable)var5);
      }

      return isVersionCompatible;
   }

   public static boolean isVersionCompatible(Long productId, StringBuilder url, Properties properties) throws Exception {
      return isVersionCompatible(productId, url, properties, false);
   }

   public static boolean isVersionCompatible(Long productId, StringBuilder url, Properties properties, boolean formatDomainUserName) throws Exception {
      new JSONObject();

      try {
         JSONObject versionDetails = getProductVersion(productId, url, properties, formatDomainUserName);
         out.log(Level.INFO, "Inside the isVersionCompatible(Long productId,StringBuilder url) method. Version Details are " + versionDetails);
         if (versionDetails == null) {
            throw new Exception(VersionManagerErrorHandler.getErrorObject("00000300").toString());
         } else {
            isVersionCompatible(productId, versionDetails);
            return true;
         }
      } catch (Exception var6) {
         throw var6;
      }
   }

   public static boolean isVersionCompatible(Long productId, JSONObject versionDetails) throws Exception {
      String productName = versionDetails.optString("PRODUCT_NAME", null);
      Long buildNo = versionDetails.getLong("BUILD_NUMBER");
      if (CommonUtil.isMSSP()) {
         productId = OnPremMSSPUtil.getProductId(productId);
      }

      Criteria c = new Criteria(Column.getColumn("ADSProductVersions", "PRODUCT_ID"), productId, 0);
      DataObject dO = CommonUtil.getCachedPersistence().get("ADSProductVersions", c);
      Row apiRow = dO.getRow("ADSProductVersions");
      Long minBuild = (Long)apiRow.get("MIN_BUILD_NUMBER");
      Long maxBuild = (Long)apiRow.get("MAX_BUILD_NUMBER");
      String integratedProduct = CommonUtil.getProductName(String.valueOf(productId));
      if (!integratedProduct.equalsIgnoreCase(productName)) {
         throw new Exception(VersionManagerErrorHandler.getErrorObject("00000400").toString());
      } else if (buildNo < minBuild) {
         throw new Exception(VersionManagerErrorHandler.getErrorObject("00000100").toString());
      } else {
         if (maxBuild != -1L && buildNo > maxBuild) {
            out.log(Level.INFO, "BuildNo exceeds the max build number buildNo : " + buildNo + " MaxbuildNo : " + maxBuild);
         }

         return true;
      }
   }

   public static boolean isVersionCompatible(Long productId, StringBuilder url) throws Exception {
      return isVersionCompatible(productId, url, null);
   }

   public static void resetCachedProductVersion(Long productId) {
      if (productId != null) {
         productVersionDetails.remove(productId);
      } else {
         productVersionDetails.clear();
      }
   }

   public static JSONObject getCachedProductVersion(Long productId) {
      JSONObject versionDetails = new JSONObject();

      try {
         if (productVersionDetails.containsKey(productId)) {
            return productVersionDetails.get(productId);
         }

         versionDetails = getProductVersion(productId);
         productVersionDetails.put(productId, versionDetails);
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Exception in getProductVersion", (Throwable)var3);
      }

      return versionDetails;
   }

   public static JSONObject getProductVersion(Long productId) throws Exception {
      new JSONObject();

      try {
         StringBuilder url = getAPIURL(productId);
         return getProductVersion(productId, url);
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Exception in getProductVersion", (Throwable)var3);
         throw new Exception(VersionManagerErrorHandler.getErrorObject("00000300").toString(), var3);
      }
   }

   public static JSONObject getProductVersion(Long productId, StringBuilder url, Properties properties) throws Exception {
      return getProductVersion(productId, url, properties, false);
   }

   public static JSONObject getProductVersion(Long productId, StringBuilder url, Properties properties, boolean formatDomainUserName) throws Exception {
      JSONObject versionDetails = null;

      try {
         Properties requestParams = new Properties();
         String apiName = null;
         boolean hasCredential = properties != null
            && !StringUtil.isNullOrEmpty(properties.getProperty("USERNAME"))
            && !StringUtil.isNullOrEmpty(properties.getProperty("PASSWORD"));
         if (CommonUtil.isProductIntegrated(productId) && !hasCredential && !CommonUtil.isSameHost(new URL(url.toString()).getHost())) {
            apiName = "GET_PRODUCT_VERSION_API";
         } else {
            apiName = "GET_PRODUCT_VERSION";
            if (hasCredential) {
               String userName = properties.getProperty("USERNAME");
               if (formatDomainUserName) {
                  String domainName = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getDomainName() : null;
                  String appDN = CommonUtil.getApplicationDomainName();
                  JSONObject credentials = StrUtil.parseUserCredential(domainName, userName);
                  if (!credentials.optString("domainName").equalsIgnoreCase(appDN)) {
                     requestParams.put("domainName", credentials.get("domainName"));
                     requestParams.put("isProductUser", false);
                     requestParams.put("USERNAME", credentials.get("loginName"));
                  } else {
                     requestParams.put("USERNAME", credentials.get("loginName"));
                     requestParams.put("isProductUser", true);
                  }

                  requestParams.put("method", "POST");
               } else {
                  requestParams.put("USERNAME", userName);
               }

               requestParams.put("PASSWORD", properties.getProperty("PASSWORD"));
            }
         }

         try {
            versionDetails = getVersionDetails(productId, new StringBuilder(url), apiName, requestParams, formatDomainUserName);
         } catch (Exception var12) {
            out.log(Level.INFO, "Exception in getVersionDetails using" + apiName);
         }

         boolean isInvalidCredentials = versionDetails != null && versionDetails.optString("ERROR_CODE").equals("00003000");
         if (JSONUtil.isNullOrEmpty(versionDetails) || !versionDetails.has("BUILD_NUMBER") && !isInvalidCredentials) {
            out.log(Level.INFO, "Trying with old get product version servlet" + apiName);
            JSONObject oldServletVersionDetails = getVersionDetails(productId, url, "GET_PRODUCT_VERSION", new Properties());
            if (oldServletVersionDetails.has("BUILD_NUMBER")) {
               versionDetails = oldServletVersionDetails;
            }
         }

         if (versionDetails == null) {
            throw new Exception("00000300");
         } else if (versionDetails.has("ERROR_CODE")) {
            throw new Exception(versionDetails.optString("ERROR_CODE"));
         } else {
            return versionDetails;
         }
      } catch (Exception var13) {
         if (var13.getMessage().equals("00000011")) {
            throw new Exception(new RestAPIErrorHandlerImpl().getErrorProperties("00000011").toString());
         } else if (var13.getMessage().equals("00000003")) {
            throw new Exception(new RestAPIErrorHandlerImpl().getErrorProperties("00000003").toString());
         } else if (var13.getMessage().contains("servlet/GetProductVersion")) {
            throw new Exception(VersionManagerErrorHandler.getErrorObject("00000400").toString());
         } else if (var13.getMessage().equals("00003000")) {
            throw new Exception(ADSErrorHandler.getErrorObject("00003000").toString());
         } else if (var13.getMessage().equals("00007")) {
            throw new Exception(ADSErrorHandler.getErrorObject("00007").toString());
         } else if (var13.getMessage().equals("00006000")) {
            throw new Exception(ADSErrorHandler.getErrorObject("00006000").toString());
         } else if (var13.getMessage().equals("00001000")) {
            throw new Exception(ADSErrorHandler.getErrorObject("00001000").toString());
         } else if (!(var13.getCause() instanceof SocketException) && !(var13.getCause() instanceof SocketTimeoutException)) {
            throw new Exception(VersionManagerErrorHandler.getErrorObject("00000300").toString(), var13.getCause());
         } else {
            throw new Exception(new RestAPIErrorHandlerImpl().getErrorProperties("00000020").toString(), var13.getCause());
         }
      }
   }

   private static JSONObject getVersionDetails(Long productId, StringBuilder url, String apiName, Properties requestParams) throws Exception {
      return getVersionDetails(productId, url, apiName, requestParams, false);
   }

   private static JSONObject getVersionDetails(Long productId, StringBuilder url, String apiName, Properties requestParams, boolean isServletAPI) throws Exception {
      Long apiId = RestAPIUtil.getAPIId(productId, apiName);
      Criteria c = new Criteria(Column.getColumn("ADSProductAPIs", "API_ID"), apiId, 0);
      DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIs", c);
      Row row = dO.getRow("ADSProductAPIs");
      url.append(row.get("API_URL"));
      RestAPI restApi = new RestAPI(productId);
      if (isServletAPI) {
         restApi.execute(url, requestParams);
      } else {
         restApi.execute(apiId, url, requestParams);
      }

      String responseText = null;

      try {
         responseText = restApi.getResponseText();
      } catch (Exception var13) {
         responseText = var13.getMessage();
      }

      boolean isJSON = JSONUtil.isJSONValid(responseText);
      JSONObject versionDetails;
      if (isJSON) {
         versionDetails = new JSONObject(responseText);
      } else {
         versionDetails = new JSONObject();
         versionDetails.put("ERROR_CODE", responseText);
      }

      return versionDetails;
   }

   public static JSONObject getProductVersion(Long productId, StringBuilder url) throws Exception {
      return getProductVersion(productId, url, null);
   }

   private static StringBuilder getAPIURL(Long productId) {
      StringBuilder url = new StringBuilder();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProductDetails", c);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSProductDetails");
            url.append((String)row.get("PROTOCOL"));
            url.append("://");
            url.append((String)row.get("HOST"));
            url.append(":");
            url.append((Integer)row.get("PORT"));
            if (row.get("CONTEXT") != null) {
               url.append("/");
               url.append((String)row.get("CONTEXT"));
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return url;
   }

   public static boolean isCompatibleVersion(Long productId) {
      boolean isCompatible = false;

      try {
         isCompatible = isVersionCompatible(productId);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception while checking version compatibility", (Throwable)var3);
      }

      return isCompatible;
   }
}
