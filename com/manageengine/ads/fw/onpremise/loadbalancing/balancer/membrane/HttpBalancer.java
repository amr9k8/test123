package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterException;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.XMLHandler;
import com.predic8.membrane.core.HttpRouter;
import com.predic8.membrane.core.RuleManager.RuleDefinitionSource;
import com.predic8.membrane.core.config.Path;
import com.predic8.membrane.core.config.security.KeyStore;
import com.predic8.membrane.core.config.security.SSLParser;
import com.predic8.membrane.core.interceptor.ThrottleInterceptor;
import com.predic8.membrane.core.interceptor.balancer.Balancer;
import com.predic8.membrane.core.interceptor.balancer.BalancerUtil;
import com.predic8.membrane.core.interceptor.balancer.Cluster;
import com.predic8.membrane.core.interceptor.balancer.Node;
import com.predic8.membrane.core.interceptor.balancer.Session;
import com.predic8.membrane.core.rules.ServiceProxy;
import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLServerSocketFactory;
import org.json.JSONObject;

public class HttpBalancer implements com.manageengine.ads.fw.onpremise.loadbalancing.balancer.Balancer {
   private static HttpRouter router = null;
   private static ADSLoadBalancingInterceptor balancingInterceptor = null;
   private static ADSJSESSIONIDExtractor extractor = null;
   private static Logger logger = Logger.getLogger("LBLogger");

   @Override
   public void init() throws Exception {
      JSONObject config = BalancerHandler.getConfig();
      ServiceProxy sp = new ServiceProxy();
      String prot = config.optString("PROTOCOL", "http");
      int port = config.getInt("PORT");
      boolean isSSLEnabled = config.optString("PROTOCOL", "http").equalsIgnoreCase("https");
      int maxThreads = Integer.parseInt(ClusterUtil.getClusterParam("BALANCER_MAX_THREADS", "200"));
      String host = config.optString("IP", "*");

      try {
         if (!InetAddress.getByName(host).getHostAddress().equalsIgnoreCase(host)) {
            host = "*";
            sp.setHost(host);
         } else {
            sp.setIp(host);
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, "", (Throwable)var22);
      }

      sp.setMethod("*");
      sp.setPort(port);
      sp.setPath(new Path(true, ".*"));
      if (isSSLEnabled) {
         SSLParser sslParser = this.getSslParser();
         sp.setSslInboundParser(sslParser);
      }

      balancingInterceptor = new ADSLoadBalancingInterceptor(isSSLEnabled);
      Balancer balancer = new Balancer();
      Cluster cluster = new Cluster();
      extractor = new ADSJSESSIONIDExtractor();
      List<Node> nodes = new ArrayList<>();
      List<Cluster> clusters = new ArrayList<>();
      List<Balancer> balancers = new ArrayList<>();
      List<Map<String, Object>> nodeDetails = ClusterUtil.getAllNodeDetails();

      for (int i = 0; i < nodeDetails.size(); i++) {
         Map<String, Object> temp = nodeDetails.get(i);
         String status = (String)temp.get("STATUS");
         if (status != null && status.equals("ACTIVE")) {
            String nodeHost = (String)temp.get("NODE_IP");
            int nodePort = (Integer)temp.get("NODE_PORT");
            String protocol = (String)temp.get("NODE_PROTOCOL");
            if (prot.equalsIgnoreCase("http") && protocol.equalsIgnoreCase("https")) {
               extractor = null;
               balancingInterceptor = null;
               BalancerHandler.updateStatus();
               throw new ClusterException("ads.clustering.balancer.use_https_for_balancer");
            }

            Node node = new Node(nodeHost, nodePort);
            nodes.add(node);
         }
      }

      cluster.setNodes(nodes);
      clusters.add(cluster);
      balancer.setClusters(clusters);
      balancers.add(balancer);
      balancingInterceptor.setClustersFromSpring(balancers);
      balancingInterceptor.setSessionIdExtractor(extractor);
      balancingInterceptor.setCustomStrategy(this.getCustomStrategyClass());
      balancingInterceptor.updateCustomStrategyValues();
      balancingInterceptor.setFailOver(!ClusterUtil.getClusterParam("DENY_FAIL_OVER", Boolean.FALSE));
      ThrottleInterceptor throttleInterceptor = new ThrottleInterceptor();
      throttleInterceptor.setMaxThreads(maxThreads);
      sp.getInterceptors().add(balancingInterceptor);
      sp.getInterceptors().add(throttleInterceptor);
      router = new HttpRouter();
      router.getTransport().setForceSocketCloseOnHotDeployAfter(100);

      try {
         router.getRuleManager().addProxy(sp, RuleDefinitionSource.MANUAL);
         router.setHotDeploy(false);
         ClusterUtil.setClusterParam("BALANCER_ACCESS_URL", config.optString("PROTOCOL", null) + "://" + config.optString("IP", null) + ":" + port);
      } catch (Exception var21) {
         logger.log(Level.INFO, "Error in starting balancer HttpBalancer.start ..", (Throwable)var21);
      }
   }

