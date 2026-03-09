package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.predic8.membrane.core.config.security.SSLParser;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.http.Header;
import com.predic8.membrane.core.http.HeaderField;
import com.predic8.membrane.core.http.Message;
import com.predic8.membrane.core.http.Request;
import com.predic8.membrane.core.http.Response;
import com.predic8.membrane.core.interceptor.Outcome;
import com.predic8.membrane.core.interceptor.balancer.BalancerUtil;
import com.predic8.membrane.core.interceptor.balancer.EmptyNodeListException;
import com.predic8.membrane.core.interceptor.balancer.LoadBalancingInterceptor;
import com.predic8.membrane.core.interceptor.balancer.Node;
import com.predic8.membrane.core.interceptor.balancer.Session;
import com.predic8.membrane.core.transport.ssl.StaticSSLContext;
import java.net.Socket;
import java.net.URL;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;

public class ADSLoadBalancingInterceptor extends LoadBalancingInterceptor {
   protected static Logger logger = Logger.getLogger("LBLogger");
   protected StaticSSLContext sslContext;
   protected boolean isSSLEnabled;
   protected ADSCustomDispatchStrategy customStrategy = new ADSCustomDispatchStrategy();

   public ADSLoadBalancingInterceptor(boolean isSSLEnabled) {
      NodeOnlineChecker checker = new NodeOnlineChecker();
      checker.setSSLEnabled(isSSLEnabled);
      checker.setRetryTimeInSeconds(2);
      super.setNodeOnlineChecker(checker);
      this.initSSLContext();
      this.isSSLEnabled = isSSLEnabled;
   }

   public Outcome handleRequest(Exchange exc) throws Exception {
      if (exc.getRequest().isCONNECTRequest()) {
         exc.setResponse(Response.forbidden("Unsupported Request").build());
         return Outcome.ABORT;
      } else {
         this.addBalancerHeaders(exc);
         if (super.getNodeOnlineChecker() != null) {
            exc.setProperty("TRACK_NODE_STATUS", true);
            super.getNodeOnlineChecker().putNodesBackUp();
         }

         Node dispatchedNode;
         try {
            dispatchedNode = this.getDispatchedNode(exc);
            if (dispatchedNode == null && super.isFailOver()) {
               dispatchedNode = this.getDispatchedNode(exc.getRequest());
            }
         } catch (EmptyNodeListException var4) {
            logger.log(Level.SEVERE, "No Node found.");
            exc.setResponse(Response.internalServerError().build());
            return Outcome.ABORT;
         }

         dispatchedNode.incCounter();
         dispatchedNode.addThread();
         exc.setProperty("dispatchedNode", dispatchedNode);
         exc.setOriginalRequestUri(dispatchedNode.getDestinationURL(exc));
         exc.getDestinations().clear();
         exc.getDestinations().add(dispatchedNode.getDestinationURL(exc));
         this.setFailOverNodes(exc, dispatchedNode);
         if (this.isSSLEnabled) {
            exc.setProperty("SSL_CONTEXT", this.sslContext);
         }

         exc.setProperty("DESTINATIONS", new ArrayList(exc.getDestinations()));
         return Outcome.CONTINUE;
      }
   }

   public Outcome handleResponse(Exchange exc) throws Exception {
      Response response = exc.getResponse();
      Request request = exc.getRequest();
      String adsLBSessionId = request.getHeader().getFirstCookie(HttpBalancer.getStickyCookieName());
      Node dispatchedNode = (Node)exc.getProperty("dispatchedNode");
      if (adsLBSessionId == null) {
         adsLBSessionId = UUID.randomUUID().toString().replace("-", "") + "." + dispatchedNode.getHost() + "." + dispatchedNode.getPort();
         response.getHeader()
            .add(
               "Set-Cookie",
               HttpBalancer.getStickyCookieName()
                  + "="
                  + adsLBSessionId
                  + ";path=/;HttpOnly"
                  + (this.isSSLEnabled && CommonUtil.isSecureCookieEnabled() ? "; secure;" : "")
            );
         this.getClusterManager().addSession2Cluster(adsLBSessionId, BalancerUtil.getSingleClusterNameOrDefault(this.getClusterManager()), dispatchedNode);
      }

      this.customStrategy.handleResponse(this, exc);
      String url = "";

      try {
         url = new URL(exc.getOriginalRequestUri()).getPath();
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error parsing url");
      }

      logger.log(
         Level.INFO, "Request dispatched to node : {0} Req URI : {1}} IP Address : {2}", new Object[]{dispatchedNode.toString(), url, exc.getRemoteAddrIp()}
      );
      return super.handleResponse(exc);
   }

   private Node getDispatchedNode(Message msg) throws Exception {
      String sessionId = this.getSessionId(msg);
      if (sessionId == null) {
         logger.log(Level.FINE, "no session id found.");
         return super.getDispatchingStrategy().dispatch(this);
      } else {
         Session s = this.getSession(sessionId);
         if (s == null) {
            logger.log(Level.FINE, "no session found for id {0}", sessionId);
         }

         if (s == null || s.getNode().isDown()) {
            String mssg = "assigning new node for session id " + sessionId + (s != null ? " (old node was " + s.getNode() + ")" : "");
            logger.log(Level.FINE, "{0}", mssg);
            this.addSession2Cluster(sessionId, super.getDispatchingStrategy().dispatch(this));
         }

         s = this.getSession(sessionId);
         s.used();
         return s.getNode();
      }
   }

