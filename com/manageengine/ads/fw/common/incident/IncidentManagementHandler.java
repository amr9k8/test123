package com.manageengine.ads.fw.common.incident;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.constants.IncidentConstants;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentManagementHandler implements IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(IncidentManagementHandler.class.getName());

   public static ResponseBuilder getAllToolsList(ResponseBuilder responseBuilder) {
      try {
         JSONArray onPremToolsList = new JSONArray();
         JSONArray onDemandToolsList = new JSONArray();
         JSONObject tempObject = new JSONObject();
         JSONArray response = new JSONArray();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIncidentManagementCenter"));
         query.addSelectColumn(Column.getColumn("ADSIncidentManagementCenter", "*"));
         DataObject obj = CommonUtil.getCachedPersistence().get(query);
         Iterator<?> itr = null;
         if (obj != null && !obj.isEmpty()) {
            itr = obj.getRows("ADSIncidentManagementCenter");

            while (itr.hasNext()) {
               JSONObject temp = new JSONObject();
               Row r = (Row)itr.next();
               temp.put("TOOL_NAME", (String)r.get("TOOL_NAME"));
               temp.put("TOOL_DISPLAY_NAME", (String)r.get("TOOL_DISPLAY_KEY"));
               if ((Boolean)r.get("IS_ONDEMAND")) {
                  onDemandToolsList.put(temp);
               } else {
                  onPremToolsList.put(temp);
               }
            }

            if (onDemandToolsList.length() > 0) {
               tempObject.put("TITLE", "ember_cloud");
               tempObject.put("KEY", "CLOUD");
               tempObject.put("TOOL_LIST", onDemandToolsList);
               response.put(tempObject);
            }

            tempObject = new JSONObject();
            if (onPremToolsList.length() > 0) {
               tempObject.put("TITLE", "ember_onpremise");
               tempObject.put("KEY", "ONPREMISE");
               tempObject.put("TOOL_LIST", onPremToolsList);
               response.put(tempObject);
            }
         }

         if (response.length() <= 0) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            return responseBuilder;
         }

         responseBuilder.addKeyPair("INCIDENT_TOOL_LIST", response);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (Exception var10) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.getAllToolsList method : ", (Throwable)var10);
      }

      return responseBuilder;
   }

   public static ResponseBuilder getConfigDetails(String toolName, ResponseBuilder responseBuilder) {
      new JSONObject();

      try {
         DataObject obj = CommonUtil.getCachedPersistence()
            .get("ADSIncidentManagementCenter", new Criteria(Column.getColumn("ADSIncidentManagementCenter", "TOOL_NAME"), toolName, 0));
         if (obj == null || obj.isEmpty()) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            return responseBuilder;
         }

         Row r = obj.getFirstRow("ADSIncidentManagementCenter");
         Class<?> implClass = new WhitelistedReflectionHandler()
            .forName(null, IncidentConstants.IncidentSecurityConstants.ALLOWED_IMPL_CLASS, (String)r.get("IMPL_CLASS"));
         Object instanceObject = implClass.newInstance();
         Method method = instanceObject.getClass().getDeclaredMethod("getConfigDetails");
         JSONObject returnJson = (JSONObject)method.invoke(instanceObject);
         if (returnJson.length() > 0) {
            responseBuilder.addKeyPair("TOOL_CONFIGURATION", returnJson);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }
      } catch (Exception var8) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.getConfigDetails method : ", (Throwable)var8);
      }

      return responseBuilder;
   }

   public static ResponseBuilder saveConfigurations(HttpServletRequest request, ADSResourceBundle rb, ResponseBuilder responseBuilder) {
      new JSONObject();

      try {
         String toolName = request.getParameter("SELECTED_TOOL");
         JSONObject requestJson = new JSONObject(IncidentManagementUtil.unescapeHTML(request.getParameter("REQUEST")));
         String clientSecretId = requestJson.optString("CLIENT_SECRET_ID", (String)null);
         if (IncidentManagementUtil.isRequestEncrypted()) {
            requestJson.put("PASSWORD", StringUtil.decryptString(requestJson.optString("PASSWORD", null)));
            requestJson.put("APIKEY", StringUtil.decryptString(requestJson.optString("APIKEY", null)));
            requestJson.put("CLIENT_SECRET_ID", StringUtil.decryptString(clientSecretId));
         }

         if (clientSecretId != null) {
            IncidentManagementOperationInterface handler = IncidentManagementUtil.getIncidentManagementOperationObj();
            if (handler != null) {
               JSONObject customIncidentData = handler.getCommonIncidentData(request, rb);
               requestJson.put("REDIRECT_URI", customIncidentData.optString("redirectURI", (String)null));
            }
         }

         DataObject obj = CommonUtil.getCachedPersistence()
            .get("ADSIncidentManagementCenter", new Criteria(Column.getColumn("ADSIncidentManagementCenter", "TOOL_NAME"), toolName, 0));
         if (obj == null || obj.isEmpty()) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            return responseBuilder;
         }

         Row r = obj.getFirstRow("ADSIncidentManagementCenter");
         Class<?> implClass = new WhitelistedReflectionHandler()
            .forName(null, IncidentConstants.IncidentSecurityConstants.ALLOWED_IMPL_CLASS, (String)r.get("IMPL_CLASS"));
         String toolDisplayKey = (String)r.get("TOOL_DISPLAY_KEY");
         Object instanceObject = implClass.newInstance();
         Method method = instanceObject.getClass().getDeclaredMethod("saveConfiguration", JSONObject.class, ADSResourceBundle.class);
         JSONObject returnJson = (JSONObject)method.invoke(instanceObject, requestJson, rb);
         String status = returnJson.optString("STATUS", null);
         String message = returnJson.optString("MESSAGE", null);
         String listenerClassName = CommonUtil.getProductParamValue("INCIDENT_MANAGEMENT_LISTENER_IMPL");
         responseBuilder.addKeyPair("STATUS", status);
         responseBuilder.addKeyPair("MESSAGE", message);
         IncidentManagementListener listener = (IncidentManagementListener)(listenerClassName != null
            ? (IncidentManagementListener)Class.forName(listenerClassName).newInstance()
            : new IncidentManagementListenerImpl());
         String toolDisplayName = rb.getString(toolDisplayKey);
         listener.onSave(request, toolDisplayName, "SUCCESS".equals(status));
         if (returnJson.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } catch (Exception var18) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.saveConfigurations method : ", (Throwable)var18);
      }

      return responseBuilder;
   }

   public static ResponseBuilder testConnection(String toolName, ADSResourceBundle rb, ResponseBuilder responseBuilder) {
      try {
         DataObject obj = CommonUtil.getCachedPersistence()
            .get("ADSIncidentManagementCenter", new Criteria(Column.getColumn("ADSIncidentManagementCenter", "TOOL_NAME"), toolName, 0));
         if (obj == null || obj.isEmpty()) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            return responseBuilder;
         }

         Row r = obj.getFirstRow("ADSIncidentManagementCenter");
         Class<?> implClass = new WhitelistedReflectionHandler()
            .forName(null, IncidentConstants.IncidentSecurityConstants.ALLOWED_IMPL_CLASS, (String)r.get("IMPL_CLASS"));
         Object instanceObject = implClass.newInstance();
         Method method = instanceObject.getClass().getDeclaredMethod("testConnection", ADSResourceBundle.class);
         boolean status = (Boolean)method.invoke(instanceObject, rb);
         responseBuilder.addKeyPair("STATUS", status);
         if (status) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } catch (Exception var9) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.testConnection method : ", (Throwable)var9);
      }

      return responseBuilder;
   }

   public static ResponseBuilder testAuthentication(HttpServletRequest request, ResponseBuilder responseBuilder) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String toolName = request.getParameter("SELECTED_TOOL");
         JSONObject requestJson = new JSONObject(IncidentManagementUtil.unescapeHTML(request.getParameter("REQUEST")));
         if (IncidentManagementUtil.isRequestEncrypted()) {
            requestJson.put("PASSWORD", StringUtil.decryptString(requestJson.optString("PASSWORD", null)));
            requestJson.put("APIKEY", StringUtil.decryptString(requestJson.optString("APIKEY", null)));
            requestJson.put("CLIENT_SECRET_ID", StringUtil.decryptString(requestJson.optString("CLIENT_SECRET_ID", null)));
         }

         IncidentManagementOperationInterface handler = IncidentManagementUtil.getIncidentManagementOperationObj();
         if (handler != null) {
            JSONObject customIncidentData = handler.getCommonIncidentData(request, rb);
            requestJson.put("REDIRECT_URI", customIncidentData.optString("redirectURI", (String)null));
         }

         DataObject obj = CommonUtil.getCachedPersistence()
            .get("ADSIncidentManagementCenter", new Criteria(Column.getColumn("ADSIncidentManagementCenter", "TOOL_NAME"), toolName, 0));
         if (obj == null || obj.isEmpty()) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            return responseBuilder;
         }

         Row r = obj.getFirstRow("ADSIncidentManagementCenter");
         Class<?> implClass = new WhitelistedReflectionHandler()
            .forName(null, IncidentConstants.IncidentSecurityConstants.ALLOWED_IMPL_CLASS, (String)r.get("IMPL_CLASS"));
         Object instanceObject = implClass.newInstance();
         Method method = instanceObject.getClass().getDeclaredMethod("testAuthentication", JSONObject.class);
         boolean status = (Boolean)method.invoke(instanceObject, requestJson);
         if (status) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(9L));
         }

         responseBuilder.addKeyPair("STATUS", status);
      } catch (Exception var12) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.testAuthentication method : ", (Throwable)var12);
      }

      return responseBuilder;
   }

   public static ResponseBuilder getTicketDetails(JSONObject requestBody) {
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject returnJson = IncidentManagementUtil.getTicketDetails(requestBody);
         responseBuilder.addKeyPair("STATUS", returnJson.optString("STATUS", null));
         responseBuilder.setResponse(returnJson);
         if (IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS == returnJson.opt("STATUS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            int returnStatusCode = new JSONObject(new JSONObject(returnJson.getString("integration_data")).getString("error")).optInt("status_code");
            if (returnStatusCode == 7425) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
            } else if (returnStatusCode == 404) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(5000));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
            }
         }
      } catch (Exception var4) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementHandler.getTicketDetails method : ", (Throwable)var4);
      }

      return responseBuilder;
   }
}
