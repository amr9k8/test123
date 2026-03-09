package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.interceptor.balancer.Balancer;
import com.predic8.membrane.core.interceptor.balancer.Cluster;
import com.predic8.membrane.core.interceptor.balancer.LoadBalancingInterceptor;
import com.predic8.membrane.core.interceptor.balancer.Node;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import org.joda.time.DateTime;

public class NodeOnlineChecker extends com.predic8.membrane.core.interceptor.balancer.NodeOnlineChecker {
   private static Logger log = Logger.getLogger(NodeOnlineChecker.BadNode.class.getName());
   LoadBalancingInterceptor lbi;
   ConcurrentHashMap<String, NodeOnlineChecker.BadNode> badNodesForDestinations = new ConcurrentHashMap<>();
   HashSet<NodeOnlineChecker.BadNode> offlineNodes = new HashSet<>();
   private int retryTimeInSeconds = -1;
   private int nodeCounterLimit5XX = 10;
   private int pingTimeoutInSeconds = 1;
   private DateTime lastCheck = DateTime.now();
   boolean isSSLEnabled = false;

   public int getPingTimeoutInSeconds() {
      return this.pingTimeoutInSeconds;
   }

   public void setPingTimeoutInSeconds(int pingTimeoutInSeconds) {
      this.pingTimeoutInSeconds = pingTimeoutInSeconds;
   }

   public void handle(Exchange exc) {
      if (exc.getNodeExceptions() != null) {
         for (int i = 0; i < exc.getDestinations().size(); i++) {
            if (exc.getNodeExceptions()[i] != null) {
               log.log(Level.INFO, "Exception ", (Throwable)exc.getNodeExceptions()[i]);
               this.handleNodeException(exc, i);
            }
         }
      }

      if (exc.getNodeStatusCodes() != null) {
         for (int ix = 0; ix < exc.getDestinations().size(); ix++) {
            if (exc.getNodeStatusCodes()[ix] != 0) {
               int status = exc.getNodeStatusCodes()[ix];
               if (status >= 400 && status < 600) {
                  log.info("NodeOnlineChecker Error Code : " + status);
               }
            }
         }
      }
   }

   public void handleNodeBadStatusCode(Exchange exc, int destination) {
      int statuscode = exc.getNodeStatusCodes()[destination];
      String destinationString = this.getDestinationAsString(exc, destination);
      if (statuscode < 500) {
         this.badNodesForDestinations.remove(destinationString);
      } else if (statuscode >= 500) {
         if (!this.badNodesForDestinations.containsKey(destinationString)) {
            this.badNodesForDestinations.put(destinationString, new NodeOnlineChecker.BadNode(this.getNodeFromExchange(exc, destination)));
         }

         int currentFails = this.badNodesForDestinations.get(destinationString).getFailsOn5XX().incrementAndGet();
         if (currentFails > this.nodeCounterLimit5XX) {
            this.setNodeDown(exc, destination);
         }
      }
   }

   public Node getNodeFromExchange(Exchange exc, int destination) {
      URL destUrl = this.getUrlObjectFromDestination(exc, destination);
      return new Node(destUrl.getHost(), destUrl.getPort());
   }

   private URL getUrlObjectFromDestination(Exchange exc, int destination) {
      String url = this.getDestinationAsString(exc, destination);
      URL u = null;

      try {
         u = new URL(url);
      } catch (MalformedURLException var6) {
      }

      return u;
   }

   public void handleNodeException(Exchange exc, int destination) {
      Balancer balancer = this.getLbi().getClusterManager();
      List<String> nodes = (List<String>)exc.getProperty("DESTINATIONS");
      if (nodes == null || nodes.size() > 1) {
         if (nodes != null) {
            exc.getDestinations().clear();

            for (int i = 0; i < nodes.size(); i++) {
               exc.getDestinations().add(nodes.get(i));
            }
         }

         this.badNodesForDestinations
            .put(this.getDestinationAsString(exc, destination), new NodeOnlineChecker.BadNode(this.getNodeFromExchange(exc, destination)));
         this.setNodeDown(exc, destination);
      }
   }

   public String getDestinationAsString(Exchange exc, int destination) {
      return (String)exc.getDestinations().get(destination);
   }

   public void setNodeDown(Exchange exc, int destination) {
      String destinationAsString = this.getDestinationAsString(exc, destination);
      NodeOnlineChecker.BadNode bad = this.badNodesForDestinations.get(destinationAsString);
      synchronized (this.offlineNodes) {
         for (Cluster cl : this.lbi.getClusterManager().getClusters()) {
            Node node = bad.getNode();
            if (cl.getNodes().contains(node)) {
               cl.nodeDown(node);
               bad.getNodeClusters().add(cl);
            }
         }

         this.offlineNodes.add(bad);
      }

      log.info("Node down: " + destinationAsString);
   }

