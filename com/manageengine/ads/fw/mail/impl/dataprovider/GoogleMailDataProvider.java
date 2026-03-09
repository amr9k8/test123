package com.manageengine.ads.fw.mail.impl.dataprovider;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.mail.APIDataProviderInterface;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.oauth.OAuthGrant;
import com.manageengine.ads.fw.oauth.environment.Environment;
import com.manageengine.ads.fw.oauth.exception.OAuthException;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.token.TokenRequest;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import java.io.ByteArrayOutputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.Session;
import javax.mail.internet.MimeMessage;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class GoogleMailDataProvider implements APIDataProviderInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject constructMailContent(JSONObject serverProps, JSONObject mailProps) throws OAuthException {
      try {
         JSONObject mailContent = new JSONObject();
         Properties props = new Properties();
         Session session = Session.getDefaultInstance(props, null);
         MimeMessage email = MailHandler.getMimeMessage(mailProps, serverProps, session);
         ByteArrayOutputStream buffer = new ByteArrayOutputStream();
         email.writeTo(buffer);
         byte[] bytes = buffer.toByteArray();
         String encodedEmail = Base64.encodeBase64URLSafeString(bytes);
         mailContent.put("CONTENT", new JSONObject().put("raw", encodedEmail));
         mailContent.put("CONTENT_TYPE", "application/json");
         return mailContent;
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception occured while constructing message: " + var10);
         throw new OAuthException(var10.getMessage());
      }
   }

   @Override
   public Token getAccessToken(JSONObject serverProps, Environment env) throws OAuthException {
      String[] params = null;
      if (serverProps.has("ADDITIONAL_PARAMS")) {
         params = OAuthUtil.getAdditionalParams(serverProps);
      }

      OAuthGrant oAuthGrant = new OAuthGrant("urn:ietf:params:oauth:grant-type:jwt-bearer");
      BaseCredential oauth2Cred = CredentialHandler.getCustomCredentialFromObject(serverProps.getJSONObject("CREDENTIAL"));
      TokenRequest tokenRequest = new TokenRequest(env, oauth2Cred, oAuthGrant, params);
      tokenRequest.setAdditionalURLParams(new JSONObject().put("FROM_MAIL_ID", serverProps.getString("FROM_MAIL_ID")));
      tokenRequest.setProxySetting(serverProps.optJSONObject("PROXY_SETTING"));

      try {
         return tokenRequest.getToken();
      } catch (OAuthException var9) {
         String errorMessage = var9.getMessage();
         if (errorMessage.contains("Invalid signature for token")
            || errorMessage.contains("Error occurred while signing JWT token")
            || errorMessage.contains("invalid_grant")) {
            errorMessage = "ads.admin.server_setting.error.google_api.token_error";
         } else if (errorMessage.contains("unauthorized_client")) {
            errorMessage = "ads.admin.server_setting.error.no_delegation";
         } else if (errorMessage.contains("gmail.googleapis.com")) {
            errorMessage = "ads.admin.server_setting.error.network_error";
         } else {
            errorMessage = "ads.admin.server_setting.error.unknown_error";
         }

         throw new OAuthException(errorMessage);
      }
   }

   @Override
   public String handleError(JSONObject errorObject) {
      logger.log(Level.INFO, "Exception occurred while sending mail: " + errorObject.getJSONObject("error").getString("message"));
      return "ads.admin.server_setting.error.google_api.mail_failed";
   }
}
