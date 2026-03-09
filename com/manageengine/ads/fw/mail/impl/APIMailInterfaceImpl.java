package com.manageengine.ads.fw.mail.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.mail.APIDataProviderInterface;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.oauth.environment.Environment;
import com.manageengine.ads.fw.oauth.exception.OAuthException;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import java.text.MessageFormat;
import javax.mail.SendFailedException;
import org.json.JSONObject;

public class APIMailInterfaceImpl extends MailInterfaceImpl {
   private static int tokenID = 0;
   private static Token token = null;
   private static JSONObject objCache = new JSONObject();

   @Override
   public void sendMail(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb, boolean... throwRawException) throws Exception {
      String fromAddress = mailProps.optString("FROM_MAIL_ID", serverProps.optString("FROM_MAIL_ID", null));
      String toAddress = mailProps.optString("TO_ADDRESSES", serverProps.optString("ADMIN_MAIL_ID", null));
      if (MailAction.checkZohoDomain(toAddress, fromAddress)) {
         throw new SendFailedException("ads.admin.mail_properties.mail_props_excep.contains_zohocorp");
      } else {
         Environment env = Environment.getEnvironment(serverProps.getString("ENVIRONMENT"));
         String dataProviderClass = env.apiClassInstance();
         if (!objCache.has(dataProviderClass)) {
            Class classToInvoke = Class.forName(dataProviderClass);
            objCache.put(dataProviderClass, classToInvoke.cast(classToInvoke.newInstance()));
         }

         APIDataProviderInterface mailDataProvider = (APIDataProviderInterface)objCache.get(dataProviderClass);
         JSONObject credJson = serverProps.getJSONObject("CREDENTIAL").getJSONObject("CREDENTIAL_JSON");
         if (serverProps.has("ADDITIONAL_PARAMS") && serverProps.getJSONObject("ADDITIONAL_PARAMS").has("TENANT_ID")) {
            credJson.put("TENANT_ID", serverProps.getJSONObject("ADDITIONAL_PARAMS").get("TENANT_ID"));
         }

         if (tokenID == 0 || tokenID != credJson.toString().hashCode() || token == null || !token.isValid()) {
            try {
               token = mailDataProvider.getAccessToken(serverProps, env);
               tokenID = credJson.toString().hashCode();
            } catch (OAuthException var16) {
               throw new Exception(rb.getString(var16.getMessage()));
            }
         }

         String accessToken = token.getAccessToken();
         JSONObject mailContent = mailDataProvider.constructMailContent(serverProps, mailProps);
         JSONObject headers = new JSONObject();
         headers.put("Content-Type", mailContent.getString("CONTENT_TYPE"));
         headers.put("Authorization", "Bearer " + accessToken);
         String content = mailContent.get("CONTENT") instanceof JSONObject ? mailContent.getJSONObject("CONTENT").toString() : mailContent.getString("CONTENT");
         HttpUtil.HttpResult response = OAuthUtil.handleAPIRequest(
            MessageFormat.format(env.mailApiUrl(), serverProps.getString("FROM_MAIL_ID")), "POST", content, headers, serverProps.optJSONObject("PROXY_SETTING")
         );
         if (!response.isSuccess()) {
            tokenID = 0;
            token = null;
            throw new Exception(rb.getString(mailDataProvider.handleError(response.getContentAsJSONObject())));
         }
      }
   }

   @Override
   public void sendBulkMailMsg(JSONObject mailProps, JSONObject serverProps, boolean retrySendFailedException) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      this.sendMail(mailProps, serverProps, rb);
   }

   @Override
   public Boolean sendMailWithRetry(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb) {
      try {
         this.sendMail(mailProps, serverProps, rb);
      } catch (Exception var5) {
         return Boolean.FALSE;
      }

      return Boolean.TRUE;
   }
}
