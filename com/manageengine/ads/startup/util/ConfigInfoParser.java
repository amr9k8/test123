package com.manageengine.ads.startup.util;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ConfigInfoParser {
   private static final String PROCESS = "Process";
   private static final String CLASSPATH = "classpath";
   DocumentBuilder dBuild = null;
   Document doc = null;
   private HashMap<String, List<String>> classpathInfo = new HashMap<>();
   private static Properties updateProperties = new Properties();

   public ConfigInfoParser(String fileName) throws Exception {
      String homeDir = System.getProperty("server.home");
      DocumentBuilderFactory dBuildFac = DocumentBuilderFactory.newInstance();
      this.dBuild = dBuildFac.newDocumentBuilder();
      this.doc = this.dBuild.parse(new File(homeDir, fileName));
      Node rootNode = this.doc.getDocumentElement();
      this.updateClasspathInfo(rootNode);
      this.setUpdateProperties(rootNode);
   }

   private void updateClasspathInfo(Node rootNode) {
      NodeList processes = ((Element)rootNode).getElementsByTagName("Process");

      for (int i = 0; i < processes.getLength(); i++) {
         Element process = (Element)processes.item(i);
         String processName = process.getAttribute("name");
         NodeList classpathElements = process.getElementsByTagName("classpath");
         List<String> classpathList = new ArrayList<>();

         for (int j = 0; j < classpathElements.getLength(); j++) {
            Element classpathElement = (Element)classpathElements.item(j);
            NodeList elementNodes = classpathElement.getChildNodes();
            classpathList.add(elementNodes.item(0).getNodeValue());
         }

         this.classpathInfo.put(processName, classpathList);
      }
   }

   private void setUpdateProperties(Node rootNode) {
      NamedNodeMap attributes = rootNode.getAttributes();
      if (attributes != null) {
         for (int i = 0; i < attributes.getLength(); i++) {
            Node attribute = attributes.item(i);
            updateProperties.setProperty(attribute.getNodeName(), attribute.getNodeValue());
         }
      }
   }

   public List<String> getClasspathForProcess(String processName) {
      return this.classpathInfo.get(processName);
   }

   public String getProperty(String name) {
      return updateProperties.getProperty(name);
   }
}
