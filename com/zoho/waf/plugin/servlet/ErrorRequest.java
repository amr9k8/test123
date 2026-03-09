package com.zoho.waf.plugin.servlet;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralException;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ErrorRequest {
   private HttpServletRequest request = null;
   private int status = -1;
   private String message = null;
   private Class<?> exceptionType = null;
   private Throwable exception = null;
   private String requestURI = null;
   private String errorCode = null;
   private JSONObject response = null;
   private GeneralException validationEx;
   private JSONObject rule;
   private Object originalValue;
   private String rootCauseMessage;
   private String rootCauseErrorCode;
   private JSONObject rootCauseRule;

   public ErrorRequest(HttpServletRequest request) {
      this.request = request;
      this.validationEx = (GeneralException)request.getAttribute(GeneralException.class.getName());
      if (this.validationEx != null && WAFCommonUtil.isValid(this.validationEx.getErrorCode())) {
         GeneralException rootcause = this.validationEx.getRootCause();
         this.status = this.validationEx.getErrorCode().getStatusCode();
         this.message = this.validationEx.getMessage();
         this.errorCode = this.validationEx.getErrorCode().toString();
         this.requestURI = (String)request.getAttribute("REQ_URI");
         if (rootcause != null) {
            this.rootCauseMessage = rootcause.getMessage();
            this.rootCauseErrorCode = rootcause.getErrorCode().toString();
         }
      }
   }

   public boolean isExceptionRequest() {
      return this.status != -1;
   }

   public void setStatus(int status) {
      this.status = status;
   }

   public int getStatus() {
      return this.status;
   }

   public String getMessage() {
      return this.message;
   }

   public Class<?> getExceptionType() {
      return this.exceptionType;
   }

   public void setException(Throwable exception) {
      this.exception = exception;
   }

   public Throwable getException() {
      return this.exception;
   }

   public Throwable getCause() {
      Throwable cause = this.exception;
      if (this.exception != null && this.exception.getCause() != null) {
         cause = this.exception.getCause();
      }

      return cause;
   }

   public void printStackTrace() {
      this.getCause().printStackTrace();
   }

   public String getRequestURI() {
      return this.requestURI;
   }

   public HttpServletRequest getErrorRequest() {
      return this.request;
   }

   public void setErrorCode(String errorCode) {
      this.errorCode = errorCode;
   }

   public String getErrorCode() {
      return this.errorCode;
   }

   public void setResponse(JSONObject response) {
      this.response = response;
   }

   public JSONObject getResponse() {
      if (this.response == null) {
         JSONObject object = new JSONObject();
         if (this.validationEx == null) {
            if (this.errorCode != null) {
               object.put("MESSAGE", this.errorCode);
            } else if (this.message != null) {
               object.put("MESSAGE", this.message);
            }
         } else {
            object.put("MESSAGE", this.getMessage());
            object.put("STATUSCODE", this.getStatus());
            object.put("ERROR_CODE", this.getErrorCode());
            object.put("REQ_URI", this.getRequestURI());
            object.put("RULE", this.getRuleAsJSON());
            object.put("VALUE", this.getOriginalValue());
            object.put("ROOTCAUSE_MESSAGE", this.getRootCauseMessage());
            object.put("ROOTCAUSE_ERRORCODE", this.getRootCauseErrorCode());
            object.put("ROOTCAUSE_RULE", this.getRootCauseRuleAsJSON());
         }

         this.response = object;
      }

      return this.response;
   }

   private String getRootCauseErrorCode() {
      return this.rootCauseErrorCode;
   }

   private JSONObject getRootCauseRuleAsJSON() {
      return this.rootCauseRule;
   }

   private String getRootCauseMessage() {
      return this.rootCauseMessage;
   }

   private Object getOriginalValue() {
      return this.originalValue;
   }

   private JSONObject getRuleAsJSON() {
      return this.rule;
   }
}
