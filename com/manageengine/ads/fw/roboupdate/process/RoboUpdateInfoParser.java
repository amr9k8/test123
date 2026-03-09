package com.manageengine.ads.fw.roboupdate.process;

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

public class RoboUpdateInfoParser {
   private static final String PROCESS = "Process";
   private static final String CLASSPATH = "classpath";
   private static final String PATH = "path";
   private static final String DEPENDENT_CLASS_NAME = "dependentClassName";
   private static final String PROPERTY = "property";
   private static String defaultFile = "/conf/RoboupdaterInfo.xml";
   DocumentBuilder dBuild = null;
   Document doc = null;
   private HashMap<String, List<String>> classpathInfo = new HashMap<>();
   private HashMap<String, List<String>> pathInfo = new HashMap<>();
   private HashMap<String, ArrayList<String>> dependentFileInfo = new HashMap<>();
   private HashMap<String, List<String>> dependentClassPathInfo = new HashMap<>();
   private static Properties updateProperties = new Properties();
   private static HashMap processInfo = new HashMap();
   private static HashMap processProperty = new HashMap();

   public RoboUpdateInfoParser(String fileName) throws Exception {
      String homeDir = System.getProperty("server.home");
      if (fileName != null && new File(homeDir, fileName).exists()) {
         DocumentBuilderFactory dBuildFac = DocumentBuilderFactory.newInstance();
         this.dBuild = dBuildFac.newDocumentBuilder();
         this.doc = this.dBuild.parse(new File(homeDir, fileName));
         Node rootNode = this.doc.getDocumentElement();
         this.updateClasspathInfo(rootNode);
         this.updatePathInfo(rootNode);
         this.updateDependentClassInfo(rootNode);
         this.updateProcessProperty(rootNode);
         this.updateProcessInfo(rootNode);
         this.setUpdateProperties(rootNode);
      } else {
         throw new Exception("Unable to find RoboUpdateInfoParser file " + fileName);
      }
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

   private void updatePathInfo(Node rootNode) {
      NodeList processes = ((Element)rootNode).getElementsByTagName("Process");

      for (int i = 0; i < processes.getLength(); i++) {
         Element process = (Element)processes.item(i);
         String processName = process.getAttribute("name");
         NodeList pathElements = process.getElementsByTagName("path");
         List<String> pathList = new ArrayList<>();

         for (int j = 0; j < pathElements.getLength(); j++) {
            Element pathElement = (Element)pathElements.item(j);
            NodeList elementNodes = pathElement.getChildNodes();
            pathList.add(elementNodes.item(0).getNodeValue());
         }

         this.pathInfo.put(processName, pathList);
      }
   }

   private void updateDependentClassInfo(Node rootNode) {
      NodeList processes = ((Element)rootNode).getElementsByTagName("Process");

      for (int i = 0; i < processes.getLength(); i++) {
         Element process = (Element)processes.item(i);
         String processName = process.getAttribute("name");
         NodeList dependentClassElements = process.getElementsByTagName("dependentClassName");
         ArrayList<String> dependentFileList = new ArrayList<>();
         List<String> dependentClassPathList = new ArrayList<>();

         for (int j = 0; j < dependentClassElements.getLength(); j++) {
            Element dependentClassElement = (Element)dependentClassElements.item(j);
            NodeList elementNodes = dependentClassElement.getChildNodes();
            String nodeValue = elementNodes.item(0).getNodeValue();
            dependentClassPathList.add(nodeValue);
            nodeValue = nodeValue.replaceFirst("\\\\", "").replaceAll("\\\\", "/");
            dependentFileList.add(nodeValue);
         }

         this.dependentFileInfo.put(processName, dependentFileList);
         this.dependentClassPathInfo.put(processName, dependentClassPathList);
      }
   }

   private void updateProcessInfo(Node rootNode) {
      NodeList processes = ((Element)rootNode).getElementsByTagName("Process");

      for (int i = 0; i < processes.getLength(); i++) {
         Element process = (Element)processes.item(i);
         String processName = process.getAttribute("name");
         NamedNodeMap attributes = process.getAttributes();
         Properties prop = new Properties();
         if (attributes != null) {
            for (int j = 0; j < attributes.getLength(); j++) {
               Node attribute = attributes.item(j);
               prop.setProperty(attribute.getNodeName(), attribute.getNodeValue());
            }
         }

         processInfo.put(processName, prop);
      }
   }

   private void updateProcessProperty(Node rootNode) {
      NodeList processes = ((Element)rootNode).getElementsByTagName("Process");

      for (int i = 0; i < processes.getLength(); i++) {
         Element process = (Element)processes.item(i);
         String processName = process.getAttribute("name");
         NodeList propertyElements = process.getElementsByTagName("property");
         Properties prop = new Properties();

         for (int j = 0; j < propertyElements.getLength(); j++) {
            Element propertyElement = (Element)propertyElements.item(j);
            String propName = propertyElement.getAttribute("name");
            if (propName != null) {
               String propValue = propertyElement.getAttribute("value");
               propValue = propValue != null ? propValue.replaceFirst("\\\\", "").replaceAll("\\\\", "/") : propValue;
               prop.put(propName, propValue);
            }
         }

         processProperty.put(processName, prop);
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

   public List<String> getPathForProcess(String processName) {
      return this.pathInfo.get(processName);
   }

   public ArrayList<String> getDependentJarForProcess(String processName) {
      return this.dependentFileInfo.get(processName);
   }

   public List<String> getDependentClassPathForProcess(String processName) {
      return this.dependentClassPathInfo.get(processName);
   }

   public String getProperty(String name) {
      return updateProperties.getProperty(name);
   }

   public Properties getProcessInfo(String processName) {
      return (Properties)processInfo.get(processName);
   }

   public String getProcessInfo(String processName, String propertyName) {
      Properties prop = this.getProcessInfo(processName);
      return prop != null ? (String)prop.get(propertyName) : null;
   }

   public Properties getProcessProperties(String processName) {
      return (Properties)processProperty.get(processName);
   }

   public String getProcessProperty(String processName, String propertyName) {
      Properties prop = this.getProcessProperties(processName);
      return prop != null ? (String)prop.get(propertyName) : null;
   }
}
