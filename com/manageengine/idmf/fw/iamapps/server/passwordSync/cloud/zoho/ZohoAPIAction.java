package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zoho;

import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class ZohoAPIAction {
   private static final Logger LOGGER = Logger.getLogger("IDMFLogger");
   private static final String ZOHO_ACCOUNTS_SERVERURL = "com.zoho.accounts.serverurl";
   public static final String ATOM_FEED_ENTRY_TAGNAME = "entry";
   public static final String ATOM_NAMESPACE = "http://www.w3.org/2005/Atom";
   public static final String ZB_NAMESPACE = "http://schemas.api.zoho.com/accounts/v1";
   public static final String ZB_NAMESPACE_PREFIX = "zb";
   public static final String ATOM_NAMESPACE_PREFIX = "atom";
   private static String accountsServerURL = null;
   private static int connectionTimeout = 100000;
   private static int readTimeout = 100000;
   private String domainName;
   private String authToken;

   public ZohoAPIAction(String domainName, String authToken) {
      this.domainName = domainName;
      this.authToken = authToken;
   }

   public String getDomainName() {
      return this.domainName;
   }

   public String getAuthToken() {
      return this.authToken;
   }

   public String getBaseURL() {
      return getAccountsServerURL() + "/accounts/feeds/v1/" + this.getDomainName();
   }

   public Document fetchUsers(int startIndex, int noOfResults) throws ZohoException {
      LOGGER.warning("In fetch users");
      String URL = this.getBaseURL() + "/user?start=" + startIndex + "&total=" + noOfResults;
      LOGGER.warning("In base URL : " + URL);
      String response = this.getResponse(URL, "GET", "");
      return response == null ? null : getDocument(response);
   }

   public Document getUser(String ZUID) throws ZohoException {
      String URL = this.getBaseURL() + "/user/" + ZUID;
      String response = this.getResponse(URL, "GET", "");
      return response == null ? null : getDocument(response);
   }

   public Document updateUser(String ZUID, Document document) throws ZohoException {
      String xmlString = this.convertToString(document);
      String URL = this.getBaseURL() + "/user/" + ZUID;
      String response = this.getResponse(URL, "PUT", xmlString);
      return response == null ? null : getDocument(response);
   }

   private String convertToString(Document document) {
      try {
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         DOMSource domSource = new DOMSource(document.getDocumentElement());
         StreamResult streamResult = new StreamResult(new StringWriter());
         trans.transform(domSource, streamResult);
         return streamResult.getWriter().toString();
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, null, var6);
         return null;
      }
   }

   public static void setAccountsServerURL(String accountsServerURL) {
      ZohoAPIAction.accountsServerURL = accountsServerURL;
   }

   public static String getAccountsServerURL() {
      if (accountsServerURL == null) {
         String serverURL = System.getProperty("com.zoho.accounts.serverurl");
         if (serverURL != null) {
            accountsServerURL = serverURL;
         } else {
            accountsServerURL = "https://accounts.zoho.com";
         }

         LOGGER.log(Level.INFO, "Zoho Accounts Server URL : {0}", accountsServerURL);
      }

      return accountsServerURL;
   }

   private String getResponse(String apiURL, String requestMethod, String requestContent) throws ZohoException {
      try {
         HttpURLConnection urlConnection = (HttpURLConnection)new URL(apiURL).openConnection();
         if ("PUT".equalsIgnoreCase(requestMethod)) {
            urlConnection.setRequestProperty("X-HTTP-Method-Override", "PUT");
         } else if ("DELETE".equalsIgnoreCase(requestMethod)) {
            urlConnection.setRequestProperty("X-HTTP-Method-Override", "DELETE");
         }

         urlConnection.setRequestMethod(requestMethod);
         urlConnection.setRequestProperty("Authorization", "ZohoLogin auth=" + this.authToken);
         urlConnection.setRequestProperty("X-Z-User-Agent", "ManageEngine ADSSP");
         urlConnection.setConnectTimeout(connectionTimeout);
         urlConnection.setReadTimeout(readTimeout);
         LOGGER.log(Level.FINE, "Sending request to [{0}] {1}", new Object[]{requestMethod, apiURL});
         LOGGER.log(Level.FINEST, "API URL : {0}, Request Content : {1}", new Object[]{apiURL, requestContent});
         if ("PUT".equalsIgnoreCase(requestMethod) || "POST".equalsIgnoreCase(requestMethod)) {
            urlConnection.setDoOutput(true);
            urlConnection.setDoInput(true);
            OutputStream os = urlConnection.getOutputStream();
            os.write(requestContent.getBytes());
            os.flush();
            os.close();
         }

         urlConnection.connect();
         LOGGER.log(Level.FINE, "Response Code received : {0}", urlConnection.getResponseCode());
         InputStream is = null;
         if (urlConnection.getResponseCode() == 200 || urlConnection.getResponseCode() == 201) {
            is = urlConnection.getInputStream();
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(is));

            for (String eachLine = br.readLine(); eachLine != null; eachLine = br.readLine()) {
               sb.append(eachLine);
            }

            br.close();
            is.close();
            LOGGER.log(Level.FINER, "API URL : {0}, Response Received : {1}", new Object[]{apiURL, sb});
            return sb.toString();
         }

         if ("DELETE".equalsIgnoreCase(requestMethod) && urlConnection.getResponseCode() == 204) {
            return "SUCCESS";
         }

         is = urlConnection.getErrorStream();
         StringBuilder sb = new StringBuilder();
         BufferedReader br = new BufferedReader(new InputStreamReader(is));

         for (String eachLine = br.readLine(); eachLine != null; eachLine = br.readLine()) {
            sb.append(eachLine);
         }

         br.close();
         is.close();
         String error = sb.toString();
         LOGGER.log(Level.FINER, "API URL : {0}, Error Response Received : {1}", new Object[]{apiURL, sb});
         this.throwError(error);
      } catch (IOException var10) {
         LOGGER.log(Level.WARNING, null, var10);
      }

      return null;
   }

   private String throwError(String errorMsg) throws ZohoException {
      Document document = getDocument(errorMsg);
      NodeList errorEle = document.getElementsByTagName("ZohoAPIError");
      if (errorEle.getLength() > 0) {
         Node node = errorEle.item(0);
         NodeList errorNodes = node.getChildNodes();
         if (errorNodes.getLength() > 0) {
            Node error = errorNodes.item(0);
            if (error.getNodeType() == 1) {
               Element ele = (Element)error;
               String errorCode = ele.getAttribute("code");
               throw new ZohoException(ZohoException.getErrorMessage(errorCode));
            }
         }
      }

      return null;
   }

   private static Document getDocument(String xmlString) {
      try {
         DocumentBuilder documentBuilder = CommonUtil.getSecurityDocumentBuilder();
         documentBuilder.setEntityResolver(new ZohoAPIAction.DummyEntityResolver());
         return documentBuilder.parse(new ByteArrayInputStream(xmlString.getBytes()));
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
         return null;
      }
   }

   public static String encode(String input) {
      try {
         return input == null ? "null" : URLEncoder.encode(input, "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
         return input;
      }
   }

   public static Properties getResponseAsProperties(String serverUrl, String params) {
      OutputStream os = null;
      InputStream is = null;

      Properties var6;
      try {
         HttpURLConnection urlConnection = (HttpURLConnection)new URL(serverUrl).openConnection();
         urlConnection.setDoOutput(true);
         urlConnection.setDoInput(true);
         urlConnection.setRequestMethod("POST");
         urlConnection.setConnectTimeout(connectionTimeout);
         urlConnection.setReadTimeout(readTimeout);
         urlConnection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8");
         urlConnection.setRequestProperty("X-Z-User-Agent", "ManageEngine ADSelfService");
         if (params != null) {
            os = urlConnection.getOutputStream();
            os.write(params.getBytes("UTF-8"));
            os.flush();
            os.close();
         }

         urlConnection.connect();
         is = urlConnection.getInputStream();
         Properties p = new Properties();
         p.load(is);
         is.close();
         var6 = p;
      } catch (Exception var18) {
         LOGGER.log(Level.WARNING, null, var18);
         throw new RuntimeException(var18);
      } finally {
         try {
            if (is != null) {
               is.close();
            }
         } catch (IOException var17) {
            LOGGER.log(Level.WARNING, null, var17);
         }

         try {
            if (os != null) {
               os.close();
            }
         } catch (IOException var16) {
            LOGGER.log(Level.WARNING, null, var16);
         }
      }

      return var6;
   }

   public static Properties getLinkedAccountResponse(String loginURL, String params) {
      DataOutputStream doStream = null;

      try {
         URL localURL = new URL(loginURL);
         HttpURLConnection conn = (HttpURLConnection)localURL.openConnection();
         conn.setRequestMethod("POST");
         conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8");
         conn.setDoOutput(true);
         doStream = new DataOutputStream(conn.getOutputStream());
         doStream.writeBytes(params);
         doStream.flush();
         int i = conn.getResponseCode();
         Properties props = new Properties();
         props.load(conn.getInputStream());
         BufferedReader breader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
         StringBuilder output = new StringBuilder();

         String str;
         while ((str = breader.readLine()) != null) {
            output.append(str);
         }

         breader.close();
         LOGGER.log(Level.INFO, "Linking response - ", props.toString());
         return props;
      } catch (IOException var22) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var22);
      } catch (Exception var23) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var23);
      } finally {
         try {
            doStream.close();
         } catch (Exception var21) {
            LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var21);
         }
      }

      return null;
   }

   public static boolean verifyPassword(String username, String password) throws ZohoException {
      LOGGER.log(Level.FINE, "Gonna verify password for the user : {0} with password length : {1}", new Object[]{username, password.length()});
      String loginURL = "https://accounts.zoho.com/getauthtoken/fetchtoken";
      String params = "login=" + username + "&password=" + password;
      Properties properties = getLinkedAccountResponse(loginURL, params);
      if (properties.containsKey("AUTHTOKEN") && properties != null) {
         LOGGER.log(Level.FINE, "Login success for the user : {0}", username);
         return true;
      } else {
         LOGGER.log(Level.FINE, "Login failed for the user : {0}, Response received : {1}", new Object[]{username, properties});
         String cause = properties.getProperty("ERROR");
         if (!"Account is inactive".equals(cause) && !"Account is disabled".equals(cause)) {
            throw new ZohoException(ZohoException.ErrorCode.AUTH001);
         } else {
            throw new ZohoException(ZohoException.ErrorCode.U103);
         }
      }
   }

   public static class DummyEntityResolver implements EntityResolver {
      @Override
      public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException {
         return new InputSource(new StringReader(""));
      }
   }
}