   public void putNodesBackUp() {
      if (this.retryTimeInSeconds >= 0) {
         log.info("Node up retry time " + this.retryTimeInSeconds);
         if (this.retryTimeInSeconds <= 0 || !DateTime.now().isBefore(this.lastCheck.plusSeconds(this.retryTimeInSeconds))) {
            log.info("Going to ping offline nodes");

            for (NodeOnlineChecker.BadNode node : this.pingOfflineNodes()) {
               this.putNodeUp(node);
            }
         }
      }
   }

   private void putNodeUp(NodeOnlineChecker.BadNode node) {
      for (Cluster cl : node.getNodeClusters()) {
         cl.nodeUp(node.getNode());
      }

      this.offlineNodes.remove(node);
      log.info("Node up: " + node.getNode().getHost() + ":" + node.getNode().getPort());
   }

   private List<NodeOnlineChecker.BadNode> pingOfflineNodes() {
      ArrayList<NodeOnlineChecker.BadNode> onlineNodes = new ArrayList<>();

      for (NodeOnlineChecker.BadNode node : this.offlineNodes) {
         URL url = null;

         try {
            url = new URL(this.isSSLEnabled ? "https" : "http", node.getNode().getHost(), node.getNode().getPort(), "");
         } catch (MalformedURLException var10) {
            continue;
         }

         try {
            HttpURLConnection urlConn = (HttpURLConnection)url.openConnection();
            if (this.isSSLEnabled) {
               HttpsURLConnection httpsURLConnection = (HttpsURLConnection)urlConn;
               SSLContext sc = SSLContext.getInstance("SSL");
               HostnameVerifier hostVerifier = new HostnameVerifier() {
                  @Override
                  public boolean verify(String s, SSLSession sslSession) {
                     return true;
                  }
               };
               sc.init(null, ADSURLConnection.getADSTrustManager(), new SecureRandom());
               httpsURLConnection.setSSLSocketFactory(sc.getSocketFactory());
               httpsURLConnection.setHostnameVerifier(hostVerifier);
               httpsURLConnection.setConnectTimeout(this.pingTimeoutInSeconds * 1000);
               httpsURLConnection.connect();
               if (urlConn.getResponseCode() >= 100 && urlConn.getResponseCode() < 600) {
                  onlineNodes.add(node);
               }
            } else {
               urlConn.setConnectTimeout(this.pingTimeoutInSeconds * 1000);
               urlConn.connect();
               if (urlConn.getResponseCode() >= 100 && urlConn.getResponseCode() < 600) {
                  onlineNodes.add(node);
               }
            }
         } catch (Exception var9) {
            log.log(Level.INFO, "", (Throwable)var9);
         }
      }

      return onlineNodes;
   }

   public LoadBalancingInterceptor getLbi() {
      return this.lbi;
   }

   public void setLbi(LoadBalancingInterceptor lbi) {
      this.lbi = lbi;
   }

   public int getRetryTimeInSeconds() {
      return this.retryTimeInSeconds;
   }

   public void setRetryTimeInSeconds(int retryTimeInSeconds) {
      this.retryTimeInSeconds = retryTimeInSeconds;
   }

   public int getNodeCounterLimit5XX() {
      return this.nodeCounterLimit5XX;
   }

   public void setNodeCounterLimit5XX(int nodeCounterLimit5XX) {
      this.nodeCounterLimit5XX = nodeCounterLimit5XX;
   }

   public void setSSLEnabled(boolean isSSLEnabled) {
      this.isSSLEnabled = isSSLEnabled;
   }

   private class BadNode {
      private Node node;
      private AtomicInteger failsOn5XX = new AtomicInteger(0);
      private HashSet<Cluster> nodeClusters = new HashSet<>();

      public BadNode(Node node) {
         this.node = node;
      }

      public Node getNode() {
         return this.node;
      }

      public void setNode(Node node) {
         this.node = node;
      }

      public AtomicInteger getFailsOn5XX() {
         return this.failsOn5XX;
      }

      public void setFailsOn5XX(AtomicInteger failsOn5XX) {
         this.failsOn5XX = failsOn5XX;
      }

      public HashSet<Cluster> getNodeClusters() {
         return this.nodeClusters;
      }

      public void setNodeClusters(HashSet<Cluster> nodeClusters) {
         this.nodeClusters = nodeClusters;
      }

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else if (o != null && this.getClass() == o.getClass()) {
            NodeOnlineChecker.BadNode badNode = (NodeOnlineChecker.BadNode)o;
            return this.node.equals(badNode.node);
         } else {
            return false;
         }
      }

      @Override
      public int hashCode() {
         return this.node.hashCode();
      }
   }
}
