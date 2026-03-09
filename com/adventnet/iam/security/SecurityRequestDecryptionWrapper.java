package com.adventnet.iam.security;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.DispatcherType;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.IOUtils;

public class SecurityRequestDecryptionWrapper extends SecurityRequestWrapper {
   private String queryString;
   private byte[] requestBody;
   private static final Logger LOGGER = Logger.getLogger(SecurityRequestDecryptionWrapper.class.getName());
   private Map<String, List<String>> formURLEncodedPostParams;

   public SecurityRequestDecryptionWrapper(HttpServletRequest request, SecurityFilterProperties securityFilterConfig) {
      super(request);
      this.decryptRequestPayload(request, securityFilterConfig);
      this.init();
   }

   private void decryptRequestPayload(HttpServletRequest request, SecurityFilterProperties securityFilterConfig) {
      long startTime = System.currentTimeMillis();

      try {
         byte[] encryptionKey = SecurityUtil.getPayloadEncryptionKey(request);
         if (!securityFilterConfig.isQueryStringDecryptionDisabled()) {
            LOGGER.log(Level.FINE, "Payload Encryption :: Original QueryString : {0}", request.getQueryString());
            this.queryString = EncryptUtil.decrypt(request.getQueryString(), encryptionKey);
            LOGGER.log(Level.FINE, "Payload Encryption :: Decrypted QueryString : {0}", this.queryString);
         } else {
            this.queryString = request.getQueryString();
         }

         this.parseData(this.queryString);
         if (!"GET".equalsIgnoreCase(request.getMethod()) && SecurityUtil.getRequestContentLength(request) > 0L) {
            try {
               byte[] encryptedData = IOUtils.toByteArray(request.getInputStream());
               if (encryptedData.length > 0) {
                  this.requestBody = EncryptUtil.decrypt(encryptedData, encryptionKey);
               }
            } catch (IOException var7) {
               LOGGER.log(
                  Level.SEVERE,
                  "Error while fetching the stream content from Request URI : {0} , {1}",
                  new Object[]{request.getRequestURI(), var7.getMessage()}
               );
            }
         }

         LOGGER.log(Level.FINE, "Payload Encryption :: Time taken for Request Payload Decryption : {0} ms", System.currentTimeMillis() - startTime);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Unable to decrypt the Request Payload, Error : {0}", var8.getMessage());
         throw new IAMSecurityException("UNABLE_TO_DECRYPT");
      }
   }

   void parseRequestBody() {
      if (this.requestBody != null) {
         String requestBodyAsString = null;

         try {
            requestBodyAsString = new String(this.requestBody, this.characterEncoding).trim();
         } catch (UnsupportedEncodingException var3) {
            LOGGER.log(
               Level.SEVERE,
               "Unable to convert the request body to string due to unsupported character encoding. Request URI :{0}, ExMsg : {1}",
               new Object[]{this.getRequestURI(), var3.getMessage()}
            );
            throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
         }

         this.parseData(requestBodyAsString);
      }
   }

   private void parseData(String data) {
      if (SecurityUtil.isValid(data)) {
         if (this.formURLEncodedPostParams == null) {
            this.formURLEncodedPostParams = new HashMap<>();
         }

         String[] params = data.split("&");

         for (String param : params) {
            String[] paramNameValuePair = param.split("=", 2);
            String paramName = SecurityUtil.decode(paramNameValuePair[0], this.characterEncoding);
            String paramValue = paramNameValuePair.length == 2 ? SecurityUtil.decode(paramNameValuePair[1], this.characterEncoding) : "";
            if (SecurityUtil.isValid(paramName) && paramValue != null) {
               if (this.formURLEncodedPostParams.containsKey(paramName)) {
                  this.formURLEncodedPostParams.get(paramName).add(paramValue);
               } else {
                  List<String> values = new ArrayList<>();
                  values.add(paramValue);
                  this.formURLEncodedPostParams.put(paramName, values);
               }
            }
         }

         LOGGER.log(Level.FINE, "Payload Encryption :: Parsed params : {0}", this.formURLEncodedPostParams);
      }
   }

   @Override
   protected final String getParameterForValidation(String paramName) {
      return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
         ? this.formURLEncodedPostParams.get(paramName).get(0)
         : super.getParameterForValidation(paramName);
   }

