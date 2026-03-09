package com.manageengine.ads.fw.common.technicianaudit.filter;

import com.manageengine.ads.fw.common.technicianaudit.TechnicianAuditHandler;
import com.manageengine.ads.fw.common.technicianaudit.TechnicianAuditLog;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianAuditFilter {
   private TechnicianAuditLog auditLog;
   private JSONObject auditJSON = new JSONObject();
   private JSONObject additionalParams;

   public ServletResponse doPreAction(ServletRequest servletRequest, ServletResponse servletResponse) {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      this.auditJSON = RequestParserUtils.getAuditOperation(request);
      if (this.auditJSON != null) {
         this.auditLog = formAuditLog(this.auditJSON);
         this.additionalParams = RequestParserUtils.getAdditionalParams(this.auditJSON, request);
         if (this.auditJSON.has("HANDLER_CLASS_NAME")) {
            TechnicianAuditHandler.handleOperation(request, response, this.auditJSON, this.additionalParams, false);
         }

         servletResponse = new CustomResponseWrapper(response);
      }

      return servletResponse;
   }

   public void doPostAction(ServletRequest servletRequest, ServletResponse servletResponse) {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      Boolean ignoreCurrentOperation = Boolean.parseBoolean((String)request.getAttribute("ignoreCurrentOperation"));
      if (this.auditLog != null && TechnicianAuditHandler.handlePreAudit() && (ignoreCurrentOperation == null || !ignoreCurrentOperation)) {
         if (this.auditJSON.has("HANDLER_CLASS_NAME")) {
            TechnicianAuditHandler.handleOperation(request, response, this.auditJSON, this.additionalParams, true);
         }

         fillLogFromResponse(response, request, ((CustomResponseWrapper)servletResponse).getResponseString(), this.auditJSON, this.auditLog);
         TechnicianAuditHandler.indexAuditLog(request, TechnicianAuditHandler.getAuditLog(this.auditLog, this.additionalParams));
         TechnicianAuditHandler.handlePostAudit();
      }
   }

   public static TechnicianAuditLog formAuditLog(JSONObject auditJSON) {
      return new TechnicianAuditLog(auditJSON.optString("MODULE"), auditJSON.optString("OPERATION_NAME"), auditJSON.optString("ACTION"));
   }

   public static void fillLogFromResponse(
      HttpServletResponse response, HttpServletRequest request, String responseString, JSONObject auditJSON, TechnicianAuditLog auditLog
   ) {
      String auditStatus = null;
      String auditMessage = null;
      JSONArray statusArray = auditJSON.optJSONArray("STATUS");
      if (statusArray != null && statusArray.length() > 0) {
         JSONObject statusObj = RequestParserUtils.determineStatus(statusArray, responseString);
         if (statusObj != null) {
            auditStatus = statusObj.optString("STATUS");
            if (statusObj.has("STATUS_MESSAGE")) {
               auditMessage = RequestParserUtils.fetchAuditMessage(request, statusObj.getString("STATUS_MESSAGE"));
            }
         } else {
            auditStatus = "Failure";
         }
      } else if (response.getStatus() >= 200 && response.getStatus() < 300) {
         auditStatus = "Success";
      } else if (response.getStatus() != 401 && response.getStatus() != 403) {
         auditStatus = "Failure";
      } else {
         auditStatus = "Access Denied";
      }

      auditLog.setStatus(auditStatus);
      if (auditMessage == null) {
         switch (auditStatus) {
            case "Success":
               auditMessage = "ads.technician_audit.message.success";
               break;
            case "Access Denied":
               auditMessage = "ads.technician_audit.message.access_denied";
               break;
            case "Failure":
               auditMessage = "ads.technician_audit.message.failure";
               break;
            default:
               auditMessage = auditJSON.optString(auditStatus.toUpperCase().replaceAll(" ", "_") + "_MESSAGE");
         }
      }

      auditLog.setMessage(auditMessage);
   }
}
