package com.manageengine.ads.fw.reverseproxy;

import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.XMLHandler;
import com.predic8.membrane.core.HttpRouter;
import com.predic8.membrane.core.RuleManager.RuleDefinitionSource;
import com.predic8.membrane.core.config.Path;
import com.predic8.membrane.core.config.security.KeyStore;
import com.predic8.membrane.core.config.security.SSLParser;
import com.predic8.membrane.core.interceptor.Interceptor;
import com.predic8.membrane.core.rules.ServiceProxy;
import com.predic8.membrane.core.rules.AbstractServiceProxy.Target;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLServerSocketFactory;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReverseProxyProvider implements ReverseProxyConstants {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static HashMap<String, HttpRouter> configRouterMap = new HashMap<>();
   private static HashMap<String, HttpRouter> redirectRouterMap = new HashMap<>();
   private static HashMap<String, HashMap<String, String>> urlMap = new HashMap<>();
   private static HashMap<String, String> configidVSURL = new HashMap<>();

   public static JSONObject start(JSONObject config) throws Exception {
      JSONObject result = new JSONObject();

      try {
         String configId = config.optString("CONFIG_ID", null);
         Boolean isContextBased = config.getBoolean("IS_CONTEXT_BASED");
         if (configRouterMap.containsKey(configId)) {
            HttpRouter router = configRouterMap.get(configId);
            if (router.isRunning()) {
               router.shutdown();
            }
         }

         if (isContextBased) {
            startContextBasedReverseProxy(config);
         } else {
            startPortBasedReverseProxy(config);
         }

         result.put("STATUS", "SUCCESS");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.start_server_success");
      } catch (Exception var5) {
         result.put("STATUS", "ERROR");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.start_server_error");
      }

      return result;
   }

   private static void startContextBasedReverseProxy(JSONObject config) throws Exception {
      try {
         String configId = config.optString("CONFIG_ID", null);
         JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");
         ServiceProxy serviceProxy = getServiceProxy(config);
         ContextBasedInterceptor interceptor = new ContextBasedInterceptor();
         WebSocketProxyInterceptor socketInterceptor = new WebSocketProxyInterceptor();
         HashMap<String, String> contextProductMap = new HashMap<>();
         HashMap<String, String> contextVsProductContext = new HashMap<>();
         HashMap<String, String> urlVsContext = new HashMap<>();

         for (int i = 0; i < productConfigArray.length(); i++) {
            JSONObject productConfig = productConfigArray.getJSONObject(i);
            String productName = productConfig.optString("PRODUCT_NAME");
            ReverseProxyHandler.removeReverseProxyTags(productName, "ContextBase");
            if (productConfig.has("IS_ENABLED") && productConfig.getBoolean("IS_ENABLED")) {
               String path = productConfig.optString("PROTOCOL").toLowerCase()
                  + "://"
                  + productConfig.optString("HOST", null)
                  + ":"
                  + productConfig.getInt("PORT");
               String context = "/" + productConfig.optString("CONTEXT", null);
               contextProductMap.put(context, path);
               String productContext = productConfig.optString("PRODUCT_CONTEXT", null);
               contextVsProductContext.put(context, StringUtil.isNullOrEmpty(productContext) ? "" : "/" + productContext);

               for (String accessHost : ProductAccessHostHandler.getAllHosts(CommonUtil.getProductId(productName))) {
                  path = productConfig.optString("PROTOCOL").toLowerCase() + "://" + accessHost + ":" + productConfig.getInt("PORT");
                  urlVsContext.put(path, context);
               }
            }
         }

         interceptor.setContextVSProduct(contextProductMap);
         interceptor.setContextVsProductContext(contextVsProductContext);
         socketInterceptor.setContext(contextProductMap);
         interceptor.setURLVSContext(urlVsContext);
         serviceProxy.getInterceptors().add(socketInterceptor);
         serviceProxy.getInterceptors().add(interceptor);
         HttpRouter router = new HttpRouter();
         router.getRuleManager().addProxy(serviceProxy, RuleDefinitionSource.MANUAL);
         router.setHotDeploy(false);
         router.start();
         configRouterMap.put(configId, router);
         if (config.optString("PROTOCOL").equalsIgnoreCase("HTTPS") && config.getInt("PORT") == 443) {
            httpsRedirect(config);
         }

         ReverseProxyHandler.resetIntegratedProductsConfigured();
         IntegrationUtil.resetProductsDetailsCache();
      } catch (Exception var18) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider:startSingleReverseProxy()" + var18.getMessage());
         throw var18;
      }
   }

   private static ServiceProxy getServiceProxy(JSONObject config) throws Exception {
      try {
         JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");
         String targetHost = productConfigArray.getJSONObject(0).optString("HOST", null);
         int targetPort = productConfigArray.getJSONObject(0).getInt("PORT");
         return getServiceProxy(config, targetHost, targetPort);
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider:getServiceProxy(config)" + var4.getMessage());
         throw var4;
      }
   }

   public static ServiceProxy getServiceProxy(JSONObject config, String targetHost, int targetPort) throws Exception {
      try {
         ServiceProxy serviceProxy = new ServiceProxy();
         serviceProxy.setPort(config.getInt("PORT"));
         serviceProxy.setMethod("*");
         serviceProxy.setPath(new Path(true, ".*"));
         Target target = new Target(targetHost, targetPort);
         serviceProxy.setTarget(target);
         SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
         if (config.optString("PROTOCOL").equalsIgnoreCase("https")) {
            SSLParser parser = new SSLParser();
            parser.setKeyStore(new KeyStore());
            if (config.has("KEYSTORE_PATH")) {
               parser.getKeyStore().setLocation(System.getProperty("server.home") + config.optString("KEYSTORE_PATH", null));
               parser.getKeyStore().setKeyPassword(config.optString("KEYSTORE_PASSWORD", null));
            } else if (sslImpl.isSSLEnabled()) {
               parser.getKeyStore().setLocation(System.getProperty("server.home") + File.separator + sslImpl.getKeystoreFile());
               parser.getKeyStore().setKeyPassword(sslImpl.getKeystorePass());
               parser.getKeyStore().setType(sslImpl.getKeystoreType());
               setSSLConnectorDetails(parser);
            } else {
               parser.getKeyStore().setLocation(System.getProperty("server.home") + "/conf/server.keystore");
               parser.getKeyStore().setKeyPassword("adventnet");
            }

            serviceProxy.setSslInboundParser(parser);
         }

         return serviceProxy;
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider:getServiceProxy()" + var7.getMessage());
         throw var7;
      }
   }

   private static void startPortBasedReverseProxy(JSONObject config) throws Exception {
      try {
         String configId = config.optString("CONFIG_ID", null);
         JSONObject productConfig = config.getJSONArray("PRODUCT_CONFIG").getJSONObject(0);
         String targetProtocol = productConfig.optString("PROTOCOL").toLowerCase();
         String targetHost = productConfig.optString("HOST", null);
         int targetPort = productConfig.getInt("PORT");
         String productName = productConfig.optString("PRODUCT_NAME");
         ReverseProxyHandler.removeReverseProxyTags(productName, "PortBase");
         String targetURL = targetProtocol + "://" + targetHost + ":" + targetPort;
         HashMap<String, String> configDetails = new HashMap<>();
         configDetails.put("PROTOCOL", config.optString("PROTOCOL", null));
         configDetails.put("PORT", config.get("PORT").toString());
         urlMap.put(targetURL, configDetails);

         for (String accessHost : ProductAccessHostHandler.getAllHosts(CommonUtil.getProductId(productName))) {
            String url = targetProtocol + "://" + accessHost + ":" + targetPort;
            urlMap.put(url, configDetails);
         }

         configidVSURL.put(configId, targetURL);
         ServiceProxy serviceProxy = getServiceProxy(config);
         ReverseProxyInterceptor interceptor = new ReverseProxyInterceptor();
         WebSocketProxyInterceptor socketInterceptor = new WebSocketProxyInterceptor();
         interceptor.setTarget(targetURL);
         interceptor.setURLMap(urlMap);
         serviceProxy.getInterceptors().add(interceptor);
         serviceProxy.getInterceptors().add(socketInterceptor);
         HttpRouter router = new HttpRouter();
         router.getRuleManager().addProxy(serviceProxy, RuleDefinitionSource.MANUAL);
         router.setHotDeploy(false);
         router.start();
         configRouterMap.put(configId, router);
         if (config.optString("PROTOCOL").equalsIgnoreCase("HTTPS") && config.getInt("PORT") == 443) {
            httpsRedirect(config);
         }

         ReverseProxyHandler.resetIntegratedProductsConfigured();
         IntegrationUtil.resetProductsDetailsCache();
      } catch (Exception var14) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider:startReverseProxy()" + var14.getMessage());
         throw var14;
      }
   }

   public static void httpsRedirect(JSONObject config) {
      try {
         HttpsRedirectInterceptor httpsRedirectInterceptor = new HttpsRedirectInterceptor();
         config.put("PROTOCOL", "HTTP");
         config.put("PORT", 80);
         ServiceProxy serviceProxy = getServiceProxy(config);
         serviceProxy.getInterceptors().add(httpsRedirectInterceptor);
         HttpRouter router = new HttpRouter();
         router.getRuleManager().addProxy(serviceProxy, RuleDefinitionSource.MANUAL);
         router.setHotDeploy(false);
         router.start();
         String configId = config.optString("CONFIG_ID", null);
         redirectRouterMap.put(configId, router);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider:httpsRedirect()" + var5.getMessage());
      }
   }

   public static boolean stop(String configId) {
      try {
         if (configRouterMap.containsKey(configId)) {
            HttpRouter router = configRouterMap.get(configId);
            router.shutdown();
            configRouterMap.remove(configId);
            String url = configidVSURL.get(configId);
            urlMap.remove(url);
         }

         if (redirectRouterMap.containsKey(configId)) {
            HttpRouter router = redirectRouterMap.get(configId);
            router.shutdown();
            redirectRouterMap.remove(configId);
         }

         return true;
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider.stop()" + var3.getMessage());
         return false;
      }
   }

   public static boolean isRunning(String configId) {
      return configRouterMap.containsKey(configId) ? configRouterMap.get(configId).isRunning() : false;
   }

   public static void removeProductContext(String configId, String context) {
      try {
         if (configRouterMap.containsKey(configId)) {
            HttpRouter router = configRouterMap.get(configId);
            ServiceProxy serviceProxy = (ServiceProxy)router.getRuleManager().getRules().get(0);
            List<Interceptor> interceptors = serviceProxy.getInterceptors();

            for (int i = 0; i < interceptors.size(); i++) {
               if (interceptors.get(i) instanceof ContextBasedInterceptor) {
                  ContextBasedInterceptor interceptor = (ContextBasedInterceptor)interceptors.get(i);
                  interceptor.removeContext("/" + context);
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider.removeProductContext()", (Throwable)var7);
      }
   }

   public static void updateProductContext(String configId, String context, JSONObject productDetails) {
      try {
         if (configRouterMap.containsKey(configId)) {
            HttpRouter router = configRouterMap.get(configId);
            ServiceProxy serviceProxy = (ServiceProxy)router.getRuleManager().getRules().get(0);
            List<Interceptor> interceptors = serviceProxy.getInterceptors();

            for (int i = 0; i < interceptors.size(); i++) {
               if (interceptors.get(i) instanceof ContextBasedInterceptor) {
                  ContextBasedInterceptor interceptor = (ContextBasedInterceptor)interceptors.get(i);
                  String productURL = productDetails.optString("PROTOCOL").toLowerCase()
                     + "://"
                     + productDetails.optString("HOST", null)
                     + ":"
                     + productDetails.getInt("PORT");
                  interceptor.updateContext("/" + context, productURL);
                  ArrayList<String> accessHosts = ProductAccessHostHandler.getAllHosts(CommonUtil.getProductId(productDetails.optString("PRODUCT_NAME")));
                  HashMap<String, String> urlVsContext = new HashMap<>();

                  for (String accessHost : accessHosts) {
                     String path = productDetails.optString("PROTOCOL").toLowerCase() + "://" + accessHost + ":" + productDetails.getInt("PORT");
                     urlVsContext.put(path, context);
                  }

                  interceptor.setURLVSContext(urlVsContext);
               }
            }
         }
      } catch (Exception var14) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider.updateProductContext()", (Throwable)var14);
      }
   }

   private static void setSSLConnectorDetails(SSLParser parser) {
      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         String protocol = serverXML.getConnectionSettings("name", "SSL", "sslProtocol");
         String enabledProtocols = serverXML.getConnectionSettings("name", "SSL", "sslEnabledProtocols");
         String connectorCiphers = serverXML.getConnectionSettings("name", "SSL", "ciphers");
         String allowedCiphers = null;
         if (connectorCiphers != null) {
            SSLServerSocketFactory ssf = (SSLServerSocketFactory)SSLServerSocketFactory.getDefault();
            List<String> cipherList = Arrays.asList(ssf.getSupportedCipherSuites());

            for (String cipher : connectorCiphers.split(",")) {
               if (cipherList.contains(cipher)) {
                  allowedCiphers = allowedCiphers == null ? cipher : allowedCiphers + "," + cipher;
               } else {
                  out.log(Level.INFO, "ReverseProxyProvider unsupported Cipher : " + cipher);
               }
            }

            if (allowedCiphers != null) {
               parser.setCiphers(allowedCiphers);
            }
         }

         if (protocol != null) {
            parser.setProtocol(protocol);
         }

         if (enabledProtocols != null) {
            parser.setProtocols(enabledProtocols);
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in ReverseProxyProvider.setSSLConnectorDetails()", (Throwable)var12);
      }
   }
}