   private Session getSession(String sessionId) {
      return (Session)this.getClusterManager().getSessions(BalancerUtil.getSingleClusterNameOrDefault(this.getClusterManager())).get(sessionId);
   }

   private String getSessionId(Message msg) throws Exception {
      return super.getSessionIdExtractor() == null ? null : super.getSessionIdExtractor().getSessionId(msg);
   }

   private Node getDispatchedNode(Exchange exc) throws Exception {
      Node dispatchedNode = null;

      try {
         Message msg = exc.getRequest();
         dispatchedNode = this.customStrategy.dispatch(this, exc);
         if (dispatchedNode == null || dispatchedNode.isDown()) {
            return null;
         }

         Node prevNode = (Node)exc.getProperty("prevDispatchedNode");
         if (dispatchedNode.equals(prevNode)) {
            Session s = this.getSession(this.getSessionId(msg));
            s.used();
         } else {
            exc.setProperty("redirected", true);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error forwording to node ", (Throwable)var6);
      }

      return dispatchedNode;
   }

   private void setFailOverNodes(Exchange exc, Node dispatchedNode) {
      if (super.isFailOver()) {
         Node prevNode = (Node)exc.getProperty("prevDispatchedNode");
         if (prevNode != null && !prevNode.equals(dispatchedNode)) {
            exc.getDestinations().add(prevNode.getDestinationURL(exc));
         }

         for (Node ep : this.getEndpoints()) {
            if (!ep.equals(dispatchedNode) && !ep.equals(prevNode)) {
               exc.getDestinations().add(ep.getDestinationURL(exc));
            }
         }
      }
   }

   private void addBalancerHeaders(Exchange exc) throws Exception {
      Header header = exc.getRequest().getHeader();
      header.add(new HeaderField("balancer", BalancerHandler.getBalancerHeaderValue()));
      header.add("LB_DIRECT", this.isForwarded(exc));
      this.setPrevDispatchedNodeInHeaders(exc);
   }

   private void setPrevDispatchedNodeInHeaders(Exchange exc) throws Exception {
      Message msg = exc.getRequest();
      exc.setProperty("prevDispatchedNode", null);
      Header header = exc.getRequest().getHeader();
      String sessionId = this.getSessionId(msg);
      Session s = null;
      if (sessionId != null) {
         s = this.getSession(sessionId);
      }

      if (s == null) {
         header.add(new HeaderField("LB_prevNode_Host", ""));
         header.add(new HeaderField("LB_prevNode_Port", ""));
      } else {
         Node node = s.getNode();
         header.add(new HeaderField("LB_prevNode_Host", node.getHost()));
         header.add(new HeaderField("LB_prevNode_Port", String.valueOf(node.getPort())));
         exc.setProperty("prevDispatchedNode", node);
      }
   }

   private void addSession2Cluster(String sessionId, Node node) {
      super.getClusterManager().addSession2Cluster(sessionId, BalancerUtil.getSingleClusterNameOrDefault(this.getClusterManager()), node);
   }

   private void initSSLContext() {
      if (this.sslContext == null) {
         SSLContext sc = trustAllCertificates();
         SSLParser sslParser = new SSLParser();
         sslParser.setShowSSLExceptions(false);
         this.sslContext = new StaticSSLContext(sslParser, sc);
      }
   }

   private static SSLContext trustAllCertificates() {
      SSLContext sc = null;

      try {
         sc = SSLContext.getInstance("SSL");
         sc.init(null, getADSTrustManager(), new SecureRandom());
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return sc;
   }

   private static TrustManager[] getADSTrustManager() {
      return new TrustManager[]{new X509ExtendedTrustManager() {
         @Override
         public X509Certificate[] getAcceptedIssuers() {
            return null;
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1) throws CertificateException {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1, SSLEngine arg2) throws CertificateException {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1, Socket arg2) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1, SSLEngine arg2) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1, Socket arg2) throws CertificateException {
         }
      }};
   }

   private String isForwarded(Exchange exc) {
      String val = "false";

      try {
         String headerVal = exc.getRequest().getHeader().getXForwardedFor();
         if (headerVal == null) {
            headerVal = exc.getRequest().getHeader().getFirstValue(ProxyUtil.getCustomRemoteIpHeader());
         }

         if (headerVal == null || headerVal.equalsIgnoreCase(exc.getRemoteAddrIp())) {
            val = "true";
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "");
      }

      return val;
   }

   public ADSCustomDispatchStrategy getCustomStrategy() {
      return this.customStrategy;
   }

   public void setCustomStrategy(ADSCustomDispatchStrategy strategy) {
      this.customStrategy = strategy;
   }

   public void updateCustomStrategyValues() {
      this.customStrategy.updateValues();
   }

   public Node getNode(String nodeHost, int nodePort) {
      return this.getClusterManager().getNode(BalancerUtil.getSingleClusterNameOrDefault(this.getClusterManager()), nodeHost, nodePort);
   }
}
