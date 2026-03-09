package com.adventnet.persistence.fos;

import com.zoho.clustering.util.HttpMethod;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class HttpPollUtil {
   private static HttpPollUtil inst = null;
   private FOSConfig config;
   private static final Logger LOG = Logger.getLogger(HttpPollUtil.class.getName());

   public static HttpPollUtil getInst() {
      if (inst == null) {
         throw new IllegalStateException("Http poll Util is not yet initialized");
      } else {
         return inst;
      }
   }

   public static void initialize(FOSConfig configuration) {
      if (inst == null) {
         inst = new HttpPollUtil();
      }

      inst.config = configuration;
   }

   public boolean sendMessage(String peerIP, String message) throws InterruptedException {
      int consecutiveFailureCount = 0;
      boolean msgStatus = false;

      while (true) {
         if (this.doHttpPing(peerIP, message)) {
            int var5 = false;
            msgStatus = true;
            break;
         }

         if (++consecutiveFailureCount >= this.config.httpPollRetryCount()) {
            LOG.log(Level.SEVERE, "The 'poll_url' is no longer responding.");
            break;
         }

         Thread.sleep(this.config.httpPollIntervalInSecs() * 1000);
      }

      return msgStatus;
   }

   public boolean isAlive() throws Exception {
      return this.sendMessage(this.config.getPeerIP(), "statuscheck");
   }

   private boolean doHttpPing(String peerIP, String message) {
      String url = createURL(this.config.httpProtocol(), peerIP, this.config.connectorPort(), this.config.httpPollURI()) + "?message=" + message;
      HttpMethod httpMeth = new HttpMethod(url);
      httpMeth.setConnectionTimeout(this.config.httpPollConnTimeout());
      httpMeth.setReadTimeout(this.config.httpPollReadTimeout());
      httpMeth.setHostnameVerifierClassName(this.config.hostnameVerifierClassName());

      int httpStatus;
      try {
         httpStatus = httpMeth.execute();
      } catch (IOException var7) {
         LOG.log(Level.WARNING, "IO ERROR. http_poll request. URL: {0}. Exception: {1}", new Object[]{httpMeth.getURL(), var7.toString()});
         return false;
      }

      if (httpStatus >= 400 && httpStatus < 500) {
         throw new RuntimeException("HTTP ERROR [" + httpStatus + "]. http_poll request [" + httpMeth.getURL() + "]. Fix the http_poll url.");
      } else if (httpStatus != 503 && httpStatus != 502 && httpStatus != 504) {
         return true;
      } else {
         LOG.log(Level.WARNING, "HTTP ERROR [{0}]. http_poll request. URL: {1}", new Object[]{httpStatus, httpMeth.getURL()});
         return false;
      }
   }

   private static String createURL(String protocol, String peerIP, String connectorPort, String uriPart) {
      boolean uriStartWithSlash = uriPart.startsWith("/");
      String urlPart = protocol + "://" + peerIP + ":" + connectorPort;
      return uriStartWithSlash ? urlPart + uriPart : urlPart + '/' + uriPart;
   }
}
