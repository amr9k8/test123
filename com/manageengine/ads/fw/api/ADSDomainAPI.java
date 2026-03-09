package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.discovery.ad.ADDiscoveryHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSDomainAPI {
   private static ADSDomainAPIErrorHandler errorHandler = new ADSDomainAPIErrorHandler();
   private static Logger logger = Logger.getLogger(ADSDomainAPI.class.getName());
   private static volatile ADSDomainAPI instance = null;

   public static ADSDomainAPI getInstance() {
      if (instance == null) {
         synchronized (ADSDomainAPI.class) {
            if (instance == null) {
               instance = new ADSDomainAPI();
            }
         }
      }

      return instance;
   }

   public void getDomains(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseJSONObject = new JSONObject();

      try {
         JSONArray allDomainDetails = ADSDomainHandler.getAllDomainDetails();

         for (int i = 0; i < allDomainDetails.length(); i++) {
            JSONObject domainDetails = allDomainDetails.getJSONObject(i);
            domainDetails.remove("DOMAIN_ID");
            domainDetails.remove("CREDENTIAL_ID");
            domainDetails.remove("ADMIN_STATUS");
            domainDetails.remove("PASSWORD");
            JSONArray dcList = new JSONArray(domainDetails.get("DC_LIST").toString());
            domainDetails.put("DC_LIST", dcList);
            allDomainDetails.put(i, domainDetails);
         }

         responseJSONObject.put("DOMAINS", allDomainDetails);
         responseJSONObject.put("STATUS", "SUCCESS");
      } catch (Exception var8) {
         logger.log(Level.INFO, "Unable to get domain details. ", (Throwable)var8);
         responseJSONObject.put("STATUS", "FAILURE");
         responseJSONObject.put("ERROR_MSG", "FAILURE_IN_SERVER");
      }

      CommonUtil.setResponseJSON(response, responseJSONObject.toString());
   }

   public void updateDomainCredential(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String domains = request.getParameter("DOMAINS");
      if (domains != null && !domains.isEmpty()) {
         JSONArray domainsList;
         try {
            domainsList = new JSONArray(domains);
         } catch (JSONException var6) {
            logger.log(Level.INFO, "Unable to parse domain details. ", (Throwable)var6);
            CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse("CE001").toString());
            return;
         }

         CommonUtil.setResponseJSON(response, updateDomainDetails(domainsList).toString());
      } else {
         CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse("CE001").toString());
      }
   }

   private static JSONObject updateDomainDetails(JSONArray domainsList) throws Exception {
      JSONObject domainUpdateStatus = new JSONObject();
      JSONObject responseObject = new JSONObject();
      boolean isUpdated = false;

      try {
         for (int i = 0; i < domainsList.length(); i++) {
            JSONObject eachDomain = (JSONObject)domainsList.get(i);

            String domainName;
            try {
               domainName = eachDomain.optString("DOMAIN_NAME", "");
               if (domainName.isEmpty()) {
                  throw new Exception("INVALID_DOMAIN");
               }
            } catch (Exception var18) {
               String errorResponse = errorHandler.getErrorResponse(var18.getMessage()).toString();
               domainUpdateStatus.put("--", errorResponse);
               continue;
            }

            try {
               String username = eachDomain.optString("USER_NAME", "");
               String password = eachDomain.optString("USER_PASSWORD", "");
               if (username.isEmpty() && !password.isEmpty() || !username.isEmpty() && password.isEmpty()) {
                  throw new Exception("INVALID_OR_INSUFFICIENT_CREDENTIAL");
               }
            } catch (Exception var19) {
               String errorResponse = errorHandler.getErrorResponse(var19.getMessage()).toString();
               domainUpdateStatus.put(domainName, errorResponse);
               continue;
            }

            try {
               JSONObject domainDetails = ADSDomainHandler.getDomainDetails(domainName);
               if (!domainDetails.has("DOMAIN_NAME")) {
                  String errorResponse = errorHandler.getErrorResponse("DOMAIN_NOT_AVAILABLE").toString();
                  domainUpdateStatus.put(domainName, errorResponse);
               } else {
                  domainDetails.put("PASSWORD", eachDomain.optString("USER_PASSWORD", null));
                  domainDetails.put("USER_NAME", eachDomain.optString("USER_NAME", null));
                  domainDetails.put("USER_DISTINGUISHED_NAME", eachDomain.optString("USER_NAME", null));
                  domainDetails.put("IS_AUTHENTICATION_REQUIRED", "true");
                  Properties eachDomainProps = JSONUtil.getProperties(domainDetails);
                  eachDomainProps.put("DOMAIN_CONTROLLER_LIST", domainDetails.get("DC_LIST"));
                  boolean success = ADDiscoveryHandler.updateDomain(eachDomainProps);
                  if (success) {
                     isUpdated = true;
                     domainUpdateStatus.put(domainName, "{\"DOMAIN_STATUS\":\"SUCCESS\"}");
                  } else {
                     String errorResponse = errorHandler.getErrorResponse("FAILURE_IN_SERVER").toString();
                     domainUpdateStatus.put(domainName, errorResponse);
                  }
               }
            } catch (Exception var17) {
               logger.log(Level.INFO, " ", (Throwable)var17);
               if (var17.getMessage().equalsIgnoreCase("ads.domain_confg.native.failure.username/password.wrong")
                  || var17.getMessage().equalsIgnoreCase("ads.domain_confg.native.failure.check_domaincontrollers_authentication")) {
                  String errorResponse = errorHandler.getErrorResponse("INVALID_OR_INSUFFICIENT_CREDENTIAL").toString();
                  domainUpdateStatus.put(domainName, errorResponse);
               }
            }
         }

         if (isUpdated) {
            Thread dbSyncThread = new Thread() {
               @Override
               public void run() {
                  try {
                     String moduleName = "DomainConfiguration";
                     DBSyncModulesContainer.publishExistingData(moduleName);
                     DBSynchronizer.syncWithSubscribers();
                  } catch (Exception var2) {
                     ADSDomainAPI.logger.log(Level.INFO, "Unable to perform DBSync ", (Throwable)var2);
                  }
               }
            };
            dbSyncThread.start();
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, "Unable to update domain details. ", (Throwable)var20);
      } finally {
         if (domainUpdateStatus.length() > 0) {
            responseObject.put("STATUS", "SUCCESS");
            responseObject.put("DOMAINS", domainUpdateStatus);
         } else {
            responseObject.put("STATUS", "FAILURE");
            responseObject.put("ERROR_MSG", "FAILURE_IN_SERVER");
         }
      }

      return responseObject;
   }
}
