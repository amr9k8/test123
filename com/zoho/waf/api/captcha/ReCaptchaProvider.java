package com.zoho.waf.api.captcha;

import com.zoho.waf.util.json.JSONFactory;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public class ReCaptchaProvider extends CaptchaProvider {
   private static final Logger LOGGER = Logger.getLogger(ReCaptchaProvider.class.getName());
   private static final String VERIFICATIONURL = "https://www.google.com/recaptcha/api/siteverify";
   private static String secretKey = getWAFAgentProxy().getCaptchaSecretKey();

   @Override
   public Object getCaptchaImage(String digest) {
      LOGGER.log(Level.SEVERE, "Invalid Request for rendering Recaptcha image");
      return null;
   }

   @Override
   public boolean verifyCaptcha(Captcha captcha, String userResponseToken) {
      try {
         String postParams = "secret=" + secretKey + "&response=" + userResponseToken;
         URL url = new URL("https://www.google.com/recaptcha/api/siteverify");
         HttpsURLConnection conn = (HttpsURLConnection)url.openConnection();
         conn.setRequestMethod("POST");
         conn.setDoOutput(true);
         OutputStreamWriter writer = new OutputStreamWriter(conn.getOutputStream(), StandardCharsets.UTF_8);
         writer.write(postParams);
         writer.flush();
         BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
         String responseString = reader.lines().collect(Collectors.joining());
         JSONObject responseJSON = JSONFactory.library().desJSONObject(responseString);
         Boolean success = (Boolean)responseJSON.get("success");
         if (success) {
            return true;
         }

         LOGGER.log(Level.SEVERE, "The Recaptcha Verification failed:{0}", responseJSON.get("error-codes"));
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "The Recaptcha Verification failed:{0}", (Throwable)var11);
      }

      return false;
   }

   @Override
   public CaptchaProvider.CAPTCHA_PROVIDER getType() {
      return CaptchaProvider.CAPTCHA_PROVIDER.RECAPTCHA;
   }
}
