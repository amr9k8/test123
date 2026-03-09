package com.manageengine.ads.fw.ssl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class SSLHandler {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getConnectionDetails() {
      XMLHandler serverXML = new XMLHandler("server.xml");
      return serverXML.getConnectionDetails();
   }

   public static boolean isSSLEnabled() {
      JSONObject connection = getConnectionDetails();
      return connection.optBoolean("IS_SSL_ENABLED");
   }

   public static String getClientAuthValue() {
      String authValue = null;

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         authValue = serverXML.getConnectionSettings("name", "ssl", "clientAuth");
      } catch (Exception var2) {
         out.log(Level.INFO, "", (Throwable)var2);
      }

      return authValue;
   }

   public static boolean setClientAuthValue(String clientAuthValue) {
      boolean result;
      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         result = serverXML.updateConnectionSettings("name", "ssl", "clientAuth", clientAuthValue);
         if (result) {
            serverXML.writeToFile();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
         result = false;
      }

      return result;
   }

   static void updateHTTPSPort(Long productId, int https_port) {
      try {
         String adsProductDetails = "ADSProductDetails";
         Criteria c = new Criteria(Column.getColumn(adsProductDetails, "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get(adsProductDetails, c);
         Row r = dO.getRow(adsProductDetails);
         r.set("PORT", https_port);
         r.set("PROTOCOL", "HTTPS");
         dO.updateRow(r);
         CommonUtil.getPersistence().update(dO);
         ReverseProxyHandler.updateProduct(Long.toString(productId));
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   static JSONArray getSSLToolSettings() {
      JSONArray supportedProducts = new JSONArray();

      try {
         JSONObject productDetails = new JSONObject();
         Long currentProductId = CommonUtil.getProductId();
         productDetails.put("PRODUCT_ID", currentProductId);
         productDetails.put("DISPLAY_NAME", CommonUtil.getProductDisplayName());
         productDetails.put(
            "SHOW_REVERSE_PROXY_WARNING", ReverseProxyHandler.isReverseProxyConfigured() && CommonUtil.getServerDetails().optString("PROTOCOL").equals("HTTP")
         );
         boolean currentProductFipsMode = CommonUtil.isFIPSModeEnabled();
         supportedProducts.put(productDetails);
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), currentProductId, 1);
         DataObject obj = CommonUtil.getPersistence().get(Arrays.asList("ADSProductDetails", "ADSProducts"), c);
         obj.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         if (obj.containsTable("ADSProductDetails")) {
            JSONObject centralizedSSLEnabledProduct = FeatureUtil.getFeatures("CENTRALIZED_SSL");
            JSONObject fipsEnabledProducts = FeatureUtil.getFeatures("FIPS");
            Iterator it = obj.getRows("ADSProducts");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long productId = (Long)r.get("PRODUCT_ID");
               if (CommonUtil.isProductActivated(productId)
                  && centralizedSSLEnabledProduct.has(String.valueOf(productId))
                  && centralizedSSLEnabledProduct.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED", true)) {
                  productDetails = new JSONObject();
                  productDetails.put("PRODUCT_ID", productId);
                  productDetails.put("DISPLAY_NAME", r.get("DISPLAY_NAME"));
                  productDetails.put(
                     "SHOW_REVERSE_PROXY_WARNING",
                     ReverseProxyHandler.isReverseProxyConfigured(String.valueOf(productId))
                        && CommonUtil.getADSProductDetails(CommonUtil.getProductName(productId)).optString("PROTOCOL").equals("HTTP")
                  );
                  boolean isFipsEnabled = fipsEnabledProducts.has(String.valueOf(productId))
                     && fipsEnabledProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED", false);
                  if (currentProductFipsMode == isFipsEnabled) {
                     productDetails.put("DISABLE_OPTION", false);
                  } else {
                     ADSResourceBundle rb = I18N.getInstance().getBundle();
                     productDetails.put("DISABLE_OPTION", true);
                     productDetails.put(
                        "DESCRIPTION",
                        MessageFormat.format(rb.getString("ads_admin_ssl_tool_restrict_component_selection"), CommonUtil.getProductDisplayName())
                     );
                  }

                  supportedProducts.put(productDetails);
               }
            }
         }
      } catch (Exception var13) {
         out.log(Level.INFO, " ", (Throwable)var13);
      }

      return supportedProducts;
   }

   public void applyCertificate(JSONObject requestParams, JSONArray statusArr) throws Exception {
      String[] prodsParam = requestParams.optString("PRODUCTS", null) != null ? requestParams.optString("PRODUCTS").split(",") : null;
      JSONObject parentStatus = new JSONObject();
      String currentProductId = CommonUtil.getProductId().toString();
      if (prodsParam == null || prodsParam.length < 1) {
         prodsParam = new String[]{currentProductId};
      }

      List<String> products = new ArrayList<>(Arrays.asList(prodsParam));
      File generatedFile = new File(
         SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + SSLAPI.generatedP12File.get()
      );
      if (!generatedFile.exists()) {
         out.log(Level.INFO, "Certificate file not generated");
         throw new Exception("00006030");
      } else {
         boolean isKeystoreEncryptionEnabled = requestParams.optBoolean("IS_KEYSTORE_ENCRYPT_ENABLED", false);
         File defaultP12File = new File(SSLConstants.SERVER_HOME + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_STORE_FILE);
         if (products.contains(currentProductId)) {
            products.remove(currentProductId);
            defaultP12File.renameTo(
               new File(
                  SSLConstants.SERVER_HOME
                     + File.separator
                     + "conf"
                     + File.separator
                     + "server_cert_backup_"
                     + System.currentTimeMillis()
                     + SSLConstants.DEFAULT_STORE_FILE_EXT
               )
            );
            Files.copy(generatedFile.toPath(), defaultP12File.toPath(), StandardCopyOption.REPLACE_EXISTING);
            String keystoreFile = "conf/" + SSLConstants.DEFAULT_STORE_FILE;
            String keystorePass = SSLAPI.generatedP12FilePassword.get();
            String keystoreType = SSLConstants.DEFAULT_KEYSTORE_TYPE;
            SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
            sslImpl.initalize(keystoreFile, keystorePass, keystoreType, isKeystoreEncryptionEnabled);
            sslImpl.setSSLConfiguration();
            parentStatus.put("sSTATUS", "ads.ssl_tool.message.applyCertificate.success");
            parentStatus.put("PRODUCT_ID", currentProductId);
            parentStatus.put("DISPLAY_NAME", CommonUtil.getProductDisplayName());

            try {
               CertificateUtil.verifyCommonName(SSLAPI.primaryCertCN.get(), SSLAPI.sanNames.get());
            } catch (Exception var17) {
               parentStatus.put("STATUS_MESSAGE", "ads.ssl_tool.message.cn_mismatch");
            }
         }

         Properties params = new Properties();
         params.put("CERT_CONTENT", Base64.encodeBase64URLSafeString(Files.readAllBytes(Paths.get(generatedFile.getPath()))));
         params.put("CERT_PASSWORD", Base64.encodeBase64URLSafeString(SSLAPI.generatedP12FilePassword.get().getBytes()));
         params.put("PRIMARY_CN", Base64.encodeBase64URLSafeString(SSLAPI.primaryCertCN.get().getBytes()));
         params.put("SAN_NAMES", Base64.encodeBase64URLSafeString(SSLAPI.sanNames.get().toString().getBytes()));
         params.put("IS_KEYSTORE_ENCRYPT_ENABLED", String.valueOf(isKeystoreEncryptionEnabled));

         for (String prodId : products) {
            JSONObject status = new JSONObject();

            try {
               RestAPI api = new RestAPI();
               api.execute(Long.valueOf(prodId), "APPLY_CERTIFICATE", params);
               JSONObject responseObj = api.getResponseJSON();
               if (responseObj.has("ERROR_CODE")) {
                  responseObj.put("eSTATUS", responseObj.get("STATUS_MESSAGE"));
               }

               if (responseObj.length() == 0) {
                  ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
                  responseObj.put(
                     "eSTATUS",
                     MessageFormat.format(
                        resourceBundle.getString("ads.admin.integration_settings.sync_now.connection_problem"), CommonUtil.getParentAppDisplayName()
                     )
                  );
               }

               responseObj.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(Long.valueOf(prodId)));
               statusArr.put(responseObj.put("PRODUCT_ID", prodId));
            } catch (IOException var18) {
               status.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            } catch (NullPointerException var19) {
               status.put("eSTATUS", SSLErrorHandler.getErrorObject("00006030").optString("STATUS_MESSAGE", null));
            } catch (Exception var20) {
               status = new JSONObject();
               if (var20.getMessage().contains("Connection refused")) {
                  status.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
               } else {
                  status.put("eSTATUS", SSLErrorHandler.getErrorObject("00006030").optString("STATUS_MESSAGE", null));
               }

               status.put("PRODUCT_ID", prodId);
               status.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(Long.valueOf(prodId)));
               statusArr.put(status);
            }
         }

         FileUtils.deleteQuietly(generatedFile);
         if (parentStatus.length() != 0) {
            statusArr.put(parentStatus);
         }

         if (!CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "PERSIST_ACCESS_URL")) {
            CommonUtil.deleteProductAccessURL();
         }
      }
   }

   public static JSONObject getSSLSettings(HttpServletRequest request) {
      JSONObject sslSettings = new JSONObject();

      try {
         String cn = request.getParameter("COMMON_NAME");
         sslSettings.put("COMMON_NAME", cn);
         sslSettings.put("OU", request.getParameter("ORGANIZATION_UNIT"));
         sslSettings.put("ORGANIZATION", request.getParameter("ORGANIZATION"));
         sslSettings.put("LOCALITY", request.getParameter("CITY"));
         sslSettings.put("STATE", request.getParameter("STATE"));
         sslSettings.put("COUNTRY_CODE", request.getParameter("COUNTRY_CODE"));
         sslSettings.put("PASSWORD", request.getParameter("PASSWORD"));
         String pkl = request.getParameter("PUBLIC_KEY_LENGTH");
         sslSettings.put("KEY_LENGTH", pkl != null ? pkl : 2048);
         String sanNames = request.getParameter("SAN_NAMES");
         sslSettings.put("SAN_NAMES", sanNames != null && !Objects.equals(sanNames, "") ? sanNames : cn);
         String alg = request.getParameter("SIGN_ALG");
         sslSettings.put("SIGN_ALG", alg != null ? alg : "RSA");
         String validity = request.getParameter("VALIDITY");
         sslSettings.put("VALIDITY", validity != null ? validity : 90);
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return sslSettings;
   }

   static JSONObject applyCertificate(HttpServletRequest request, String primaryCertCN, JSONArray sanNames) throws Exception {
      JSONObject status = new JSONObject();
      FileOutputStream fOut = null;

      try {
         File oldServerP12 = new File(SSLConstants.SERVER_HOME + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_STORE_FILE);
         if (oldServerP12.exists()) {
            oldServerP12.renameTo(
               new File(
                  SSLConstants.SERVER_HOME
                     + File.separator
                     + "conf"
                     + File.separator
                     + "server_cert_backup_"
                     + System.currentTimeMillis()
                     + SSLConstants.DEFAULT_STORE_FILE_EXT
               )
            );
         }

         fOut = new FileOutputStream(oldServerP12);
         fOut.write(Base64.decodeBase64(request.getParameter("CERT_CONTENT")));
         String keystoreFile = "conf/" + SSLConstants.DEFAULT_STORE_FILE;
         String keystorePass = new String(Base64.decodeBase64(request.getParameter("CERT_PASSWORD")));
         String keystoreType = SSLConstants.DEFAULT_KEYSTORE_TYPE;
         boolean isKeystoreEncryptionEnabled = "true".equalsIgnoreCase(request.getParameter("IS_KEYSTORE_ENCRYPT_ENABLED"));
         SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
         sslImpl.initalize(keystoreFile, keystorePass, keystoreType, isKeystoreEncryptionEnabled);
         sslImpl.setSSLConfiguration();
         status.put("sSTATUS", "ads.ssl_tool.message.applyCertificate.success");

         try {
            CertificateUtil.verifyCommonName(primaryCertCN, sanNames);
         } catch (Exception var21) {
            status.put("STATUS_MESSAGE", "ads.ssl_tool.message.cn_mismatch");
         }
      } catch (Exception var22) {
         out.log(Level.INFO, " ", (Throwable)var22);
         status.put("eSTATUS", SSLErrorHandler.getErrorObject(var22.getMessage()).optString("STATUS_MESSAGE", null));
      } finally {
         try {
            if (fOut != null) {
               fOut.close();
            }
         } catch (Exception var20) {
            out.log(Level.INFO, " ", (Throwable)var20);
         }
      }

      return status;
   }

   public static JSONObject restartProduct(Long productId, boolean isRequestFromParentProduct) throws Exception {
      JSONObject status = new JSONObject();
      if (!isRequestFromParentProduct && !CommonUtil.getProductId().equals(productId)) {
         Properties params = new Properties();
         params.put("PRODUCT_ID", productId);
         params.put("FROM_PARENT_PRODUCT", true);

         try {
            RestAPI api = new RestAPI();
            api.execute(productId, "SSL_RESTART", params);
            JSONObject responseObj = api.getResponseJSON();
            if (responseObj.has("ERROR_CODE")) {
               status.put("eSTATUS", "ads.ssl_tool.message.restart.failure");
            } else {
               updateHTTPSPort(productId, responseObj.getInt("HTTPS_PORT"));
               status.put("sSTATUS", "ads.ssl_tool.message.applyCertificate.success");
            }
         } catch (Exception var6) {
            out.log(Level.INFO, " ", (Throwable)var6);
            status.put("eSTATUS", "ads.ssl_tool.message.restart.failure");
         }
      } else {
         if (CommonUtil.isParentProduct() && !isRequestFromParentProduct) {
            status.put("IS_PARENT_PRODUCT", true);
         } else {
            SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
            if (!FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
               status.put("HTTPS_PORT", sslImpl.getHTTPSPortConnectionSettings());
            } else {
               int balancerPort = BalancerHandler.getConfig().optInt("PORT");
               balancerPort = balancerPort == 80 ? 443 : balancerPort;
               status.put("HTTPS_PORT", balancerPort);
            }
         }

         System.setProperty("skipSingleShutdown", "true");
         System.setProperty("skipDownTimeAlarm", "true");
         WrapperManager.restartAndReturn();
         status.put("sSTATUS", "ads.ssl_tool.message.applyCertificate.success");
      }

      return status;
   }

   static void addMETrackEntry(String columnName) throws Exception {
      String table = "ADSSSLToolTracking";
      DataObject dataObject = CommonUtil.getPersistence().get(table, (Criteria)null);
      Row row = dataObject.getRow(table);
      if (row != null) {
         row.set(columnName, (Long)row.get(columnName) + 1L);
         dataObject.updateRow(row);
      } else {
         row = new Row(table);
         row.set(columnName, 1L);
         dataObject.addRow(row);
      }

      CommonUtil.getPersistence().update(dataObject);
   }
}
