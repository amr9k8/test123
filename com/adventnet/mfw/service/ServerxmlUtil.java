package com.adventnet.mfw.service;

import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.mfw.ConsoleOut;
import com.zoho.framework.utils.FileUtils;
import com.zoho.mickey.api.TransformerFactoryUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.transform.Transformer;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ServerxmlUtil {
   private static final Logger LOGGER = Logger.getLogger(ServerxmlUtil.class.getName());

   protected static void initTemplateServerxml(String confDirPath, String encoding) throws Exception {
      String templateFileName = confDirPath + File.separator + "server_template.xml";
      String serverxml = confDirPath + File.separator + "server.xml";
      if (!isExists(templateFileName)) {
         File serverxmlFile = new File(serverxml);
         takeBackup(confDirPath, serverxmlFile);
         Document doc = parseServerxml(serverxml);
         Element root = doc.getDocumentElement();
         NodeList connList = root.getElementsByTagName("Connector");
         LOGGER.log(Level.FINER, " Creating port props from server.xml");
         Properties portProps = new Properties();
         Map<String, String> portMap = new HashMap<>();
         int length = connList.getLength();

         for (int i = 0; i < length; i++) {
            Element connectorEl = (Element)connList.item(i);
            String portStr = connectorEl.getAttribute("port");
            portProps.put("port_" + (i + 1), portStr);
            portMap.put(portStr, "#port_" + (i + 1));
            connectorEl.setAttribute("port", "#port_" + (i + 1));
         }

         for (int i = 0; i < length; i++) {
            Element connectorEl = (Element)connList.item(i);
            String redirectPortStr = connectorEl.getAttribute("redirectPort");
            if (portMap.containsKey(redirectPortStr)) {
               connectorEl.setAttribute("redirectPort", portMap.get(redirectPortStr));
            }
         }

         LOGGER.log(Level.FINER, "Port properties: " + portProps.toString());
         writeTomcatConf(new File(templateFileName), doc, encoding);
         FileUtils.writeToFile(
            new File(confDirPath + File.separator + "port.properties"),
            portProps,
            "Tomcat connector port properties file." + System.getProperty("line.separator") + "Format: [PortName]=[value1],[value2],..[valuen]"
         );
         LOGGER.log(Level.FINER, "Init template serverxml successfull");
      } else {
         LOGGER.log(Level.FINER, "server_template.xml file already present");
      }
   }

   private static void takeBackup(String confDirPath, File serverxml) {
      String backupFileName = confDirPath + File.separator + "server_backup.xml";
      LOGGER.log(Level.FINER, "Taking backup of server.xml");

      try {
         File backupFile = new File(backupFileName);
         if (!backupFile.exists()) {
            FileUtils.copyFile(serverxml, new File(backupFileName));
         } else {
            LOGGER.info("Backup File already Present");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Couldn't create backup file for " + serverxml.getName(), (Throwable)var4);
         throw new RuntimeException(var4);
      }
   }

   protected static Document parseServerxml(String serverxmlPath) throws Exception {
      Document doc = null;

      try {
         File serverxml = new File(serverxmlPath);
         if (!serverxml.exists()) {
            throw new FileNotFoundException("Specified File Not Found :: [" + serverxml.getPath() + "]");
         } else {
            DocumentBuilder docBuilder = SecurityUtil.createDocumentBuilder(true, false, null);

            try {
               return docBuilder.parse(serverxml);
            } catch (Exception var5) {
               ConsoleOut.print(
                  serverxml.getName() + " might be corrupted. Kindly move [conf/server_backup.xml as [conf/server.xml] and start the server again."
               );
               throw var5;
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         throw var6;
      }
   }

   protected static void writeTomcatConf(File serverxml, Document doc, String encoding) {
      LOGGER.log(Level.FINER, "creating " + serverxml.toString());

      try {
         BufferedWriter writer = new BufferedWriter(new FileWriter(serverxml, false));
         Transformer transformer = TransformerFactoryUtil.newInstance().newTransformer();
         DOMSource source = new DOMSource(doc);
         StreamResult result = new StreamResult(writer);
         Properties prop = new Properties();
         prop.put("indent", "yes");
         prop.put("encoding", encoding);
         prop.put("method", "xml");
         prop.put("omit-xml-declaration", "yes");
         transformer.setOutputProperties(prop);
         transformer.transform(source, result);
         LOGGER.log(Level.FINER, "Replacing Cntrl+M characters");
         String content = org.apache.commons.io.FileUtils.readFileToString(serverxml, encoding);
         content = content.replaceAll("[\\p{Cntrl}]+", "\n");
         org.apache.commons.io.FileUtils.writeStringToFile(serverxml, content, encoding);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Modified " + serverxml.getName() + " file write failed.");
         ConsoleOut.println(
            serverxml.getName()
               + " is corrupted.  Check the logs for detail and kindly use the backup file [conf/server_backup.xml] as [conf/server.xml] and start the server again."
         );
         throw new RuntimeException(var9);
      }
   }

   private static boolean isExists(String fileName) {
      return new File(fileName).exists();
   }

   protected static void setSystemProperties(int httpPort, int httpsPort) {
      LOGGER.log(Level.FINER, "Setting system properties:: httpport: [" + httpPort + "], httpsport:[" + httpsPort + "]");
      String protocol = System.getProperty("connect.protocol");
      if (protocol == null) {
         protocol = httpsPort != -1 ? "https" : "http";
         System.setProperty("connect.protocol", protocol);
      }

      System.setProperty("port.check", String.valueOf(protocol.equals("https") ? httpsPort : httpPort));
      if (httpPort != -1) {
         System.setProperty("http.port", httpPort + "");
      }

      if (httpsPort != -1) {
         System.setProperty("https.port", httpsPort + "");
      }
   }
}
