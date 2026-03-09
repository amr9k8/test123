package com.zoho.security.api.wrapper;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.security.agent.MultipartFile;
import com.zoho.security.api.Util;
import com.zoho.waf.core.type.FormData;
import com.zoho.waf.lib.urlconnection.URLConnectionWrapper;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import com.zoho.waf.lib.urlconnection.util.URLUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;

public final class URLWrapper extends URLConnectionWrapper {
   private static final Logger LOGGER = Logger.getLogger(URLWrapper.class.getName());
   private String body;
   private boolean isImportURL = false;
   private Map<String, String> multipartParams = null;
   private List<MultipartFile> multipartFiles = null;

   public URLWrapper(String urlString) {
      this(null, urlString, false);
   }

   public URLWrapper(String urlString, boolean allowLanAccess) {
      this(null, urlString, allowLanAccess);
   }

   public URLWrapper(URL context, String urlString, boolean allowLanAccess) {
      super(urlString, allowLanAccess);

      try {
         this.url = URLUtil.parseAndValidate(context, urlString, allowLanAccess);
         super.initialize();
      } catch (URLConnectionException var5) {
         throw Util.newIAMSecurityException(var5);
      }
   }

   /** @deprecated */
   public HttpURLConnection openHttpURLConnection() {
      return this.openHttpURLConnection(null);
   }

   /** @deprecated */
   public HttpURLConnection openHttpURLConnection(Proxy proxy) {
      return this.openURLConnection(proxy);
   }

   /** @deprecated */
   public HttpsURLConnection openHttpsURLConnection() {
      return this.openHttpsURLConnection(null);
   }

   /** @deprecated */
   public HttpsURLConnection openHttpsURLConnection(Proxy proxy) {
      return (HttpsURLConnection)this.openURLConnection(proxy);
   }

   public HttpURLConnection openURLConnection() {
      return this.openURLConnection(null);
   }

   public HttpURLConnection openURLConnection(Proxy proxy) {
      try {
         return super.openURLConnection(proxy);
      } catch (URLConnectionException var3) {
         throw Util.newIAMSecurityException(var3);
      }
   }

   protected String getWAFUrlWrapperHeaderName() {
      return "ZSEC_USER_IMPORT_URL";
   }

   protected boolean instanceFollowRedirectsAllowed() {
      return this.isImportURL || super.instanceFollowRedirectsAllowed();
   }

   protected URL parseAndValidateRedirectURL(String redirectStr) throws URLConnectionException {
      if (this.isImportURL && !this.getInstanceFollowRedirects()) {
         LOGGER.log(
            Level.SEVERE,
            "Error code- DISALLOWED_URL_REDIRECT, error msg- URL redirection is disallowed for import-url \"{0}\" and detected redirect-url is \"{1}\".",
            new Object[]{WAFCommonUtil.getMaskedUrl(this.getActualURL()), WAFCommonUtil.getMaskedUrl(redirectStr)}
         );
         throw new IAMSecurityException("DISALLOWED_URL_REDIRECT");
      } else {
         return super.parseAndValidateRedirectURL(redirectStr);
      }
   }

   protected boolean isValidRedirectProtocol(String protocol, String redirectProtocol) {
      return this.isImportURL || super.isValidRedirectProtocol(protocol, redirectProtocol);
   }

   public void isImportURL(boolean isImportURL) {
      this.isImportURL = isImportURL;
   }

   public boolean isImportURL() {
      return this.isImportURL;
   }

   public String getPostData() {
      if (this.body == null && this.getRequestBody() instanceof byte[]) {
         this.body = new String((byte[])this.getRequestBody());
      }

      return this.body;
   }

   public void setPostData(String postData) {
      this.body = postData;
      super.setRequestBody(postData);
   }

   public void setPostData(byte[] postData) {
      super.setRequestBody(postData);
   }

