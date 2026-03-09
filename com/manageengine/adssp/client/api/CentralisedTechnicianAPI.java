package com.manageengine.adssp.client.api;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CentralisedTechnicianAPI {
   private static volatile CentralisedTechnicianAPI instance = null;
   public static final Logger LOGGER = Logger.getLogger(CentralisedTechnicianAPI.class.getName());
   private HashMap domainNameMap = new HashMap();

   public static CentralisedTechnicianAPI getInstance() {
      if (instance == null) {
         synchronized (CentralisedTechnicianAPI.class) {
            if (instance == null) {
               instance = new CentralisedTechnicianAPI();
            }
         }
      }

      return instance;
   }

   public void createTechnician(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject responseJSON = new JSONObject();

      try {
         this.isUserAuthorized(request);
         JSONObject requestJSON = this.getTechnicianInputParams(request);
         boolean isUserCountExceeded = false;

         try {
            isUserCountExceeded = LicenseUtil.isUserCountExceeded();
         } catch (Exception var22) {
            LOGGER.log(Level.INFO, " " + var22);
            isUserCountExceeded = true;
         }

         if (requestJSON.get("roleId") == null) {
            responseJSON.put("STATUS", "FAILURE");
         } else if (isUserCountExceeded) {
            responseJSON.put("ERROR_CODE", "HDT006");
            responseJSON.put("STATUS", "FAILURE");
         } else {
            JSONArray statusData = new JSONArray();
            JSONArray userDataArray = new JSONArray(request.getParameter("userDetails"));

            for (int i = 0; i < userDataArray.length(); i++) {
               JSONObject userData = userDataArray.getJSONObject(i);
               String domainName = DomainHandler.getMatchingDomainName(userData.optString("domainName"));
               JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
               if (!domainDetails.has("DOMAIN_NAME") && !domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION")) {
                  JSONObject statusJSON = new JSONObject();
                  statusJSON.put("message", "Domain not available");
                  responseJSON.put("STATUS", "FAILURE");
                  responseJSON.put("ERROR_CODE", "HDT005");
                  this.setResponseErrorMessage("", userData.optString("domainName"), statusData, statusJSON, responseJSON);
               } else {
                  JSONArray userList = userData.getJSONArray("userList");
                  String[] userArray = JSONUtil.getStringArray(userList);
                  JSONArray userDN = new JSONArray();

                  for (String userName : userArray) {
                     if (domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION")) {
                        try {
                           String password = requestJSON.optString("password");
                           if (this.validateTechnicianPassword(userName, password, request, responseJSON)) {
                              TechnicianHandler.createADSSPTechnician(userName, password, requestJSON.optLong("roleId"));
                           }
                        } catch (Exception var21) {
                           JSONObject statusJSON = new JSONObject();
                           statusJSON.put("message", var21.getMessage());
                           responseJSON.put("STATUS", "FAILURE");
                           this.setResponseErrorMessage(userName, userData.optString("domainName"), statusData, statusJSON, responseJSON);
                        }
                     } else {
                        String objectGUID = UserUtil.getReqUserAttribute(userName, domainName, "OBJECT_GUID");
                        if (!PolicyHandler.isUserRestricted(objectGUID)) {
                           userDN.put(UserUtil.getUserDNFrmDB(domainName, userName));
                        } else {
                           JSONObject statusJSON = new JSONObject();
                           statusJSON.put("message", "adssp.reports.audit_report.user_attempts.error.user_restricted");
                           responseJSON.put("STATUS", "FAILURE");
                           this.setResponseErrorMessage(userName, userData.optString("domainName"), statusData, statusJSON, responseJSON, request);
                        }
                     }
                  }

                  if (!domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION") && !userDN.isEmpty()) {
                     try {
                        TechnicianHandler.addDomainTechnician(domainName, userDN, new JSONArray(), requestJSON.optLong("roleId"));
                     } catch (Exception var23) {
                        JSONObject statusJSON = new JSONObject();
                        if (var23 instanceof NativeException) {
                           String exceptionMsg = ((NativeException)var23).getExceptionMsg();
                           statusJSON.put("message", SelfServiceUtil.getCustomizedError(exceptionMsg));
                        } else {
                           statusJSON.put("message", var23.getMessage());
                        }

                        responseJSON.put("STATUS", "FAILURE");
                        this.setResponseErrorMessage(userDN.toString(), userData.optString("domainName"), statusData, statusJSON, responseJSON);
                     }
                  }
               }
            }
         }

         if (!responseJSON.has("STATUS")) {
            responseJSON.put("STATUS", "SUCCESS");
         }
      } catch (Exception var24) {
         responseJSON.put("STATUS", "FAILURE");
         responseJSON.put("ERROR_CODE", "HDTOO2".equals(var24.getMessage()) ? "HDTOO2" : "HDT003");
         LOGGER.log(Level.INFO, "Exception in create Technician", (Throwable)var24);
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
   }

   public void deleteTechnician(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject responseJSON = new JSONObject();

      try {
         this.isUserAuthorized(request);
         JSONArray statusData = new JSONArray();
         Iterator iterator = this.getUsersDataObject(request).getRows("AaaLogin");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long loginId = (Long)row.get("LOGIN_ID");
            String userName = (String)row.get("NAME");
            String domainName = (String)row.get("DOMAINNAME");
            if (1L == loginId) {
               JSONObject statusJSON = new JSONObject();
               statusJSON.put("message", "Cannot delete default admin");
               responseJSON.put("STATUS", "FAILURE");
               this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
            } else {
               TechnicianHandler.changeTechnicianSchedulerProps(loginId);
               if (!ADSSPUserHandler.deleteADSSPUser(loginId)) {
                  JSONObject statusJSON = new JSONObject();
                  statusJSON.put("message", "Unable to delete user");
                  responseJSON.put("STATUS", "FAILURE");
                  this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
               }
            }
         }

         if (!responseJSON.has("STATUS")) {
            responseJSON.put("STATUS", "SUCCESS");
         }
      } catch (Exception var11) {
         responseJSON = new JSONObject();
         responseJSON.put("STATUS", "FAILURE");
         responseJSON.put("ERROR_CODE", "HDTOO2".equals(var11.getMessage()) ? "HDTOO2" : "HDT003");
         LOGGER.log(Level.INFO, "Exception in delete Technician", (Throwable)var11);
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
   }

   public void enableDisableTechnician(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject responseJSON = new JSONObject();

      try {
         this.isUserAuthorized(request);
         JSONObject requestJSON = new JSONObject();
         JSONArray statusData = new JSONArray();
         String action = request.getParameter("action");
         Iterator iterator = this.getUsersDataObject(request).getRows("AaaLogin");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long userId = (Long)row.get("USER_ID");
            String userName = (String)row.get("NAME");
            String domainName = (String)row.get("DOMAINNAME");
            requestJSON.put("userId", userId);
            if (1L == userId) {
               JSONObject statusJSON = new JSONObject();
               statusJSON.put("message", "Cannot modify default admin");
               responseJSON.put("STATUS", "FAILURE");
               this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
            } else {
               String status = "ACTIVE";
               if (action.equalsIgnoreCase("disable")) {
                  status = "DISABLED";
               }

               try {
                  String tableName = "AaaUserStatus";
                  Criteria crit = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
                  DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
                  if (dObj.size(tableName) > 0) {
                     Row userStatusRow = dObj.getFirstRow(tableName);
                     userStatusRow.set("STATUS", status);
                     dObj.updateRow(userStatusRow);
                     CommonUtil.getPersistence(new boolean[0]).update(dObj);
                     if (status.equals("DISABLED")) {
                        try {
                           AuthUtil.closeAllSessions(userId);
                        } catch (Exception var18) {
                           LOGGER.log(Level.FINE, " " + var18);
                        }
                     }
                  }
               } catch (Exception var19) {
                  JSONObject statusJSON = new JSONObject();
                  String message = "Problem while enabling/disabling the Technician. Error is " + var19.getMessage();
                  statusJSON.put("message", message);
                  responseJSON.put("STATUS", "FAILURE");
                  this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
                  LOGGER.log(Level.INFO, message);
               }
            }
         }

         if (!responseJSON.has("STATUS")) {
            responseJSON.put("STATUS", "SUCCESS");
         }
      } catch (Exception var20) {
         responseJSON = new JSONObject();
         responseJSON.put("STATUS", "FAILURE");
         responseJSON.put("ERROR_CODE", "HDTOO2".equals(var20.getMessage()) ? "HDTOO2" : "HDT003");
         LOGGER.log(Level.INFO, "Exception in delete Technician", (Throwable)var20);
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
   }

   public void modifyTechnician(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject responseJSON = new JSONObject();
      JSONArray statusData = new JSONArray();

      try {
         this.isUserAuthorized(request);
         JSONObject requestJSON = this.getTechnicianInputParams(request);
         if (requestJSON.get("roleId") != null) {
            Iterator iterator = this.getUsersDataObject(request).getRows("AaaLogin");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long userId = (Long)row.get("USER_ID");
               String userName = (String)row.get("NAME");
               String domainName = (String)row.get("DOMAINNAME");
               String errorMessage = null;
               if (1L == userId) {
                  JSONObject statusJSON = new JSONObject();
                  statusJSON.put("message", "Cannot modify default admin");
                  responseJSON.put("STATUS", "FAILURE");
                  this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
               } else {
                  if (!TechnicianHandler.changeRoleID(userId, requestJSON.optLong("roleId"), new String())) {
                     errorMessage = "Role change failed";
                  } else {
                     try {
                        AuthUtil.closeAllSessions(userId);
                     } catch (Exception var15) {
                        LOGGER.log(Level.FINE, " " + var15);
                     }
                  }

                  if (requestJSON.has("password") && !requestJSON.optString("password").isEmpty() && "ADSelfService Plus Authentication".equals(domainName)) {
                     try {
                        String password = requestJSON.optString("password");
                        if (this.validateTechnicianPassword(userName, password, request, responseJSON)) {
                           String serviceName = ADSMPersUtil.getServiceName(userName);
                           AuthUtil.changePasswordForUser(userName, serviceName, null, password, "ADSelfService Plus Authentication");
                        }
                     } catch (Exception var14) {
                        LOGGER.log(Level.SEVERE, "Exception while resetting password", (Throwable)var14);
                        errorMessage = var14.getMessage();
                     }
                  }

                  if (errorMessage != null && !responseJSON.has("ERROR_CODE")) {
                     responseJSON.put("STATUS", "FAILURE");
                     JSONObject statusJSON = new JSONObject();
                     statusJSON.put("message", errorMessage);
                     statusData.put(statusJSON);
                     this.setResponseErrorMessage(userName, domainName, statusData, statusJSON, responseJSON);
                  } else if (!responseJSON.has("ERROR_CODE")) {
                     responseJSON.put("STATUS", "SUCCESS");
                  }
               }
            }
         } else {
            responseJSON.put("STATUS", "FAILURE");
         }
      } catch (Exception var16) {
         responseJSON.put("STATUS", "FAILURE");
         responseJSON.put("ERROR_CODE", "HDTOO2".equals(var16.getMessage()) ? "HDTOO2" : "HDT003");
         LOGGER.log(Level.INFO, "Exception in create Technician", (Throwable)var16);
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
   }

   private JSONObject getTechnicianInputParams(HttpServletRequest request) throws Exception {
      JSONObject reqJsonObject = new JSONObject();
      JSONArray rolesArray = new JSONArray(request.getParameter("roles"));
      if (rolesArray.length() > 1) {
         throw new Exception("Multi Role Not supported");
      } else {
         String password = request.getParameter("PASSWORD");
         if (password != null && !password.equalsIgnoreCase("")) {
            reqJsonObject.put("password", password);
         }

         Long roleId = ADSSPRoleHandler.getRoleIdForRole(rolesArray.getString(0));
         reqJsonObject.put("roleName", rolesArray.getString(0));
         reqJsonObject.put("roleId", roleId);
         return reqJsonObject;
      }
   }

   private boolean validateTechnicianPassword(String userName, String password, HttpServletRequest request, JSONObject responseJSON) throws Exception {
      JSONObject pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", PolicyHandler.getTechnicianPolicyID(), userName);
      boolean isValidPassword = pwdCheckResult.optBoolean("pwdCheckResult");
      if (!isValidPassword) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         responseJSON.put("STATUS", "FAILURE");
         responseJSON.put("ERROR_CODE", "HDT007");
         responseJSON.put("MESSAGE", rb.getString(pwdCheckResult.optString("statusMsg")));
      }

      return isValidPassword;
   }

   private void setResponseErrorMessage(
      String userName, String domainName, JSONArray statusData, JSONObject status, JSONObject responseJSON, HttpServletRequest... request
   ) throws JSONException {
      JSONArray statusArray = new JSONArray();
      domainName = this.domainNameMap.containsKey(domainName) ? (String)this.domainNameMap.get(domainName) : domainName;
      if (domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
         domainName = "PRODUCT_AUTHENTICATION";
      }

      JSONObject domainJSON = JSONUtil.getJSONObject(statusData, "domainName", domainName);
      if (domainJSON == null) {
         domainJSON = new JSONObject();
         domainJSON.put("domainName", domainName);
         domainJSON.put("MESSAGE", statusArray);
         statusData.put(domainJSON);
      } else {
         statusArray = domainJSON.optJSONArray("MESSAGE");
      }

      JSONObject statusJSON = new JSONObject();
      responseJSON.put("STATUS", "FAILURE");
      String message = status.optString("message", "");
      statusJSON.put("MESSAGE", message);
      if (message.contains("adssp.configuration.technician.user_account_exist")) {
         statusJSON.put("ERROR_CODE", "HDT001");
      } else if (message.equals("adssp.reports.audit_report.user_attempts.error.user_restricted")) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request[0]);
         statusJSON.put("ERROR_CODE", "HDT007");
         statusJSON.put("MESSAGE", rb.getString("adssp.reports.audit_report.user_attempts.error.user_restricted"));
      }

      statusJSON.put("userName", userName);
      statusArray.put(statusJSON);
      responseJSON.put("MESSAGE", statusData);
   }

   private DataObject getUsersDataObject(HttpServletRequest request) throws Exception {
      JSONArray userDetails = new JSONArray(request.getParameter("userDetails"));
      Criteria criteria = null;

      for (int i = 0; i < userDetails.length(); i++) {
         JSONObject domainJSON = userDetails.getJSONObject(i);
         String domainName = DomainHandler.getMatchingDomainName(domainJSON.optString("domainName"));
         if (domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION")) {
            domainName = "ADSelfService Plus Authentication";
         }

         this.domainNameMap.put(domainName, domainJSON.optString("domainName"));
         JSONArray userList = domainJSON.optJSONArray("userList");
         String[] userArray = new String[userList.length()];

         for (int j = 0; j < userArray.length; j++) {
            userArray[j] = userList.optString(j);
         }

         Criteria userCriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userArray, 8);
         userCriteria = userCriteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         if (criteria == null) {
            criteria = userCriteria;
         } else {
            criteria = criteria.or(userCriteria);
         }
      }

      return CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", criteria);
   }

   private void isUserAuthorized(HttpServletRequest request) throws Exception {
      String loggedInUserName = request.getParameter("userName");
      String loggedInDomainName = request.getParameter("domainName");
      String isProductUser = request.getParameter("isProductUser");
      if ("true".equalsIgnoreCase(isProductUser)) {
         loggedInDomainName = "ADSelfService Plus Authentication";
      } else {
         loggedInDomainName = DomainHandler.getMatchingDomainName(loggedInDomainName);
      }

      Long loginId = ADSSPUserHandler.getLoginId(loggedInUserName, loggedInDomainName);
      if (loginId == null || !ADSSPRoleHandler.isAdminUser(loginId)) {
         throw new Exception("HDTOO2");
      }
   }
}