   private SSLParser getSslParser() {
      SSLInterface ssl = null;

      try {
         ssl = ADSObjectBuilder.getInstance().getSSLImpl();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error in getting ads ssl implementation", (Throwable)var3);
      }

      SSLParser sslParser = new SSLParser();
      sslParser.setKeyStore(new KeyStore());
      if (ssl != null && ssl.isSSLEnabled()) {
         sslParser.getKeyStore().setLocation(System.getProperty("server.home") + File.separator + ssl.getKeystoreFile());
         sslParser.getKeyStore().setKeyPassword(ssl.getKeystorePass());
         this.setConnectorDetails(sslParser);
      } else {
         sslParser.getKeyStore().setLocation(System.getProperty("server.home") + File.separator + "conf" + File.separator + "server.keystore");
         sslParser.getKeyStore().setKeyPassword("adventnet");
      }

      return sslParser;
   }

   private void setConnectorDetails(SSLParser sslParser) {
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
                  logger.log(Level.INFO, "ReverseProxyProvider unsupported Cipher : " + cipher);
               }
            }

            if (allowedCiphers != null) {
               sslParser.setCiphers(allowedCiphers);
            }
         }

         if (protocol != null) {
            sslParser.setProtocol(protocol);
         }

         if (enabledProtocols != null) {
            sslParser.setProtocols(enabledProtocols);
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in ReverseProxyProvider.setSSLConnectorDetails()", (Throwable)var13);
      }
   }

   @Override
   public synchronized void start() throws Exception {
      if (!this.isRunning()) {
         BalancerHandler.preCheck();
         this.init();
         router.start();
         BalancerHandler.updateStatus();
      }
   }

   @Override
   public synchronized void stop() {
      if (router != null && router.isRunning()) {
         router.stop();
         balancingInterceptor = null;
         extractor = null;
      }

      BalancerHandler.updateStatus();
   }

   @Override
   public synchronized void reload() {
      try {
         BalancerHandler.preCheck();
         if (router != null && router.isRunning()) {
            List<Cluster> clusters = BalancerUtil.collectClusters(router);
            Cluster cluster = clusters.get(0);
            List<Map<String, Object>> nodeDetails = ClusterUtil.getAllNodeDetails();
            List<String> configuredNodes = new ArrayList<>();

            for (int i = 0; i < nodeDetails.size(); i++) {
               Map<String, Object> temp = nodeDetails.get(i);
               String status = (String)temp.get("STATUS");
               String host = (String)temp.get("NODE_IP");
               int nodePort = (Integer)temp.get("NODE_PORT");
               Node node = new Node(host, nodePort);
               if (!cluster.getNodes().contains(node)) {
                  cluster.getNodes().add(node);
               }

               if ("INACTIVE".equals(status)) {
                  cluster.nodeDown(node);
               } else if ("ACTIVE".equals(status)) {
                  cluster.nodeUp(node);
               }

               configuredNodes.add(host);
            }

            List<Node> allAvailableNodes = cluster.getAllNodes(-1L);
            List<Node> nodesToBeRemoved = new ArrayList<>();
            if (allAvailableNodes != null) {
               for (Node nodex : allAvailableNodes) {
                  if (!configuredNodes.contains(nodex.getHost())) {
                     nodesToBeRemoved.add(nodex);
                  }
               }
            }

            for (Node nodexx : nodesToBeRemoved) {
               cluster.removeNode(nodexx);
               List<Session> sessionsByNode = cluster.getSessionsByNode(nodexx);
               if (sessionsByNode != null) {
                  for (Session session : sessionsByNode) {
                     cluster.getSessions().remove(session);
                  }
               }
            }

            balancingInterceptor.updateCustomStrategyValues();
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Error in HttpBalancer refresh nodes..", (Throwable)var12);
      }
   }

   @Override
   public boolean isRunning() {
      return router != null && router.isRunning();
   }

   @Override
   public synchronized void restart() throws Exception {
      if (this.isRunning()) {
         this.stop();
      }

      this.start();
   }

   public static String getStickyCookieName() {
      return extractor != null ? extractor.getStickyCookieName() : "";
   }

   public ADSCustomDispatchStrategy getCustomStrategyClass() {
      try {
         return ADSObjectBuilder.getInstance().getClusterCustomDispatchStrategyListenerImpl();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in fetching cutomStrategyClass..", (Throwable)var2);
         return null;
      }
   }
}
