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

public class ExchangeOnlineDataProvider implements APIDataProviderInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String graphDefaultScope = "/.default";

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
         String encodedEmail = Base64.encodeBase64String(bytes);
         mailContent.put("CONTENT", encodedEmail);
         mailContent.put("CONTENT_TYPE", "text/plain");
         return mailContent;
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception occured while constructing message: " + var10);
         throw new OAuthException(var10.getMessage());
      }
   }

   @Override
   public Token getAccessToken(JSONObject serverProps, Environment env) throws OAuthException {
      try {
         String[] params = null;
         if (serverProps.has("ADDITIONAL_PARAMS")) {
            params = OAuthUtil.getAdditionalParams(serverProps);
         }

         OAuthGrant oAuthGrant = new OAuthGrant("client_credentials");
         BaseCredential oauth2Cred = CredentialHandler.getCustomCredentialFromObject(serverProps.getJSONObject("CREDENTIAL"));
         TokenRequest tokenRequest = new TokenRequest(env, oauth2Cred, oAuthGrant, params);
         tokenRequest.setScope(env.apiUrl() + graphDefaultScope);
         tokenRequest.setProxySetting(serverProps.optJSONObject("PROXY_SETTING"));
         return tokenRequest.getToken();
      } catch (OAuthException var8) {
         String errorMessage = var8.getMessage();
         if (errorMessage.contains("invalid_client") || errorMessage.contains("unauthorized_client") || errorMessage.contains("invalid_request")) {
            errorMessage = "ads.admin.server_setting.error.invalid_client_request";
         } else if (errorMessage.contains("login.microsoftonline.com")) {
            errorMessage = "ads.admin.server_setting.error.network_error";
         } else {
            errorMessage = "ads.admin.server_setting.error.unknown_error";
         }

         throw new OAuthException(errorMessage);
      }
   }

   @Override
   public String handleError(JSONObject errorObject) {
      String errorMsg = errorObject.getJSONObject("error").getString("message");
      logger.log(Level.INFO, "Exception occurred while sending mail: " + errorObject.getJSONObject("error").getString("message"));
      if (errorMsg.contains("is invalid")) {
         return "ads.admin.server_setting.error.invalid_email";
      } else {
         return errorMsg.contains("The process failed to get the correct properties")
            ? "ads.admin.server_settings.error.mail_full"
            : "ads.admin.server_setting.error.microsoft_graph_api.mail_failed";
      }
   }
}
