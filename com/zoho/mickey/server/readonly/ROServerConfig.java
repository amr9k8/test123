package com.zoho.mickey.server.readonly;

import com.zoho.mickey.MEHelper;
import java.net.SocketException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class ROServerConfig {
   private static final Logger log = Logger.getLogger(ROServerConfig.class.getName());
   private String hostnameVerifierClassName;
   private String sslSocketFactoryClassName;
   private int httpPollConnTimeout;
   private int httpPollReadTimeout;
   private String httpdataURI;
   private String primaryServerIP;
   private String ipAddress;
   private String connectorPort;
   private String contextHandler;

   public void initialize(Properties props) throws Exception {
      this.httpPollConnTimeout = Integer.parseInt(props.getProperty("http.poll.conntimeout", "2000"));
      this.httpPollReadTimeout = Integer.parseInt(props.getProperty("http.poll.readtimeout", "2000"));
      this.hostnameVerifierClassName = props.getProperty("http.poll.hostnameverifierclass");
      this.sslSocketFactoryClassName = props.getProperty("http.poll.sslsocketfactoryclass");
      this.httpdataURI = getValue(props, "http.updatedata.URI");
      this.primaryServerIP = getValue(props, "primaryIP");
      this.ipAddress = props.getProperty("ipAddress");
      this.validateIPAddress(this.ipAddress);
      this.connectorPort = props.getProperty("http.poll.connectorport", "8080");
      this.contextHandler = props.getProperty("contextHandler");
      log.log(Level.INFO, this.toString());
   }

   public String getIpAddress() {
      if (this.ipAddress == null && MEHelper.isServerReadOnly()) {
         this.ipAddress = ROUtil.getServerIP();
      }

      return this.ipAddress;
   }

   private static String getValue(Properties props, String property) {
      String val = props.getProperty(property);
      if (val == null && MEHelper.isServerReadOnly()) {
         throw new IllegalArgumentException("The Mandatory property " + property + " is not configured or null");
      } else {
         return val;
      }
   }

   private void validateIPAddress(String ipAddress) throws SocketException {
      if (!StringUtils.isEmpty(ipAddress)) {
         if (MEHelper.isServerReadOnly() && !ROUtil.getIPAddresses().contains(ipAddress)) {
            throw new IllegalArgumentException("Invalid IP address is provided. IPAddress does not belong to current server");
         }
      }
   }

   public String getHostnameVerifierClassName() {
      return this.hostnameVerifierClassName;
   }

   public String getSslSocketFactoryClassName() {
      return this.sslSocketFactoryClassName;
   }

   public int getHttpPollConnTimeout() {
      return this.httpPollConnTimeout;
   }

   public int getHttpPollReadTimeout() {
      return this.httpPollReadTimeout;
   }

   public String getHttpdataURI() {
      return this.httpdataURI;
   }

   public String getPrimaryServerIP() {
      return this.primaryServerIP;
   }

   public String getConnectorPort() {
      return this.connectorPort;
   }

   public String getContextHandler() {
      return this.contextHandler;
   }

   @Override
   public String toString() {
      return "ROServerConfig(hostnameVerifierClassName="
         + this.getHostnameVerifierClassName()
         + ", sslSocketFactoryClassName="
         + this.getSslSocketFactoryClassName()
         + ", httpPollConnTimeout="
         + this.getHttpPollConnTimeout()
         + ", httpPollReadTimeout="
         + this.getHttpPollReadTimeout()
         + ", httpdataURI="
         + this.getHttpdataURI()
         + ", primaryServerIP="
         + this.getPrimaryServerIP()
         + ", ipAddress="
         + this.getIpAddress()
         + ", connectorPort="
         + this.getConnectorPort()
         + ", contextHandler="
         + this.getContextHandler()
         + ")";
   }
}
