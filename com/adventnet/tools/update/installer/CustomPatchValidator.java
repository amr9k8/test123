package com.adventnet.tools.update.installer;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class CustomPatchValidator {
   private String validatorClass = null;
   private ArrayList<String> dependentClassesList = null;
   private ArrayList<String> classPathList = null;
   private Node validatorNode = null;
   private Properties prop = null;

   public static void main(String[] args) throws Exception {
      FileInputStream fis = new FileInputStream(args[0]);
      DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
      docBuilderFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      docBuilderFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
      Document doc = docBuilder.parse(fis);
      NodeList nl = doc.getElementsByTagName("customPatchValidator");
      new CustomPatchValidator(nl.item(0));
   }

   public Node getCustomPatchValidatorNode() {
      return this.validatorNode;
   }

   public CustomPatchValidator(Node node) {
      this.validatorNode = node;
      this.process(node);
   }

   private void process(Node rootNode) {
      this.validatorClass = rootNode.getAttributes().getNamedItem("name").getNodeValue();
      this.setDependentClassesList(((Element)rootNode).getElementsByTagName("dependentClassPath"));
      this.setClassPathList(((Element)rootNode).getElementsByTagName("classPath"));
      this.setProperties(((Element)rootNode).getElementsByTagName("property"));
   }

   public void setProperties(NodeList nl) {
      this.prop = new Properties();
      if (nl != null) {
         for (int i = 0; i < nl.getLength(); i++) {
            Element ele = (Element)nl.item(i);
            this.prop.setProperty(ele.getAttribute("name"), ele.getAttribute("value"));
         }
      }
   }

   public void addProperty(String name, String value) {
      this.prop.put(name, value);
   }

   public void setClassPathList(NodeList cl) {
      this.classPathList = new ArrayList<>();

      for (int i = 0; i < cl.getLength(); i++) {
         this.classPathList.add(cl.item(i).getFirstChild().getNodeValue());
      }
   }

   public void setDependentClassesList(NodeList dl) {
      this.dependentClassesList = new ArrayList<>();

      for (int i = 0; i < dl.getLength(); i++) {
         this.dependentClassesList.add(dl.item(i).getFirstChild().getNodeValue());
      }
   }

   public void setValidatorClass(String validatorClass) {
      this.validatorClass = validatorClass;
   }

   public String getValidatorClass() {
      return this.validatorClass;
   }

   public ArrayList<String> getDependentClassesList() {
      return this.dependentClassesList;
   }

   public ArrayList<String> getClassPathList() {
      return this.classPathList;
   }

   public Properties getProperties() {
      return this.prop;
   }
}
