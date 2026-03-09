package com.manageengine.ads.fw.authentication.smartcard;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.cert.X509Certificate;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SmartCardAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile SmartCardAPI instance = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   static Boolean isAddCASuccess = Boolean.FALSE;
   static String addCAMessage = "";

   public static SmartCardAPI getInstance() {
      if (instance == null) {
         synchronized (SmartCardAPI.class) {
            if (instance == null) {
               instance = new SmartCardAPI();
            }
         }
      }

      return instance;
   }

   private SmartCardAPI() {
   }

   public String addSmartCardConfiguration(HttpServletRequest request, HttpServletResponse response) {
      try {
         List requestItem = null;
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         new JSONObject();
         JSONObject certFileJson = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "cretFileUpload")
            : FileUtil.getFileFromRequest(request, "cretFileUpload");
         return this.addSmartCardConfiguration(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), certFileJson);
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public String addSmartCardConfiguration(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject certFileJson) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (!SSLHandler.isSSLEnabled()) {
         addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.alert_enable_ssl_port");
         return null;
      } else {
         try {
            File certFile = (File)certFileJson.opt("FILE");
            String certFileName = certFileJson.optString("FILE_NAME");
            boolean isValidfileExtension = com.manageengine.ads.fw.common.util.FileUtil.validateFileExtension(
               certFileName, "CERTIFICATE_PATH", "certificate", 1000L, new String[]{"crt", "cer"}
            );
            if (isValidfileExtension) {
               InputStream licenseFileContents = new FileInputStream(certFile);
               String smartCardParams = requestParams.optString("smartCardParams", null);
               JSONObject jsonObj = new JSONObject(smartCardParams);
               X509Certificate x509Cert = null;

               try {
                  x509Cert = X509Certificate.getInstance(licenseFileContents);
               } catch (Exception var21) {
                  addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.alert_root_certificate_import_failed");
                  isAddCASuccess = Boolean.FALSE;
                  logger.log(Level.INFO, "", (Throwable)var21);
                  return null;
               }

               Date expiredOn = x509Cert.getNotAfter();
               Date currentDate = new Date();
               if (expiredOn.before(currentDate)) {
                  addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.alert_root_certificate_expired");
                  isAddCASuccess = Boolean.FALSE;
                  return null;
               }

               if (jsonObj.has("CRETIFICATE_MAPPING_ATTRIBUTE") && jsonObj.has("AD_MAPPING_ATTRIBUTE")) {
                  ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
                  JSONObject linkedDomainIds = new JSONObject();
                  JSONObject linkedDomains = (JSONObject)jsonObj.get("LINKED_DOMAINS");
                  Iterator it = linkedDomains.keys();

                  while (it.hasNext()) {
                     String domainName = (String)it.next();
                     if (!allowedDomainsList.contains(domainName)) {
                        addCAMessage = rb.getString("ads.admin.integration_settings.sync_now.api_not_authorized");
                        isAddCASuccess = Boolean.FALSE;
                        return null;
                     }

                     linkedDomainIds.put(domainName, domainName);
                  }

                  jsonObj.put("LINKED_DOMAINS", linkedDomainIds);
                  Long randomAliasName = System.currentTimeMillis();
                  logger.log(Level.INFO, "Add Certificate To Trusted Store is called");
                  String result = SmartCardHandler.addCertificateToTrustedStore(
                     certFileName, new ByteArrayInputStream(Files.readAllBytes(certFile.toPath())), randomAliasName
                  );
                  logger.log(Level.INFO, "Certificate To Trusted Store is result" + result);
                  if (result != "" && result != null) {
                     SmartCardHandler.addSmartCardDetails(x509Cert, jsonObj, certFileName, randomAliasName);
                     addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.successfully_added_smartcard");
                     isAddCASuccess = Boolean.TRUE;
                  } else {
                     addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
                     isAddCASuccess = Boolean.FALSE;
                  }

                  if (!SmartCardHandler.isSmartCardEnabled()) {
                     SmartCardHandler.enableDisableSmarCard(Boolean.TRUE);
                  }
               }
            }
         } catch (Exception var22) {
            logger.log(Level.INFO, "", (Throwable)var22);
            addCAMessage = rb.getString("ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
            isAddCASuccess = Boolean.FALSE;
         }

         return null;
      }
   }

   public String updateSmartCardConfiguration(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject json = new JSONObject();
      String message = "ads.admin.logon_settings.smartcard_settings.update_smartcard_failed";

      try {
         String smartCardParams = request.getParameter("params");
         JSONObject jsonObj = new JSONObject(smartCardParams);
         String smartCardId = jsonObj.optString("SMARTCARD_ID", null);
         String cretMappingAttr = jsonObj.optString("CRETIFICATE_MAPPING_ATTRIBUTE", null);
         String adMappingAttr = jsonObj.optString("AD_MAPPING_ATTRIBUTE", null);
         String ocspServerName = jsonObj.optString("OCSP_SERVER_NAME", null);
         Integer ocspServerPort = jsonObj.getInt("OCSP_SERVER_PORT");
         Boolean isEnabled = jsonObj.has("IS_ENABLED") ? jsonObj.getBoolean("IS_ENABLED") : null;
         JSONObject linkedDomains = (JSONObject)jsonObj.get("LINKED_DOMAINS");
         ArrayList<String> linkedDomainsList = SmartCardHandler.getAllLinkedDomains(jsonObj.optLong("SMARTCARD_ID"));
         ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
         JSONArray validSelectedDomainList = jsonObj.optJSONArray("LINKED_DOMAINS");
         linkedDomainsList.removeAll(allowedDomainsList);
         boolean isValidConfiguration = true;

         for (int i = 0; i < validSelectedDomainList.length(); i++) {
            if (!allowedDomainsList.contains(validSelectedDomainList.optString(i))) {
               message = "ads.admin.integration_settings.sync_now.api_not_authorized";
               isValidConfiguration = false;
               break;
            }

            linkedDomainsList.add(validSelectedDomainList.getString(i));
         }

         if (isValidConfiguration) {
            linkedDomains.put("LINKED_DOMAINS", linkedDomainsList);
            JSONObject linkedDomainIds = new JSONObject();
            Iterator it = linkedDomains.keys();

            while (it.hasNext()) {
               String domainName = (String)it.next();
               String domainId = ADSDomainHandler.getDomainDetails(domainName).optString("DOMAIN_NAME", null);
               linkedDomainIds.put(domainId, domainId);
            }

            jsonObj.put("LINKED_DOMAINS", linkedDomainIds);
            if (SmartCardHandler.updateSmartCardDetails(smartCardId, cretMappingAttr, adMappingAttr, ocspServerName, ocspServerPort, isEnabled, linkedDomains)) {
               message = "ads.admin.logon_settings.smartcard_settings.update_smartcard_success";
            } else {
               message = "ads.admin.logon_settings.smartcard_settings.update_smartcard_failed";
            }
         }

         json.put("smartCardStatus", SmartCardHandler.isSmartCardEnabled());
         json.putOpt("configuredSmartCardList", SmartCardHandler.getSmartCardList());
         json.put("statusMessage", rb.getString(message));
         request.setAttribute("RESPONSE_JSON", json);
      } catch (Exception var23) {
         logger.log(Level.INFO, "", (Throwable)var23);
         json.put("statusMessage", rb.getString(message));
      }

      return "SmartCardRows";
   }

   public String getSmartCardConfiguration(HttpServletRequest request, HttpServletResponse response) {
      JSONObject json = new JSONObject();

      try {
         String uniqueId = request.getParameter("uniqueId");
         if (uniqueId != null) {
            json = SmartCardHandler.getSmartCardDetails(new Long(uniqueId));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      CommonUtil.setResponseText(response, json.toString());
      return null;
   }

   public String showSmartCardConfigured(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject json = new JSONObject();
         json.putOpt("configuredSmartCardList", SmartCardHandler.getSmartCardList());
         json.put("smartCardStatus", SmartCardHandler.isSmartCardEnabled());
         json.put("domainList", SmartCardHandler.getDomainList());
         request.setAttribute("RESPONSE_JSON", json);
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return "SmartCard";
   }

   public String showSmartCardConfiguredRows(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject json = new JSONObject();
         json.putOpt("configuredSmartCardList", SmartCardHandler.getSmartCardList());
         json.put("statusMessage", addCAMessage);
         json.put("isAddCASuccess", isAddCASuccess);
         json.put("smartCardStatus", SmartCardHandler.isSmartCardEnabled());
         request.setAttribute("RESPONSE_JSON", json);
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return "SmartCardRows";
   }

   public String deleteSmartCardDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject json = new JSONObject();
      String uniqueId = request.getParameter("uniqueId");
      if (uniqueId != null) {
         SmartCardHandler.deleteSmartCardDetails(new Long(uniqueId));
         if (SmartCardHandler.isSmartCardDetailsEmpty()) {
            SmartCardHandler.enableDisableSmarCard(Boolean.FALSE);
            SmartCardHandler.updateClientAuth("false");
         }

         json.putOpt("configuredSmartCardList", SmartCardHandler.getSmartCardList());
         json.put("statusMessage", rb.getString("ads.admin.logon_settings.smartcard_settings.delete_smartcard_success"));
         json.put("smartCardStatus", SmartCardHandler.isSmartCardEnabled());
         request.setAttribute("RESPONSE_JSON", json);
      }

      return "SmartCardRows";
   }

   public String updateSmartCardStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String smartCardStatus = request.getParameter("smartCardStatus");
      SmartCardHandler.enableDisableSmarCard(Boolean.parseBoolean(smartCardStatus));
      if (SmartCardHandler.isSmartCardEnabled()) {
         json.put("smartCardStatus", Boolean.TRUE);
         json.put("statusMessage", rb.getString("ads.admin.logon_settings.smartcard_settings.successfully_enabled_smartcard"));
      } else {
         json.put("smartCardStatus", Boolean.FALSE);
         json.put("statusMessage", rb.getString("ads.admin.logon_settings.smartcard_settings.successfully_disabled_smartcard"));
      }

      json.putOpt("configuredSmartCardList", SmartCardHandler.getSmartCardList());
      request.setAttribute("RESPONSE_JSON", json);
      return "SmartCardRows";
   }

   public String getSmartCardConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject smartCardDetails = new JSONObject();
         boolean isSmartCardEnabled = SmartCardHandler.isSmartCardEnabled();
         smartCardDetails.put("IS_ENABLED", isSmartCardEnabled);
         smartCardDetails.put("IS_SSL_ENABLED", SSLHandler.isSSLEnabled());
         smartCardDetails.put("IS_CLUSTERING_ENABLED", FeatureUtil.isFeatureConfigured("LOAD_BALANCING"));
         smartCardDetails.put("SMARTCARD_NEEDS_RESTART", isSmartCardEnabled && SmartCardHandler.getIsRestartRequired());
         JSONObject smartCardList = new JSONObject();
         if (request.getAttribute("forwardTo") != null) {
            smartCardList.put("ROW_COUNT", -1);
         }

         JSONArray configuredSmartCardList = SmartCardHandler.getSmartCardDetails(new JSONObject());
         smartCardDetails.put("SMARTCARD_LIST", configuredSmartCardList);
         smartCardDetails.put("SMARTCARD_LIST_COUNT", configuredSmartCardList.length());
         smartCardDetails.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
         smartCardDetails.put("DOMAIN_LIST", SmartCardHandler.getDomainList());
         smartCardDetails.put("DEFAULT_MAPPING_ATTIBIUTES_IN_CERTIFICATE", "SAN.OtherName");
         smartCardDetails.put("DEFAULT_MAPPING_ATTIBIUTES_IN_AD", "userPrincipalName");
         smartCardDetails.put("MAPPING_ATTIBIUTES_IN_CERTIFICATE", SmartCardHandler.getCertificateMappingAttributes());
         smartCardDetails.put("MAPPING_ATTIBIUTES_IN_AD", SmartCardHandler.getADMappingAttributes());
         smartCardDetails.put("IS_PARENT_PRODUCT", CommonUtil.isParentProduct());
         JSONObject dateFormat = PersonalizeUtil.getDateTimeFormat(request);
         SmartCardHandler.getIntegratedProductsSmartCardConfig(smartCardDetails, dateFormat);
         if (request.getAttribute("forwardTo") != null) {
            request.setAttribute("SMART_CARD_DETAILS", smartCardDetails);
            return null;
         }

         CommonUtil.setResponseJSON(response, smartCardDetails.toString());
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public String getSmartCardTableConfig(HttpServletRequest request, HttpServletResponse response) {
      JSONObject smartCardDetails = new JSONObject();

      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         Long productId = requestDetails.has("PRODUCT_ID") ? requestDetails.getLong("PRODUCT_ID") : null;
         Long prodId = null;
         if (productId != null) {
            prodId = productId;
         } else {
            prodId = CommonUtil.getProductId();
         }

         JSONObject dateFormat = PersonalizeUtil.getDateTimeFormat(request);
         if (CommonUtil.getProductId().equals(prodId)) {
            JSONArray smartCardList = SmartCardHandler.getSmartCardDetails(requestDetails);
            if (CommonUtil.isParentProduct() && dateFormat != null) {
               SmartCardHandler.formatSmartCardList(smartCardList, dateFormat);
            }

            smartCardDetails.put("SMARTCARD_LIST", smartCardList);
            smartCardDetails.put("SMARTCARD_LIST_COUNT", smartCardList.length());
            smartCardDetails.put("IS_RUNNING", true);
         } else {
            smartCardDetails = SmartCardHandler.getSmartCardTableData(prodId, requestDetails);
         }

         if (smartCardDetails.has("SMARTCARD_LIST") && smartCardDetails.getJSONArray("SMARTCARD_LIST").length() > 0) {
            if (dateFormat != null) {
               SmartCardHandler.formatSmartCardList(smartCardDetails.getJSONArray("SMARTCARD_LIST"), dateFormat);
            } else {
               new JSONArray();
            }
         }

         CommonUtil.setResponseJSON(response, smartCardDetails.toString());
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return null;
   }

   public String addSmartCardConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         JSONObject certFileJson = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "CERTIFICATE_PATH")
            : FileUtil.getFileFromRequest(request, "CERTIFICATE_PATH");
         return this.addSmartCardConfig(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), certFileJson);
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   public String addSmartCardConfig(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject certFileJson) throws JSONException {
      JSONObject result = new JSONObject();
      File certFile = null;
      String certFileName = null;
      String licenseFileSHA2Sum = null;
      byte[] licenseFileContents = null;
      ArrayList<String> productList = null;

      try {
         new JSONObject();
         if (requestParams.has("CERTIFICATE_FILE")) {
            licenseFileContents = Base64.decodeBase64(requestParams.optString("CERTIFICATE_FILE").getBytes());
            certFileName = requestParams.optString("CERTIFICATE_NAME", null);
            licenseFileSHA2Sum = CipherUtil.getSHA2Sum(new ByteArrayInputStream(licenseFileContents));
         } else {
            certFile = (File)certFileJson.opt("FILE");
            certFileName = certFileJson.optString("FILE_NAME");
            if (certFile == null) {
               certFile = (File)request.getAttribute("CERTIFICATE_FILE");
               certFileName = (String)request.getAttribute("CERTIFICATE_NAME");
            }

            licenseFileContents = Files.readAllBytes(certFile.toPath());
            licenseFileSHA2Sum = CipherUtil.getSHA2Sum(certFile, true);
         }

         boolean isValidfileExtension = com.manageengine.ads.fw.common.util.FileUtil.validateFileExtension(
            certFileName, "CERTIFICATE_PATH", "certificate", 1000L, new String[]{"crt", "cer"}
         );
         boolean isValidDomainsPresent = true;
         if (isValidfileExtension) {
            String config = requestParams.optString("SMARTCARD_CONFIG", null);
            JSONObject smartCardStatus = new JSONObject(config);
            if (smartCardStatus.has("SMARTCARD_PRODUCT_LIST") && !smartCardStatus.optString("SMARTCARD_PRODUCT_LIST").trim().isEmpty()) {
               productList = new ArrayList<>(Arrays.asList(smartCardStatus.optString("SMARTCARD_PRODUCT_LIST").split(",")));
               smartCardStatus.remove("SMARTCARD_PRODUCT_LIST");
            } else {
               productList = new ArrayList<>();
               productList.add(String.valueOf(CommonUtil.getProductId()));
            }

            if (smartCardStatus.has("LINKED_DOMAINS")) {
               ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
               Object obj = smartCardStatus.get("LINKED_DOMAINS");
               if (obj instanceof JSONArray) {
                  JSONArray linkedDomainArray = (JSONArray)obj;
                  JSONObject linkedDomainIds = new JSONObject();

                  for (String domainName : linkedDomainArray) {
                     if (!allowedDomainsList.contains(domainName)) {
                        isValidDomainsPresent = false;
                        result.put("eSTATUS", "ads.admin.integration_settings.sync_now.api_not_authorized");
                        break;
                     }

                     linkedDomainIds.put(domainName, domainName);
                  }

                  smartCardStatus.put("LINKED_DOMAINS", linkedDomainIds);
               }
            }

            if (isValidDomainsPresent) {
               result = SmartCardHandler.applyCertificates(productList, licenseFileContents, licenseFileSHA2Sum, certFileName, smartCardStatus);
            }
         }
      } catch (Exception var21) {
         logger.log(Level.INFO, "", (Throwable)var21);
         if (!result.has("eSTATUS")) {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
         }
      }

      JSONObject smartCardStatusx = null;
      smartCardStatusx = result;
      if (request.getAttribute("forwardTo") != null) {
         ArrayList<String> keys = new ArrayList<>(Arrays.asList(JSONUtil.getJSONKeys(result)));
         if (keys.contains(CommonUtil.getProductDisplayName())) {
            smartCardStatusx = result.getJSONObject(CommonUtil.getProductDisplayName());
         }

         request.setAttribute("SMART_CARD_DETAILS", smartCardStatusx);
         return null;
      } else {
         CommonUtil.setResponseText(response, result.toString());
         return null;
      }
   }

   public String updateSmartCardConfig(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject result = new JSONObject();
      String message = "ads.admin.logon_settings.smartcard_settings.update_smartcard_failed";

      try {
         JSONObject resquestDetails = JSONUtil.convertRequestToJSON(request);
         JSONObject smartCardDetails = new JSONObject(resquestDetails.getString("UDPATE_SMARTCARD_CONFIG"));
         Long smartCardId = smartCardDetails.optLong("SMARTCARD_ID");
         ArrayList<String> allLinkedDomains = SmartCardHandler.getAllLinkedDomains(smartCardId);
         ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
         allLinkedDomains.removeAll(allowedDomainsList);
         if (smartCardDetails.has("LINKED_DOMAINS")) {
            Object obj = smartCardDetails.get("LINKED_DOMAINS");
            JSONObject linkedDomainIds = new JSONObject();
            Iterator domainsItr = null;
            if (obj instanceof JSONArray) {
               JSONArray linkedDomainArray = (JSONArray)obj;
               domainsItr = linkedDomainArray.iterator();
            } else if (obj instanceof JSONObject) {
               JSONObject linkedDomainsObj = (JSONObject)obj;
               domainsItr = linkedDomainsObj.keys();
            }

            while (domainsItr != null && domainsItr.hasNext()) {
               String domainName = (String)domainsItr.next();
               if (!allowedDomainsList.contains(domainName)) {
                  message = "ads.admin.integration_settings.sync_now.api_not_authorized";
                  throw new Exception("ads.admin.integration_settings.sync_now.api_not_authorized");
               }

               linkedDomainIds.put(domainName, domainName);
            }

            for (String linkedDomain : allLinkedDomains) {
               if (linkedDomainIds.opt(linkedDomain) == null) {
                  linkedDomainIds.put(linkedDomain, linkedDomain);
               }
            }

            smartCardDetails.put("LINKED_DOMAINS", linkedDomainIds);
         }

         JSONObject returnStatus = SmartCardHandler.isConfigAlreadyPresent(smartCardDetails);
         if (returnStatus.has("eSTATUS")) {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.duplicate_entry");
            result.put("duplicateDomains", returnStatus.getString("eSTATUS"));
         } else {
            String certMappingAttr = smartCardDetails.optString("CRETIFICATE_MAPPING_ATTRIBUTE", null);
            String adMappingAttr = smartCardDetails.optString("AD_MAPPING_ATTRIBUTE", null);
            String ocspServerName = smartCardDetails.optString("OCSP_SERVER_NAME", null);
            Integer ocspServerPort = smartCardDetails.has("OCSP_SERVER_PORT") ? smartCardDetails.optInt("OCSP_SERVER_PORT") : null;
            Boolean isEnabled = smartCardDetails.getBoolean("IS_ENABLED");
            JSONObject linkedDomains = smartCardDetails.getJSONObject("LINKED_DOMAINS");
            Long productString = smartCardDetails.has("PRODUCT_ID") ? smartCardDetails.getLong("PRODUCT_ID") : null;
            Long prodId = null;
            if (productString != null) {
               prodId = productString;
            } else {
               prodId = CommonUtil.getProductId();
            }

            if (CommonUtil.getProductId().equals(prodId)) {
               if (SmartCardHandler.updateSmartCardDetails(
                  String.valueOf(smartCardId), certMappingAttr, adMappingAttr, ocspServerName, ocspServerPort, isEnabled, linkedDomains
               )) {
                  result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.update_smartcard_success");
                  SmartCardHandler.addMETrackEntry(prodId, "UPDATE");
               } else {
                  result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.update_smartcard_failed");
               }
            } else {
               result = SmartCardHandler.updateIntegratedProductSmartcard(prodId, smartCardDetails);
               if (result.has("sSTATUS")) {
                  SmartCardHandler.addMETrackEntry(prodId, "UPDATE");
               }
            }
         }
      } catch (Exception var19) {
         logger.log(Level.INFO, "", (Throwable)var19);
         result.put("eSTATUS", message);
      }

      if (request.getAttribute("forwardTo") != null) {
         request.setAttribute("SMART_CARD_DETAILS", result);
         return null;
      } else {
         CommonUtil.setResponseText(response, result.toString());
         return null;
      }
   }

   public String deleteSmartCardConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();

      try {
         JSONObject smartCardDetails = JSONUtil.convertRequestToJSON(request);
         Long smartCardId = smartCardDetails.getLong("SMARTCARD_ID");
         Long productString = smartCardDetails.has("PRODUCT_ID") ? smartCardDetails.getLong("PRODUCT_ID") : null;
         Long prodId = null;
         ArrayList<String> linkedDomainList = SmartCardHandler.getAllLinkedDomains(smartCardId);
         ArrayList<String> allowedDomainsList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
         HashSet<String> allowedDomainsListSet = new HashSet<>(allowedDomainsList);
         boolean isDeleteAll = allowedDomainsListSet.containsAll(linkedDomainList);
         if (productString != null) {
            prodId = productString;
         } else {
            prodId = CommonUtil.getProductId();
         }

         if (CommonUtil.getProductId().equals(prodId)) {
            if (isDeleteAll) {
               SmartCardHandler.deleteSmartCardDetails(smartCardId);
            } else {
               SmartCardHandler.deleteSmartCardDetails(smartCardId, allowedDomainsList);
            }

            result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.delete_smartcard_success");
            result.put("SMARTCARD_ID", smartCardId);
            SmartCardHandler.addMETrackEntry(prodId, "DELETE");
            if (SmartCardHandler.getTotalSmartCardCount() == 0L) {
               SmartCardHandler.enableDisableSmarCard(Boolean.FALSE);
            }
         } else {
            result = SmartCardHandler.deleteIntegratedProductSmartcard(prodId, smartCardId);
            if (result.has("sSTATUS")) {
               SmartCardHandler.addMETrackEntry(prodId, "DELETE");
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
         result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.delete_smartcard_failed");
      }

      if (request.getAttribute("forwardTo") != null) {
         request.setAttribute("SMART_CARD_DETAILS", result);
         return null;
      } else {
         CommonUtil.setResponseText(response, result.toString());
         return null;
      }
   }

   public String enableDisableSmartCardConfig(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         JSONObject smartCardDetails = JSONUtil.convertRequestToJSON(request);
         Long smartCardId = smartCardDetails.getLong("SMARTCARD_ID");
         Boolean isEnabled = smartCardDetails.getBoolean("IS_ENABLED");
         HashSet<String> allowedDomainList = new HashSet<>(ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId()));
         ArrayList<String> linkedDomainList = SmartCardHandler.getAllLinkedDomains(smartCardId);
         if (!allowedDomainList.containsAll(linkedDomainList)) {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.multiple_domain_match.enable_disable_failed");
            CommonUtil.setResponseText(response, result.toString());
            return null;
         }

         Long productString = smartCardDetails.has("PRODUCT_ID") ? smartCardDetails.getLong("PRODUCT_ID") : null;
         Long prodId = null;
         if (productString != null) {
            prodId = productString;
         } else {
            prodId = CommonUtil.getProductId();
         }

         if (CommonUtil.getProductId().equals(prodId)) {
            Boolean isSmartCardConfigEnabledOld = SmartCardHandler.isAnySmartCardConfigEnabled();
            if (SmartCardHandler.enableDisableSmartCardConfig(smartCardId, isEnabled)) {
               Boolean isSmartCardConfigEnabledNew = SmartCardHandler.isAnySmartCardConfigEnabled();
               if (isEnabled) {
                  result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_success");
               } else {
                  result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.disable_success");
               }

               if (isSmartCardConfigEnabledOld != isSmartCardConfigEnabledNew) {
                  SmartCardHandler.enableDisableSmarCard(isEnabled);
                  result.put("SMARTCARD_NEEDS_RESTART", SmartCardHandler.getIsRestartRequired());
               }

               result.put("SMARTCARD_ID", smartCardId);
               result.put("IS_ENABLED", isEnabled);
            } else {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_disable_failed");
            }
         } else {
            result = SmartCardHandler.enableDisableIntegratedProductSmartCard(prodId, smartCardId, isEnabled);
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String enableDisableSmartCard(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject result = new JSONObject();

      try {
         JSONObject smartCardDetails = JSONUtil.convertRequestToJSON(request);
         Boolean isEnabled = smartCardDetails.getBoolean("IS_ENABLED");
         Long productString = smartCardDetails.has("PRODUCT_ID") ? smartCardDetails.getLong("PRODUCT_ID") : null;
         Long prodId = null;
         if (productString != null) {
            prodId = productString;
         } else {
            prodId = CommonUtil.getProductId();
         }

         if (CommonUtil.getProductId().equals(prodId)) {
            if (SmartCardHandler.enableDisableSmarCard(isEnabled)) {
               result.put("SMARTCARD_NEEDS_RESTART", isEnabled && SmartCardHandler.getIsRestartRequired());
               result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_disable_success");
               result.put("IS_ENABLED", isEnabled);
               if (!isEnabled) {
                  SmartCardHandler.enableDisableSmartCardConfig(Boolean.FALSE);
               }
            } else {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_disable_failed");
            }
         } else {
            result = SmartCardHandler.enableIntegratedProductSmartCard(prodId, smartCardDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
         result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.enable_disable_failed");
      }

      if (request.getAttribute("forwardTo") != null) {
         request.setAttribute("SMART_CARD_DETAILS", result);
         return null;
      } else {
         CommonUtil.setResponseText(response, result.toString());
         return null;
      }
   }
}
