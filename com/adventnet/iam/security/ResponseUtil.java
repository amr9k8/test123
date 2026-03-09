package com.adventnet.iam.security;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

class ResponseUtil {
   private static final Logger LOGGER = Logger.getLogger(ResponseUtil.class.getName());

   static boolean isResponsePayloadEncryptionEnabled() {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      if (request == null) {
         return false;
      } else {
         SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
         ActionRule acRule = (ActionRule)securedRequest.getAttribute("urlrule");
         return acRule != null && acRule.isResponsePayloadEncryptionEnabled() && SecurityUtil.isPayloadEncryptionHeaderExist(request);
      }
   }

   static void encryptResponsePayload(HttpServletRequest request, SecurityResponseWrapper response, SecurityFilterProperties securityFilterConfig) {
      byte[] responseBytes = null;
      PrintWriter printWriter = response.getPrintWriter();
      if (printWriter != null) {
         responseBytes = ((SecurityPrintWriter)printWriter).getResponseAsByteArray();
      } else if (response.getServletOutputStream() != null) {
         responseBytes = ((SecurityServletOutPutStream)response.getServletOutputStream()).getResponseAsByteArray();
      }

      boolean responseAvailable = responseBytes != null && responseBytes.length > 0;
      if (responseAvailable) {
         LOGGER.log(Level.FINE, "Payload Encryption :: Original response size : {0} ", responseBytes.length);

         String encryptionKey;
         byte[] encryptedData;
         try {
            byte[] encryptKey = EncryptUtil.generateEncryptionKey();
            encryptedData = EncryptUtil.encrypt(responseBytes, encryptKey);
            if (SecurityFilterProperties.getInstance(request).isEnablePayloadEncryptionKeyTimeout()) {
               encryptKey = EncryptUtil.appendTimeToEncryptionKey(encryptKey);
            }

            encryptionKey = encryptEncryptionKey(request, securityFilterConfig, encryptKey);
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Unable to encrypt the given data, Error : {0}", var9.getMessage());
            throw new IAMSecurityException("UNABLE_TO_ENCRYPT");
         }

         LOGGER.log(Level.FINE, "Payload Encryption :: Encryption Key : {0}, Encrypted response size : {1} ", new Object[]{encryptionKey, encryptedData.length});
         response.addHeaderToSuper("Waf-Encryption-Key", encryptionKey);
         if (response.isContentLengthSetForPE()) {
            response.addHeaderToSuper(ResponseHeader.NAME.CONTENT_LENGTH.getName(), String.valueOf(encryptedData.length));
         }

         if (printWriter != null) {
            ((SecurityPrintWriter)printWriter).writeToSuper(new String(encryptedData, StandardCharsets.UTF_8));
         } else {
            ((SecurityServletOutPutStream)response.getServletOutputStream()).writeToSuper(encryptedData);
         }
      }
   }

   public static String encryptEncryptionKey(HttpServletRequest request, SecurityFilterProperties filterConfig, byte[] encryptionKey) throws Exception {
      String clientPublicKey = getPayloadEncryptionClientPublicKey(request, filterConfig);
      if (clientPublicKey == null) {
         throw new IAMSecurityException("PAYLOAD_ENCRYPTION_KEY_NOT_FOUND");
      } else {
         return EncryptUtil.encryptEncryptionKey(encryptionKey, clientPublicKey);
      }
   }

   static String getPayloadEncryptionClientPublicKey(HttpServletRequest request, SecurityFilterProperties filterConfig) {
      String clientKeyId = getPayloadEncryptionClientIdFromHeader(request);
      if (clientKeyId == null) {
         clientKeyId = SecurityUtil.getCookie(request, "_zwaf_enc_clientid");
      }

      if (clientKeyId == null) {
         String clientPublicKey = request.getHeader("Waf-Encryption-Client-Key");
         if (SecurityUtil.isValid(clientPublicKey)) {
            return clientPublicKey;
         }
      }

      try {
         return filterConfig.getPayloadEncryptionKeyManager().getClientPublicKey(request, clientKeyId, null);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while fetching client public key for id : {0}, Error :{1}", new Object[]{clientKeyId, var4.getMessage()});
         return null;
      }
   }

   static String getPayloadEncryptionClientIdFromHeader(HttpServletRequest request) {
      String headerValue = SecurityUtil.getPayloadEncryptionIdFromHeader(request);
      String[] keyIds = SecurityUtil.getPayloadEncryptionIds(headerValue);
      if (keyIds != null) {
         return keyIds.length == 2 ? keyIds[1] : null;
      } else {
         return headerValue;
      }
   }

   public static String getPayloadEncryptionClientPublicKey(HttpServletRequest request) {
      return getPayloadEncryptionClientPublicKey(request, SecurityFilterProperties.getInstance(request));
   }
}
