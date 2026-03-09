package com.manageengine.ads.fw.common.technicianaudit.filter;

import com.manageengine.ads.fw.common.api.rest.ADSRestConstants;
import com.manageengine.ads.fw.common.api.rest.RestUtil;
import com.manageengine.ads.fw.common.technicianaudit.TechnicianAuditHandler;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.text.CaseUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RequestParserUtils {
   public static final String CHAR_DOT = ".";
   public static final String CHAR_COMMA = ",";
   public static final String CHAR_ASTERISK = "*";
   public static final String CHAR_SPACE = " ";
   public static final String CHAR_UNDERSCORE = "_";
   public static final String CHAR_COLON = ":";
   public static final String REGEX_DOT = "[.]";
   public static final String MESSAGE_SUFFIX = "_MESSAGE";
   public static final String STRING_CURRENT_REQUEST = "currentRequest";
   public static final String STRING_RESPONSE = "response";
   public static final String FROM_REQ_ATTRIBUTE = "fromReqAttr:";
   private static final Logger LOGGER = Logger.getLogger(RequestParserUtils.class.getName());

   public static JSONObject getAuditOperation(HttpServletRequest request) {
      try {
         String uri = request.getRequestURI();
         uri = uri.replaceFirst(request.getContextPath(), "");
         JSONArray operationsForURI = TechnicianAuditHandler.getOperationsForURI(uri);
         if (operationsForURI != null && operationsForURI.length() > 0) {
            String operationKey = operationsForURI.getJSONObject(0).getString("OPERATION_PARAM_KEY");
            String operationValue;
            if (uri.startsWith("/api/v")) {
               operationValue = request.getMethod();
            } else {
               operationValue = parseOperationValueString(operationKey, request);
            }

            if (operationValue != null) {
               for (int i = 0; i < operationsForURI.length(); i++) {
                  JSONObject auditJSON = operationsForURI.getJSONObject(i);
                  if (auditJSON.getString("OPERATION_PARAM_VALUE").equalsIgnoreCase(operationValue)) {
                     return auditJSON;
                  }
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred in getAuditOperation()", (Throwable)var7);
      }

      return null;
   }

   public static JSONObject getAdditionalParams(JSONObject auditJSON, HttpServletRequest request) {
      JSONObject additionalParams = new JSONObject();

      try {
         if (auditJSON.has("PARAMS")) {
            Object param = auditJSON.opt("PARAMS");
            Object additionalParamsInstance = null;
            if (param instanceof JSONObject) {
               JSONObject paramObj = (JSONObject)param;
               loadAdditionalParam(additionalParams, paramObj, request, null);
            } else if (param instanceof JSONArray) {
               JSONArray paramArray = (JSONArray)param;

               for (int i = 0; i < paramArray.length(); i++) {
                  additionalParamsInstance = loadAdditionalParam(additionalParams, paramArray.getJSONObject(i), request, additionalParamsInstance);
               }
            }
         }
      } catch (JSONException var7) {
         LOGGER.log(Level.SEVERE, "Error occurred in getAdditionalParams()", (Throwable)var7);
      }

      return additionalParams;
   }

   public static Object loadAdditionalParam(JSONObject additionalParams, JSONObject paramObj, HttpServletRequest request, Object additionalParamsInstance) throws JSONException {
      String paramName = paramObj.optString("PARAM_NAME");
      Object paramValue = null;
      if (paramObj.has("REQUEST_PARAM_NAMES")) {
         String requestParamNames = paramObj.getString("REQUEST_PARAM_NAMES");
         if (requestParamNames.contains(",")) {
            JSONObject paramValueJSON = new JSONObject();
            String[] valueKeys = requestParamNames.split(",");

            for (String key : valueKeys) {
               paramValueJSON.put(formatKey(key), parseOperationValue(key, request));
            }

            paramValue = paramValueJSON.toString();
         } else {
            paramValue = parseOperationValue(requestParamNames, request);
         }
      } else if (paramObj.has("METHOD")) {
         String method = paramObj.getString("METHOD");
         String className = method.substring(0, method.lastIndexOf("."));
         String methodName = method.substring(method.lastIndexOf(".") + 1);
         Object methodArgValue = null;
         if (paramObj.has("METHOD_ARGS")) {
            String methodArgsString = paramObj.getString("METHOD_ARGS");
            if (!methodArgsString.contains(",")) {
               if (methodArgsString.equals("currentRequest")) {
                  methodArgValue = request;
               } else {
                  methodArgValue = parseOperationValue(methodArgsString, request);
               }
            } else {
               String[] methodArgs = methodArgsString.split(",");
               JSONObject methodArgsJSON = new JSONObject();

               for (int i = 0; i < methodArgs.length; i++) {
                  String methodArg = methodArgs[i];
                  if (methodArg.contains(".")) {
                     String[] keys = methodArg.split("[.]");
                     methodArgsJSON.put(keys[keys.length - 1], parseOperationValue(methodArg, request));
                  } else {
                     methodArgsJSON.put(methodArg, request.getParameter(methodArg));
                  }
               }

               methodArgValue = methodArgsJSON;
            }
         }

         try {
            if (paramObj.optBoolean("IS_INSTANCE_METHOD")) {
               Class<?> additionalParamsClass = new WhitelistedReflectionHandler()
                  .forName(className, "", "com.manageengine.ads.fw.common.technicianaudit.adapter.InstanceAuditParamValueHandlerInterface");
               if (additionalParamsInstance == null) {
                  additionalParamsInstance = additionalParamsClass.newInstance();
               }

               paramValue = TechnicianAuditHandler.executeInstanceMethod(additionalParamsClass, additionalParamsInstance, methodName, methodArgValue);
            } else {
               paramValue = TechnicianAuditHandler.executeStaticMethod(className, methodName, methodArgValue);
            }
         } catch (Exception var16) {
            LOGGER.log(Level.SEVERE, "Exception occurred while executing method: " + method + ", methodArgValue: " + methodArgValue, (Throwable)var16);
         }
      }

      additionalParams.put(paramName, paramValue);
      return additionalParamsInstance;
   }

   private static String formatKey(String key) {
      String formatedKey = key;
      if (key.contains(".")) {
         String[] splittedKeys = key.split("[.]");
         formatedKey = splittedKeys[splittedKeys.length - 1];
      }

      return CaseUtils.toCamelCase(formatedKey.replaceAll("_", " "), true, new char[0]);
   }

   public static String parseOperationValueString(String requestParamKey, HttpServletRequest request) {
      Object object = parseOperationValue(requestParamKey, request);
      return object == null ? null : object.toString();
   }

   public static Object parseOperationValue(String requestParamKey, HttpServletRequest request) {
      Object value = null;

      try {
         JSONObject requestBody = null;
         boolean isAPIJsonRequest = request.getRequestURI().startsWith("/api/v")
            && Objects.equals(request.getContentType(), ADSRestConstants.ContentType.JSON.getValue());
         if (isAPIJsonRequest) {
            requestBody = new JSONObject(RestUtil.getRequestBodyAsString(request));
         }

         if (requestParamKey.contains(".")) {
            String[] keys = requestParamKey.split("[.]");
            JSONObject valueJSON = null;
            if (isAPIJsonRequest) {
               valueJSON = requestBody.optJSONObject(keys[0]);
            } else {
               String valueObjectString = request.getParameter(keys[0]);
               if (valueObjectString != null) {
                  valueJSON = new JSONObject(valueObjectString);
               }
            }

            if (valueJSON != null) {
               for (int i = 1; i < keys.length - 1; i++) {
                  if (!valueJSON.has(keys[i])) {
                     return null;
                  }

                  valueJSON = valueJSON.getJSONObject(keys[i]);
               }

               value = valueJSON.opt(keys[keys.length - 1]);
            }
         } else if (isAPIJsonRequest) {
            value = requestBody.opt(requestParamKey);
         } else {
            value = request.getParameter(requestParamKey) != null ? StringUtil.decodeURIComponent(request.getParameter(requestParamKey)) : null;
         }
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "JSONException occurred in parseOperationValue()", (Throwable)var8);
      }

      return value;
   }

   public static JSONObject determineStatus(JSONArray statusArr, String responseString) {
      try {
         if (statusArr != null) {
            for (int i = 0; i < statusArr.length(); i++) {
               JSONObject status = statusArr.getJSONObject(i);
               String responseKey = status.optString("RESPONSE_KEY");
               if ("*".equals(responseKey)) {
                  return status;
               }

               String responseValue = status.optString("RESPONSE_VALUE");
               String valueFromResponse = getDataFromResponse(responseKey, responseString);
               if ("*".equals(responseValue) && valueFromResponse != null && !"".equals(valueFromResponse)) {
                  return status;
               }

               if (responseValue.equals(valueFromResponse)) {
                  return status;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in determineStatus()", (Throwable)var7);
      }

      return null;
   }

   public static String getDataFromResponse(String key, String responseString) {
      try {
         if ("response".equals(key)) {
            return responseString;
         }

         String[] keys = key.split("[.]");
         if (responseString != null) {
            JSONObject valueJSON = new JSONObject(responseString);

            for (int i = 1; i < keys.length - 1; i++) {
               if (!valueJSON.has(keys[i])) {
                  return null;
               }

               valueJSON = valueJSON.getJSONObject(keys[i]);
            }

            return valueJSON.optString(keys[keys.length - 1]);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getDataFromResponse()", (Throwable)var5);
      }

      return null;
   }

   public static String fetchAuditMessage(HttpServletRequest request, String auditMessage) {
      if (auditMessage.startsWith("fromReqAttr:")) {
         String attrKey = auditMessage.split(":")[1];
         return (String)request.getAttribute(attrKey);
      } else {
         return auditMessage;
      }
   }
}
