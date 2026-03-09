package com.manageengine.adssp.server.exception;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.sym.adsm.common.server.security.SecurityManager;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.io.IOException;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSSPExceptionParser extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ADSSPExceptionParser.class.getName());
   private static final Hashtable<String, String> ERROR_CODE_VS_RESPONSE = new Hashtable<>();

   private static String getResponseForErrorCode(String errorCode) throws Exception {
      if (errorCode != null && ERROR_CODE_VS_RESPONSE.containsKey(errorCode)) {
         return ERROR_CODE_VS_RESPONSE.get(errorCode);
      } else {
         throw new Exception("NO_MATCH_FOUND");
      }
   }

   protected void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         Throwable exception = (Throwable)request.getAttribute("javax.servlet.error.exception");
         IAMSecurityException iamSecurityException = (IAMSecurityException)request.getAttribute("com.adventnet.iam.security.IAMSecurityException");
         if (exception instanceof IAMSecurityException) {
            JSONObject responseObject = new JSONObject();
            IAMSecurityException iamException = (IAMSecurityException)exception;
            String errorCode = iamException.getErrorCode();
            String uri = IDMCommonUtil.getNormalizedURI(iamException.getUri());
            if (uri != null) {
               String contextPath = request.getContextPath();
               uri = uri.substring(contextPath.length());
               if (uri.startsWith("/ServletAPI") && !MobileUtil.isMobileForward(request)) {
                  response.setStatus(403);
                  responseObject.put("eSTATUS", getResponseForErrorCode(errorCode));
                  responseObject.put("ERROR_CODE", errorCode);
                  responseObject.put("ERROR_TITLE", errorCode);
                  CommonUtil.setResponseText(response, responseObject.toString());
                  return;
               }

               if (uri.startsWith("/accounts/SessionExpiry")) {
                  response.setContentType("text/html");
                  request.getRequestDispatcher("/jsp/accounts/SessionExpire.jsp").include(request, response);
                  return;
               }
            }
         } else if (exception instanceof ADSSPException) {
            JSONObject responseObject = new JSONObject();
            String errorCode = ((ADSSPException)exception).getErrorCode();
            String uri = ((ADSSPException)exception).getURI(request);
            String contextPathx = request.getContextPath();
            uri = uri.substring(contextPathx.length());
            if (uri.startsWith("/ServletAPI") && !MobileUtil.isMobileForward(request)) {
               if (exception.getMessage().equalsIgnoreCase("ACCESS_DENIED")) {
                  response.setStatus(401);
                  response.setHeader("Location", "/errorPage.do");
                  return;
               }

               response.setStatus(200);
               String errorStatusMsgKey = getResponseForErrorCode(errorCode);
               responseObject.put("eSTATUS_KEY", errorStatusMsgKey);
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               responseObject.put("eSTATUS", rb.getString(errorStatusMsgKey));
               CommonUtil.setResponseText(response, responseObject.toString());
               return;
            }

            if (uri.startsWith("/api/json")) {
               JSONObject resp = new JSONObject();
               JSONArray errorsArray = new JSONArray();
               if (exception.getMessage().equalsIgnoreCase("ACCESS_DENIED")) {
                  response.setStatus(401);
                  JSONObject errObj = JSONAPIUtil.getBaseErrorObject("errorPage");
                  errObj.put("status", 401);
                  errorsArray.put(errObj);
                  resp.put("errors", errorsArray);
               } else {
                  response.setStatus(403);
                  errorsArray.put(JSONAPIUtil.getBaseErrorObject("idm.common.exception.demo_mode_failure"));
                  resp.put("errors", errorsArray);
               }

               JSONAPIUtil.setResponseJSON(response, resp);
               return;
            }

            if (uri.startsWith("/RestAPI/WC/Clustering") && "LICENSE_RESTRICTION".equals(errorCode)) {
               response.sendError(403);
               return;
            }
         } else if (exception instanceof IDMException && ((IDMException)exception).getErrorCode().equals(IDMErrorCode.ACCESS_DENIED)) {
            JSONObject responseObjectx = new JSONObject();
            String errorCodex = String.valueOf(((IDMException)exception).getErrorCode());
            String urix = IDMCommonUtil.getNormalizedURI(IDMCommonUtil.getRequestURI(request));
            if (urix.startsWith("/RestAPI/") && MobileUtil.isMobileAccess(request)) {
               Properties statusProps = new Properties();
               statusProps.put(
                  "STATUS",
                  ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp.common.error.not_authorized", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY"))
               );
               String resultResponse = CommonUtil.getJSONString(statusProps);
               CommonUtil.setResponseText(response, resultResponse);
            } else if ((!urix.startsWith("/ServletAPI") || MobileUtil.isMobileForward(request))
               && !urix.startsWith("/CheckEnrollment")
               && (
                  !urix.startsWith("/RestAPI/")
                     || urix.startsWith("/RestAPI/logonagent/mfa/loadwebclient")
                     || urix.startsWith("/RestAPI/EmbedGraph")
                     || urix.startsWith("/RestAPI/EmbedDashboard")
                     || urix.startsWith("/RestAPI/GetDashboard")
               )
               && !urix.startsWith("/servlet/")) {
               if (urix.startsWith("/api/json")) {
                  response.setStatus(403);
                  JSONObject resp = new JSONObject();
                  JSONArray errorsArray = new JSONArray();
                  JSONObject errorsObj = new JSONObject();
                  errorsObj.put("detail", JSONAPIUtil.getBaseErrorObject("idmf.exception.conditional_access.access.denied"));
                  errorsObj.put("status", 403);
                  errorsArray.put(errorsObj);
                  resp.put("errors", errorsArray);
                  JSONAPIUtil.setResponseJSON(response, resp);
               } else if (urix.startsWith("/RestAPI/") && MobileUtil.isMobileAccess(request)) {
                  Properties statusProps = new Properties();
                  statusProps.put(
                     "STATUS",
                     ADSSPAPIUtil.getStatusArray(
                        ADSSPAPIUtil.getStatusObject("adssp.common.error.not_authorized", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY")
                     )
                  );
                  String resultResponse = CommonUtil.getJSONString(statusProps);
                  CommonUtil.setResponseText(response, resultResponse);
               } else if (urix.startsWith("/RestAPI/GetDashboard")) {
                  response.setStatus(403);
                  responseObjectx.put("STATUS_MESSAGE", "ads.restapi.access.denied");
                  responseObjectx.put("ERROR_CODE", "00000018");
                  responseObjectx.put("SEVERITY", "SEVERE");
                  CommonUtil.setResponseJSON(response, responseObjectx.toString());
               } else {
                  if (request.getHeader("User-Agent") != null && MobileUtil.isUserAgentMobile(request.getHeader("User-Agent").toLowerCase())
                     || urix.startsWith("/m/")
                     || MobileUtil.isMobileAccess(request)) {
                     response.setStatus(403);
                     request.getRequestDispatcher("/jsp/mobile/mapp/AccessDenied.jsp").forward(request, response);
                     return;
                  }

                  response.setStatus(403);
                  ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
                  String errorStatusMsgKey = getResponseForErrorCode(errorCodex);
                  request.setAttribute("eSTATUS_KEY", errorStatusMsgKey);
                  request.setAttribute("eSTATUS", rb.getString(errorStatusMsgKey));
                  request.getRequestDispatcher("/jsp/AccessDenied.jsp").forward(request, response);
               }
            } else {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               if (urix.startsWith("/ServletAPI/mfa/radius/")) {
                  responseObjectx.put("result", "failure");
                  responseObjectx.put("status_msg", rb.getString("adssp.mfa.endpoint.api.status_msg.access_denied"));
                  responseObjectx.put("status", "failure");
                  CommonUtil.setResponseText(response, responseObjectx.toString());
               }

               response.setStatus(403);
               String errorStatusMsgKey = getResponseForErrorCode(errorCodex);
               responseObjectx.put("eSTATUS_KEY", errorStatusMsgKey);
               responseObjectx.put("eSTATUS", rb.getString(errorStatusMsgKey));
               CommonUtil.setResponseText(response, responseObjectx.toString());
            }

            return;
         }

         if (iamSecurityException != null) {
            JSONObject responseObjectx = new JSONObject();
            String wafErrorCode = iamSecurityException.getErrorCode();
            if (ERROR_CODE_VS_RESPONSE.containsKey(wafErrorCode)) {
               responseObjectx.put("eSTATUS", ERROR_CODE_VS_RESPONSE.get(wafErrorCode));
               CommonUtil.setResponseJSON(response, responseObjectx.toString());
               return;
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      response.setContentType("text/html");
      SecurityManager.getInstance().setHeader(response);
      request.getRequestDispatcher("/jsp/Exceptions.jsp").include(request, response);
   }

   static {
      try {
         ERROR_CODE_VS_RESPONSE.put("INVALID_CSRF_TOKEN", "adssp.security.exception.invalid_csrf");
         ERROR_CODE_VS_RESPONSE.put("INVALID_FILE_EXTENSION", "adssp_photo_upload_invalid_format");
         ERROR_CODE_VS_RESPONSE.put("UNMATCHED_FILE_CONTENT_TYPE", "adssp_photo_upload_invalid_format");
         ERROR_CODE_VS_RESPONSE.put("IMAGE_DIMENSIONS_EXCEEDED", "adssp_photo_upload_invalid_dimension");
         ERROR_CODE_VS_RESPONSE.put("FILE_SIZE_MORE_THAN_ALLOWED_SIZE", "adssp.security.exception.file_size_more_than_allowed_size");
         ERROR_CODE_VS_RESPONSE.put("DEMO_RESTRICTION", "adssp.common.exception.demo_mode_failure");
         ERROR_CODE_VS_RESPONSE.put("LICENSE_RESTRICTION", "adssp.common.text.license_msg_components");
         ERROR_CODE_VS_RESPONSE.put(IDMErrorCode.ACCESS_DENIED.getMessage(), "idmf.exception.conditional_access.access.denied");
         ERROR_CODE_VS_RESPONSE.put("PATTERN_NOT_MATCHED", "adssp.security.exception.pattern_not_matched");
         ERROR_CODE_VS_RESPONSE.put("INVALID_VALUE_NOT_ALLOWED", "adssp.security.exception.invalid_value_found");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "ERROR_CODE_VS_RESPONSE Population failed :: " + var1.getMessage(), (Throwable)var1);
      }
   }
}
