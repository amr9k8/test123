package com.adventnet.mfw.service;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.mfw.message.MessageFilter;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.File;
import java.net.URLClassLoader;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.catalina.startup.Catalina;
import org.apache.catalina.util.ServerInfo;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class WebService implements Service {
   private static final Logger LOGGER = Logger.getLogger(WebService.class.getName());
   private Catalina cl;
   private MessageListener msgLsr = null;
   private PortInUseHandler portInUseHandler = null;
   private static final String PORT_BUSY = "PORT_BUSY";
   private String confDirPath = AppResources.SERVER_HOME + File.separator + "conf";
   private String encoding;

   public void create(DataObject serviceDO) throws Exception {
      if (serviceDO != null) {
         Iterator itr = serviceDO.getRows("ServiceProperties");
         Row temp = null;

         while (itr.hasNext()) {
            temp = (Row)itr.next();
            if (((String)temp.get("PROPERTY")).equalsIgnoreCase("portInUseHandler")) {
               this.portInUseHandler = (PortInUseHandler)Class.forName((String)temp.get("VALUE")).newInstance();
            }
         }

         if (this.portInUseHandler != null) {
            LOGGER.log(Level.INFO, "portInUseHandler : " + this.portInUseHandler.getClass().getName() + " initialized");
         } else {
            LOGGER.log(Level.INFO, "No portInUseHandler has been defined");
         }
      }

      String serverxmlType = PersistenceInitializer.getConfigurationValue("serverxmlType");
      this.encoding = PersistenceInitializer.getConfigurationValue("serverxmlEncoding") != null
         ? PersistenceInitializer.getConfigurationValue("serverxmlEncoding")
         : "ISO-8859-1";
      if (Configuration.getBoolean("check.tomcatport")) {
         if (serverxmlType != null && serverxmlType.equals("templated")) {
            LOGGER.info("Serverxml type:[ Templated ]");
            ServerxmlUtil.initTemplateServerxml(new File(this.confDirPath).toString(), this.encoding);
            this.generateServerxml();
         } else {
            LOGGER.info("Serverxml type:[ Default ]");
            this.checkTomcatPort(new File(this.confDirPath + File.separator, "server.xml").toString());
         }
      }
   }

   public void start() throws Exception {
      URLClassLoader ucl = (URLClassLoader)Thread.currentThread().getContextClassLoader();
      this.cl = new Catalina();
      LOGGER.log(Level.INFO, "ClassLoader set in ThreadContext is {0}", ucl);
      this.cl.setParentClassLoader(ucl);
      this.checkTomcatServerInfo();
      LOGGER.log(Level.INFO, "Disabling Catalina's shutdown hook");
      this.cl.setUseShutdownHook(false);
      Starter.isCatalinaShutdownHookDisabled = true;
      this.cl.start();
      if (Starter.isSafeStart()) {
         String safeStartMessageListener = PersistenceInitializer.getConfigurationValue("SafeStartMessageListener");
         if (safeStartMessageListener != null && safeStartMessageListener.length() > 0) {
            this.msgLsr = (MessageListener)ucl.loadClass(safeStartMessageListener).newInstance();
            Messenger.subscribe("SafeStartTopic", this.msgLsr, true, (MessageFilter)null);
         }
      }
   }

   private void checkTomcatServerInfo() throws Exception {
      boolean isMasked = false;

      try {
         try {
            DateFormat df = new SimpleDateFormat("MMM dd yyyy kk:mm:ss zzz", Locale.ENGLISH);
            df.parse(ServerInfo.getServerBuilt());
            return;
         } catch (ParseException var9) {
            LOGGER.fine("tomcat build time is masked");
         }

         try {
            Long.parseLong(ServerInfo.getServerNumber().replaceAll("\\.", ""));
            return;
         } catch (NumberFormatException var10) {
            LOGGER.fine("tomcat version is masked");

            try {
               String serverInfo = ServerInfo.getServerInfo().split("/")[1];
               Long.parseLong(serverInfo.replaceAll("\\.", ""));
            } catch (NumberFormatException var8) {
               isMasked = true;
            }
         }
      } finally {
         if (!isMasked) {
            throw new Exception(
               "Server Platform Information should be masked to avoid exploit based on server platform. Please mask properties of ServerInfo.properties"
            );
         }
      }
   }

   public void stop() throws Exception {
      this.cl.stop();
      if (Starter.isSafeStart() && this.msgLsr != null) {
         Messenger.unsubscribe("SafeStartTopic", this.msgLsr);
      }
   }

   public void destroy() throws Exception {
   }

   private void checkTomcatPort(String serverxml) throws Exception {
      Document doc = ServerxmlUtil.parseServerxml(serverxml);
      Element root = doc.getDocumentElement();
      NodeList connList = root.getElementsByTagName("Connector");
      int length = connList.getLength();
      int httpPort = -1;
      int httpsPort = -1;
      String bindAddress = System.getProperty("bindaddress");

      for (int i = 0; i < length; i++) {
         Element connectorEl = (Element)connList.item(i);
         String scheme = connectorEl.getAttribute("scheme");
         String portStr = connectorEl.getAttribute("port");
         int origPort = Integer.parseInt(portStr);
         boolean isFree = Starter.isPortFree(origPort);
         if (!isFree) {
            if (this.portInUseHandler == null || !this.portInUseHandler.canIgnore(new ConnectorInfo(connectorEl))) {
               String msg = "Port " + origPort + " already in use. Change WebServer port in <ProductHome>/conf/server.xml";
               ConsoleOut.println(msg);
               throw new Exception(msg);
            }

            LOGGER.log(
               Level.SEVERE,
               "Port: ["
                  + origPort
                  + "] already in use. Change the port in <ProductHome>/conf/server.xml and restart the server to enable the service associated with this port"
            );
         } else {
            if (scheme.equals("https") && httpsPort == -1) {
               httpsPort = origPort;
            } else if (httpPort == -1) {
               httpPort = origPort;
            }

            if (bindAddress != null) {
               connectorEl.setAttribute("address", System.getProperty("bindaddress"));
            }
         }
      }

      ServerxmlUtil.setSystemProperties(httpPort, httpsPort);
      if (bindAddress != null) {
         ServerxmlUtil.writeTomcatConf(new File(serverxml), doc, this.encoding);
      }
   }

   private void generateServerxml() throws Exception {
      try {
         String portFilePath = this.confDirPath + File.separator + "port.properties";
         String templateFilePath = this.confDirPath + File.separator + "server_template.xml";
         if (!new File(portFilePath).exists()) {
            throw new Exception(
               "port.properties file not found. set reset=true property in persistence-configuration.xml and restartto regenerate port.properties"
            );
         } else {
            Properties portProps = Starter.getProperties(portFilePath);
            Enumeration e = portProps.propertyNames();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String freePort = this.chooseFreePort(portProps.getProperty(key));
               if (freePort == null) {
                  portProps.put(key, "PORT_BUSY");
               } else {
                  portProps.put(key, freePort);
               }
            }

            LOGGER.log(Level.FINER, "============PROPERTIES========" + portProps.toString());
            String bindAddress = System.getProperty("bindaddress");
            Document doc = ServerxmlUtil.parseServerxml(templateFilePath);
            Element root = doc.getDocumentElement();
            NodeList connList = root.getElementsByTagName("Connector");
            int length = connList.getLength();
            int httpPort = -1;
            int httpsPort = -1;

            for (int i = 0; i < length; i++) {
               Element connectorEl = (Element)connList.item(i);
               String scheme = connectorEl.getAttribute("scheme");
               String portStr = connectorEl.getAttribute("port");
               String freePort = portProps.getProperty(portStr.substring(1));
               if (freePort != null && !freePort.equals("PORT_BUSY")) {
                  LOGGER.log(Level.FINER, "Pattern " + portStr + " Available port " + freePort);
                  connectorEl.setAttribute("port", freePort);
                  String redirectPort = connectorEl.getAttribute("redirectPort");
                  if (redirectPort.trim().length() > 0 && portProps.getProperty(redirectPort.substring(1)) != null) {
                     connectorEl.setAttribute("redirectPort", portProps.getProperty(redirectPort.substring(1)));
                  }

                  if (freePort != null && scheme.equals("https") && httpsPort == -1) {
                     httpsPort = Integer.parseInt(freePort);
                  } else if (freePort != null && httpPort == -1) {
                     httpPort = Integer.parseInt(freePort);
                  }

                  if (bindAddress != null) {
                     connectorEl.setAttribute("address", System.getProperty("bindaddress"));
                  }
               } else {
                  if (this.portInUseHandler == null || !this.portInUseHandler.canIgnore(new ConnectorInfo(connectorEl))) {
                     throw new Exception("All the ports specified for the pattern [" + portStr + "] are already in use.");
                  }

                  LOGGER.severe(
                     "All the ports specified for the pattern ["
                        + portStr
                        + "] are already in use. Choose different port and restart to enable the service associated with this port"
                  );
               }
            }

            ServerxmlUtil.setSystemProperties(httpPort, httpsPort);
            File serverxml = new File(this.confDirPath + File.separator + "server.xml");
            if (serverxml.exists() && !serverxml.delete()) {
               LOGGER.log(Level.SEVERE, "Error in deleting old server.xml" + serverxml.getName());
            }

            serverxml.createNewFile();
            ServerxmlUtil.writeTomcatConf(serverxml, doc, this.encoding);
         }
      } catch (Exception var18) {
         ConsoleOut.println("Error in generating server.xml. Refer log for more details");
         throw var18;
      }
   }

   private String chooseFreePort(String portList) {
      String[] ports = portList.split(",");
      String freePort = null;

      for (String port : ports) {
         if (Starter.isPortFree(Integer.parseInt(port))) {
            freePort = port;
            break;
         }
      }

      return freePort;
   }
}
