package com.adventnet.iam.security;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;

public class SecurityRequestBodyWrapper extends SecurityRequestWrapper {
   private static final Logger LOGGER = Logger.getLogger(SecurityRequestBodyWrapper.class.getName());
   private byte[] cachedRequestBody;
   private boolean requestBodyRead = false;
   private Map<String, List<String>> formURLEncodedPostParams;

   SecurityRequestBodyWrapper(HttpServletRequest request) {
      super(request);
      if (!"GET".equalsIgnoreCase(request.getMethod())) {
         this.cacheRequestBody(request);
         this.requestBodyRead = true;
         if (SecurityUtil.isFormURLEncodedRequest(request)) {
            this.parseRequestBody();
         }

         request.setAttribute("ZSEC_REQUEST_BODY_READ_FOR_URL_VERIFICATION", true);
      }

      this.init();
   }

   private void cacheRequestBody(HttpServletRequest request) {
      InputStream in = null;

      try {
         var5 = request.getInputStream();
      } catch (IOException var4) {
         LOGGER.log(
            Level.WARNING,
            "Exception occured while reading input stream, request uri : {0}, reason {1}",
            new Object[]{request.getRequestURI(), var4.getMessage()}
         );
         throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
      }

      this.cachedRequestBody = SecurityUtil.convertInputStreamAsByteArray(var5, -1L);
   }

   private void parseRequestBody() {
      if (this.cachedRequestBody != null) {
         String requestBodyAsString = null;

         try {
            requestBodyAsString = new String(this.cachedRequestBody, this.characterEncoding).trim();
         } catch (UnsupportedEncodingException var8) {
            LOGGER.log(
               Level.SEVERE,
               "Unable to convert the request body to string due to unsupported character encoding. Request URI :{0}, ExMsg : {1}",
               new Object[]{this.getRequestURI(), var8.getMessage()}
            );
            throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
         }

         if (SecurityUtil.isValid(requestBodyAsString)) {
            this.formURLEncodedPostParams = new HashMap<>();
            String[] params = requestBodyAsString.split("&");

            for (int i = 0; i < params.length; i++) {
               String[] paramNameValuePair = params[i].split("=", 2);
               String paramName = SecurityUtil.decode(paramNameValuePair[0], this.characterEncoding);
               String paramValue = paramNameValuePair.length == 2 ? SecurityUtil.decode(paramNameValuePair[1], this.characterEncoding) : "";
               if (paramName != null && paramValue != null) {
                  if (this.formURLEncodedPostParams.containsKey(paramName)) {
                     this.formURLEncodedPostParams.get(paramName).add(paramValue);
                  } else {
                     List<String> values = new ArrayList<>();
                     values.add(paramValue);
                     this.formURLEncodedPostParams.put(paramName, values);
                  }
               }
            }
         }
      }
   }

   String getCachedRequestBody() {
      if (this.cachedRequestBody != null) {
         try {
            return new String(this.cachedRequestBody, this.characterEncoding).trim();
         } catch (UnsupportedEncodingException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Unable to convert the request body to string due to unsupported character encoding. Request URI :{0}, ExMsg : {1}",
               new Object[]{this.getRequestURI(), var2.getMessage()}
            );
            throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
         }
      } else {
         return null;
      }
   }

   @Override
   protected final String getParameterForValidation(String paramName) {
      String paramValue = super.getParameterForValidation(paramName);
      if (paramValue != null) {
         return paramValue;
      } else {
         return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
            ? this.formURLEncodedPostParams.get(paramName).get(0)
            : null;
      }
   }

   @Override
   protected final String[] getParameterValuesForValidation(String paramName) {
      String[] paramValues = super.getParameterValuesForValidation(paramName);
      if (paramValues != null) {
         return paramValues;
      } else {
         return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
            ? this.formURLEncodedPostParams.get(paramName).toArray(new String[0])
            : null;
      }
   }

   @Override
   protected String[] getParameterValuesForLogging(String paramName) {
      String[] paramValues = super.getParameterValuesForLogging(paramName);
      if (paramValues != null) {
         return paramValues;
      } else {
         return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
            ? this.formURLEncodedPostParams.get(paramName).toArray(new String[0])
            : null;
      }
   }

   @Override
   public Enumeration<String> getParameterNames() {
      Enumeration<String> requestParams = super.getParameterNames();
      ArrayList<String> list = Collections.list(requestParams);
      if (this.formURLEncodedPostParams != null) {
         list.addAll(this.formURLEncodedPostParams.keySet());
      }

      return Collections.enumeration(list);
   }

   @Override
   public ServletInputStream getInputStream() throws IOException {
      return (ServletInputStream)(this.requestBodyRead && this.locked ? new CachedServletInputStream(this.cachedRequestBody) : super.getInputStream());
   }

   @Override
   public BufferedReader getReader() throws IOException {
      return this.requestBodyRead && this.locked
         ? new BufferedReader(new InputStreamReader(new CachedServletInputStream(this.cachedRequestBody)))
         : super.getReader();
   }
}
