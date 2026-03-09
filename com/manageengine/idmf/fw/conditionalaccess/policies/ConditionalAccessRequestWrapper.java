package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.idmf.fw.util.IPAddressMatcher;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import ua_parser.Client;
import ua_parser.Parser;

public class ConditionalAccessRequestWrapper implements Serializable {
   private static Logger logger = Logger.getLogger(ConditionalAccessRequestWrapper.class.getName());
   protected static Parser userAgentParser;
   protected InetAddress remoteAddress;
   protected String remoteAddressString;
   protected HashMap<String, String> contextHeaders;
   protected Long requestedTime = System.currentTimeMillis();

   public ConditionalAccessRequestWrapper(HttpServletRequest request) {
      this.contextHeaders = this.getContextHeaders(request);
      this.remoteAddressString = this.getRemoteAddress(request);

      try {
         this.remoteAddress = InetAddress.getByName(this.remoteAddressString);
      } catch (UnknownHostException var3) {
         logger.log(Level.SEVERE, "Unknown Host", (Throwable)var3);
      }
   }

   public InetAddress getRemoteAddress() {
      return this.remoteAddress;
   }

   protected String getRemoteAddress(HttpServletRequest request) {
      return request.getRemoteAddr();
   }

   public String getRemoteAddressString() {
      return this.remoteAddressString;
   }

   public Long getRequestedTime() {
      return this.requestedTime;
   }

   public String getHostName() {
      return this.remoteAddress.getHostName();
   }

   protected HashMap<String, String> getContextHeaders(HttpServletRequest request) {
      HashMap<String, String> headersMap = new HashMap<>();

      for (ConditionalAccessRequestWrapper.CONTEXT_HEADERS header : ConditionalAccessRequestWrapper.CONTEXT_HEADERS.values()) {
         headersMap.put(header.toString(), request.getHeader(header.toString()));
      }

      return headersMap;
   }

   public String getHeader(String headerName) {
      return this.contextHeaders.get(headerName);
   }

   public Client getClientDetails() {
      if (userAgentParser != null) {
         return userAgentParser.parse(this.getHeader(ConditionalAccessRequestWrapper.CONTEXT_HEADERS.USER_AGENT.toString()));
      } else {
         logger.log(Level.SEVERE, "UserAgent Parser not initialized.");
         return null;
      }
   }

   public InetAddress getRemoteAddress(String[] trustedProxies) {
      InetAddress remoteAddress = this.getRemoteAddress();

      try {
         if (this.isCustomIPHeaderConfigured() && trustedProxies != null && IPAddressMatcher.getMatcherByAddress(remoteAddress).matches(trustedProxies)) {
            String remoteIPChain = this.getHeader(ConditionalAccessRequestWrapper.CONTEXT_HEADERS.CUSTOM_IP_HEADER.toString());
            if (remoteIPChain != null) {
               String[] chainedAddresses = remoteIPChain.split(",");

               for (int i = chainedAddresses.length - 1; i >= 0; i--) {
                  URI host = new URI("my://" + chainedAddresses[i].trim());
                  IPAddressMatcher matcher = IPAddressMatcher.getMatcherByName(host.getHost());
                  if (!matcher.matches(trustedProxies)) {
                     return InetAddress.getByName(host.getHost());
                  }
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return remoteAddress;
   }

   public boolean isCustomIPHeaderConfigured() {
      try {
         return !ConditionalAccessRequestWrapper.CONTEXT_HEADERS.CUSTOM_IP_HEADER.toString().isEmpty();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception", (Throwable)var2);
         return false;
      }
   }

   @Override
   public String toString() {
      return "ConditionalAccessRequestWrapper {, remoteAddressString='"
         + this.remoteAddressString
         + '\''
         + ", contextHeaders="
         + this.contextHeaders
         + ", requestedTime="
         + this.requestedTime
         + '}';
   }

   static {
      String filePath = "conf/regexes.yaml";

      try {
         userAgentParser = new Parser(ObjectFactory.getInstance().getFileAdapter().readCommonFile(filePath));
         logger.log(Level.INFO, "ua_parser initialized successfully using regexes.yaml under {0}", filePath);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Cannot load regexes.yaml under " + filePath, (Throwable)var2);
      }
   }

   public static enum CONTEXT_HEADERS {
      CUSTOM_IP_HEADER(CommonUtil.getProductParamValue("CAP_CUSTOM_IP_HEADER")),
      USER_AGENT("User-Agent");

      private String headerName;

      private CONTEXT_HEADERS(String s) {
         this.headerName = s;
      }

      @Override
      public String toString() {
         return this.headerName;
      }
   }
}
