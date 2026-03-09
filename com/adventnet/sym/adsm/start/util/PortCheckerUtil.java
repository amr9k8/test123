package com.adventnet.sym.adsm.start.util;

import java.io.File;
import java.io.FileWriter;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class PortCheckerUtil {
   public static final String WEB_CONNECTOR_NAME = "WebServer";
   public static final String SSL_CONNECTOR_NAME = "SSL";
   Element rootElement = null;
   String fileName = null;

   public PortCheckerUtil(String confFile) {
      this.fileName = confFile;
      this.parseXml(this.fileName);
   }

   public void parseXml(String filePath) {
      try {
         this.fileName = filePath;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File portFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(portFile);
         this.rootElement = document.getDocumentElement();
      } catch (Exception var5) {
         System.out.println(" Error reading/parsing file " + filePath);
      }
   }

   public int getPort(String connectorName) {
      int val = -1;
      String value = this.getParameter(connectorName, "port");
      if (value != null) {
         try {
            val = Integer.parseInt(value);
         } catch (Exception var5) {
            var5.printStackTrace();
            val = -1;
         }
      }

      return val;
   }

   public String getWebServerAddr(String connectorName) {
      String serverAddr = this.getParameter(connectorName, "address");
      if (serverAddr == null || serverAddr.equals("")) {
         serverAddr = "localhost";
      }

      return serverAddr;
   }

   public String getAliasName() {
      if (this.rootElement == null) {
         return null;
      } else {
         NodeList nlist = this.rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Engine");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               NodeList gclist = ((Element)cl).getElementsByTagName("Host");
               Node gcl = gclist.item(0);
               NodeList fgclist = ((Element)gcl).getElementsByTagName("Alias");
               if (fgclist.getLength() > 0) {
                  Node aliasNode = fgclist.item(0);
                  return aliasNode.getTextContent();
               }
            }
         }

         return null;
      }
   }

   public String getParameter(String connectorName, String paramName) {
      if (this.rootElement == null) {
         return null;
      } else {
         NodeList nlist = this.rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Connector");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute("name");
               if (nodeName != null && nodeName.equalsIgnoreCase(connectorName)) {
                  String value = ((Element)cl).getAttribute(paramName);
                  System.out.println(" Param Name : " + paramName + " Param Value : " + value);
                  return value;
               }
            }
         }

         return null;
      }
   }

   public boolean changePort(Properties p) {
      boolean result = false;
      NodeList nlist = this.rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Connector");

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute("name");
            if (p.getProperty(nodeName) != null) {
               String portValue = ((Element)cl).getAttribute("port");
               String newWebPort = p.getProperty(nodeName);
               if (newWebPort != null) {
                  System.out.println(" Replaced old port " + portValue + " with new port = " + newWebPort);
                  ((Element)cl).setAttribute("port", newWebPort);
                  if (nodeName.equalsIgnoreCase("WebServer")) {
                     String sslWebPort = p.getProperty("SSL");
                     if (sslWebPort != null) {
                        ((Element)cl).setAttribute("redirectPort", sslWebPort);
                     }
                  }

                  result = true;
               }
            }
         }
      }

      if (result) {
         this.writeToFile();
      }

      return result;
   }

   private void writeToFile() {
      try {
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         trans.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(this.rootElement);
         FileWriter writer = new FileWriter(new File(this.fileName));
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         if (writer != null) {
            writer.flush();
            writer.close();
         }
      } catch (Exception var6) {
         System.err.println("Exception while writing file " + var6);
         var6.printStackTrace();
      }
   }

   public String getContextPathName(String webServerContextFile) {
      String nodeName = null;
      if (webServerContextFile == null) {
         webServerContextFile = "..\\conf\\server.xml";
      }

      this.parseXml(webServerContextFile);
      NodeList nlist = this.rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Context");
         Node cl = clist.item(0);
         nodeName = ((Element)cl).getAttribute("path");
      }

      return nodeName;
   }
}