   public HashMap<String, List<String>> getRequestProperties() {
      Map<String, String[]> requestHeaders = super.getRequestHeaders();
      if (requestHeaders == null) {
         return null;
      } else {
         HashMap<String, List<String>> requestProperties = new HashMap<>();

         for (String requestHeaderName : requestHeaders.keySet()) {
            requestProperties.put(requestHeaderName, Arrays.asList(requestHeaders.get(requestHeaderName)));
         }

         return requestProperties;
      }
   }

   public void setRequestProperty(String key, String value) {
      super.setRequestHeader(key, new String[]{value});
   }

   public void addRequestProperty(String key, String value) {
      super.addRequestHeader(key, value);
   }

   public String getURL() {
      return this.getActualURL();
   }

   public boolean isAllowedLanAccess() {
      return super.isAllowInternalHost();
   }

   public void setMultipartParams(Map<String, String> params) {
      this.multipartParams = params;
      if (params != null) {
         for (Entry<String, String> paramEntry : params.entrySet()) {
            FormData paramFormData = new FormData(paramEntry.getKey());
            paramFormData.setContent(paramEntry.getValue());
            super.addRequestBodyParts(paramFormData.getFieldName(), new ArrayList<>(Arrays.asList(paramFormData)));
         }
      }
   }

   public Map<String, String> getMultipartParams() {
      return this.multipartParams;
   }

   public List<MultipartFile> getMultipartFiles() {
      return this.multipartFiles;
   }

   public void setMultipartFiles(List<MultipartFile> files) {
      this.multipartFiles = files;
      if (this.multipartFiles != null) {
         for (MultipartFile multipartFile : files) {
            super.addRequestBodyParts(multipartFile.getFieldName(), new ArrayList<>(Arrays.asList(multipartFile)));
         }
      }
   }

   protected void handleIOException(IOException ex) {
      if (this.isImportURL) {
         if (ex instanceof SSLException) {
            LOGGER.log(
               Level.WARNING,
               "SSL handshake failed for the import URL: \"{0}\" & Exception Message: \"{1}\"",
               new Object[]{WAFCommonUtil.getMaskedUrl(this.getActualURL()), ex.getMessage()}
            );
            String errorCode = ex instanceof SSLHandshakeException ? getSSLHandshakeErrorCode(ex.getMessage()) : "IMPORT_URL_SSL_HANDSHAKE_FAILED";
            IAMSecurityException secEx = new IAMSecurityException(errorCode);
            secEx.initCause(ex);
            throw secEx;
         } else {
            LOGGER.log(
               Level.WARNING,
               "Import from the URL \"{0}\" failed & Exception Message : \"{1}\"",
               new Object[]{WAFCommonUtil.getMaskedUrl(this.getActualURL()), ex.getMessage()}
            );
            throw new IAMSecurityException("UNABLE_TO_IMPORT");
         }
      } else {
         try {
            super.handleIOException(ex);
         } catch (URLConnectionException var4) {
            throw Util.newIAMSecurityException(var4);
         }
      }
   }

   private static String getSSLHandshakeErrorCode(String exMessage) {
      String errorCode = "IMPORT_URL_CERTIFICATE_";
      if (exMessage == null) {
         return errorCode + "NOT_VALID";
      } else {
         String message = exMessage.substring(exMessage.lastIndexOf(":") + 1).trim();
         if ("unable to find valid certification path to requested target".equalsIgnoreCase(message)) {
            errorCode = errorCode + "NOT_TRUSTED";
         } else if ("timestamp check failed".equalsIgnoreCase(message) || "validity check failed".equalsIgnoreCase(message)) {
            errorCode = errorCode + "EXPIRED";
         } else if (!message.startsWith("No subject alternative") && !message.startsWith("No name matching")) {
            errorCode = errorCode + "NOT_VALID";
         } else {
            errorCode = errorCode + "NAME_MISMATCH";
         }

         return errorCode;
      }
   }
}