   @Override
   protected final String[] getParameterValuesForValidation(String paramName) {
      return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
         ? this.formURLEncodedPostParams.get(paramName).toArray(new String[0])
         : super.getParameterValuesForValidation(paramName);
   }

   @Override
   protected String[] getParameterValuesForLogging(String paramName) {
      return this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)
         ? this.formURLEncodedPostParams.get(paramName).toArray(new String[0])
         : super.getParameterValuesForLogging(paramName);
   }

   @Override
   public Enumeration<String> getParameterNames() {
      ArrayList<String> list = new ArrayList<>();
      if (this.formURLEncodedPostParams != null) {
         list.addAll(this.formURLEncodedPostParams.keySet());
      }

      if (this.multiPartPostParams != null) {
         list.addAll(this.multiPartPostParams.keySet());
      }

      if (this.dynamicParsedParams != null) {
         list.addAll(this.dynamicParsedParams.keySet());
      }

      return Collections.enumeration(list);
   }

   @Override
   public Map getParameterMap() {
      if (!this.locked) {
         return super.getParameterMap();
      } else {
         Enumeration<String> e = this.getParameterNames();
         if (e == null) {
            return new HashMap();
         } else {
            HashMap map = new HashMap();

            while (e.hasMoreElements()) {
               String key = e.nextElement();
               String[] values = null;
               if (this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(key)) {
                  values = this.formURLEncodedPostParams.get(key).toArray(new String[0]);
               } else {
                  values = super.getParameterValues(key);
               }

               if (values != null) {
                  map.put(key, values);
               } else {
                  map.put(key, new String[]{""});
               }
            }

            return map;
         }
      }
   }

   @Override
   public String getParameter(String paramName) {
      ActionRule actionRule = this.getURLActionRule();
      return actionRule != null && paramName.equals(actionRule.getOperationParam()) && this.getOperationParameterValues(paramName) != null
         ? this.getOperationParameterValues(paramName)[0]
         : super.getParameter(paramName);
   }

   @Override
   public String[] getParameterValues(String paramName) {
      ActionRule actionRule = this.getURLActionRule();
      return actionRule != null && paramName.equals(actionRule.getOperationParam())
         ? this.getOperationParameterValues(paramName)
         : super.getParameterValues(paramName);
   }

   @Override
   protected String[] getOperationParameterValues(String paramName) {
      List<String> values = new ArrayList<>();
      if (DispatcherType.FORWARD.equals(this.getDispatcherType()) || DispatcherType.INCLUDE.equals(this.getDispatcherType())) {
         String[] opValues = super.getParameterValues(paramName);
         if (opValues != null) {
            values.addAll(Arrays.asList(opValues));
         }
      }

      if (this.formURLEncodedPostParams != null && this.formURLEncodedPostParams.containsKey(paramName)) {
         values.addAll(this.formURLEncodedPostParams.get(paramName));
      }

      return values.size() > 0 ? values.toArray(new String[0]) : null;
   }

   @Override
   String getQueryStringForValidation() {
      return this.queryString;
   }

   @Override
   String getOriginalQueryString() {
      return this.queryString;
   }

   @Override
   public String getQueryString() {
      return this.locked ? this.queryString : super.getQueryString();
   }

   @Override
   public ServletInputStream getInputStream() throws IOException {
      ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.getURLActionRule());
      return !this.locked && (this.isMultipartRequest || inputStreamRule != null || this.getFilteredStreamContent() != null)
         ? super.getInputStream()
         : this.getCachedRequestBody();
   }

   @Override
   public BufferedReader getReader() throws IOException {
      ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.getURLActionRule());
      return !this.locked && (this.isMultipartRequest || inputStreamRule != null || this.getFilteredStreamContent() != null)
         ? super.getReader()
         : new BufferedReader(new InputStreamReader(this.getCachedRequestBody()));
   }

   private ServletInputStream getCachedRequestBody() {
      return this.requestBody != null && this.requestBody.length > 0
         ? new CachedServletInputStream(this.requestBody)
         : new CachedServletInputStream("", this.characterEncoding);
   }

   String getCachedRequestBodyAsString() {
      if (this.requestBody != null && this.requestBody.length > 0) {
         try {
            return new String(this.requestBody, this.characterEncoding).trim();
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
}
