package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Element;

public class SecurityFrameworkUtil {
   public static final Logger LOGGER = Logger.getLogger(SecurityFrameworkUtil.class.getName());

   public static String getSecurityConfigurationDirectory() {
      return SecurityUtil.getSecurityConfigurationDir();
   }

   public static boolean isAuthenticationProviderConfigured(SecurityFilterProperties sFConfig) {
      return sFConfig.isAuthenticationProviderConfigured();
   }

   public static Map<String, String> getSystemConfigPropFromIAM(SecurityFilterProperties sFConfig) {
      return sFConfig.getAuthenticationProvider().getRequestComponentBlackListPatterns();
   }

   public static boolean isValid(String value) {
      return value != null && !"".equals(value.trim());
   }

   public static DocumentBuilder getDocumentBuilder() {
      return SecurityUtil.getDocumentBuilder();
   }

   public static List<Element> getChildNodesByTagName(Element root, String directive) {
      return RuleSetParser.getChildNodesByTagName(root, directive);
   }

   public static HttpURLConnection getURLConnection(String urlString, String postParams, String method) throws Exception {
      method = StringUtil.toUpperCase(method);
      URL urlObj = new URL(urlString);
      HttpURLConnection connection = (HttpURLConnection)urlObj.openConnection();
      connection.setRequestMethod(method);
      connection.setConnectTimeout(10000);
      connection.setReadTimeout(10000);
      if ("POST".equals(method) && postParams != null) {
         connection.setDoOutput(true);
         OutputStream os = connection.getOutputStream();
         os.write(postParams.getBytes());
         os.flush();
         os.close();
      }

      return connection;
   }

   public static String readFile(String filename) throws Exception {
      BufferedReader br = null;

      String var4;
      try {
         br = new BufferedReader(new FileReader(filename));
         StringBuilder sb = new StringBuilder();

         for (String line = br.readLine(); line != null; line = br.readLine()) {
            sb.append(line);
         }

         var4 = sb.toString();
      } catch (Exception var13) {
         LOGGER.log(Level.WARNING, " Exception occurred while reading the file  : {0}.", var13.getMessage());
         throw var13;
      } finally {
         try {
            if (br != null) {
               br.close();
            }
         } catch (IOException var12) {
            LOGGER.log(Level.WARNING, " Exception occurred in finally while reading the file  : {0}.", var12.getMessage());
            throw var12;
         }
      }

      return var4;
   }
}
