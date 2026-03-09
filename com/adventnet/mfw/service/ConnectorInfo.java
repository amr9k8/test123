package com.adventnet.mfw.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

public class ConnectorInfo {
   private String protocol = null;
   private int port = 0;
   private String scheme = null;
   private Properties other_properties = null;
   private String portPattern = null;

   public ConnectorInfo(Element element) {
      try {
         this.port = Integer.parseInt(element.getAttribute("port"));
      } catch (NumberFormatException var3) {
         this.portPattern = element.getAttribute("port");
      }

      this.scheme = element.getAttribute("scheme");
      this.protocol = element.getAttribute("protocol");
      this.other_properties = this.loadProperties(element);
   }

   private Properties loadProperties(Element e) {
      NamedNodeMap attributes = e.getAttributes();
      int size = attributes.getLength();
      List<String> members = new ArrayList<>();
      members.add("port");
      members.add("protocol");
      members.add("scheme");
      Properties prop = new Properties();

      for (int i = 0; i < size; i++) {
         Node node = attributes.item(i);
         if (!members.contains(node.getNodeName())) {
            prop.setProperty(node.getNodeName(), node.getNodeValue());
         }
      }

      return prop;
   }

   public int getPort() {
      return this.port;
   }

   public String getProtocol() {
      return this.protocol;
   }

   public String getScheme() {
      return this.scheme;
   }

   public Properties getOtherProperties() {
      return this.other_properties;
   }

   public String getPortPattern() {
      return this.portPattern;
   }
}
