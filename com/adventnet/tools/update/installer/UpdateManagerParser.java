package com.adventnet.tools.update.installer;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class UpdateManagerParser {
   private String fileName = null;
   private Document smartXmlDoc = null;

   public UpdateManagerParser(String confFileName) {
      this.fileName = confFileName;
      this.loadFile();
   }

   public Properties getLogImplClassProps() {
      Properties logProps = null;

      try {
         Element rootElem = this.smartXmlDoc.getDocumentElement();
         if (rootElem == null) {
            return null;
         } else {
            Element logElem = this.getChildElementNamed("Log", rootElem);
            return logElem == null ? null : this.getClassProps(logElem);
         }
      } catch (Exception var4) {
         return null;
      }
   }

   public void dispose() {
      this.fileName = null;
      this.smartXmlDoc = null;
   }

   private Element getElementNamed(String name) throws Exception {
      Element rootElem = this.smartXmlDoc.getDocumentElement();
      return this.getChildElementNamed(name, rootElem);
   }

   public Properties getGeneralProps() {
      Properties genProps = null;

      try {
         Element rootElem = this.smartXmlDoc.getDocumentElement();
         if (rootElem == null) {
            return null;
         } else {
            genProps = new Properties();
            Properties otherProps = this.getPropertyValues(rootElem);
            if (otherProps != null) {
               genProps.putAll(otherProps);
            }

            return genProps;
         }
      } catch (Exception var4) {
         System.err.println("Exception while getting General Properties");
         return null;
      }
   }

   private Properties getClassProps(Element classRootElem) throws Exception {
      Element classElem = this.getChildElementNamed("Class", classRootElem);
      if (classElem == null) {
         return null;
      } else {
         String className = this.getElementValue(classElem);
         if (className == null) {
            return null;
         } else {
            Properties props = new Properties();
            props.put("className", className);
            Properties classProps = this.getPropertyValues(classRootElem);
            if (classProps != null) {
               props.putAll(classProps);
            }

            return props;
         }
      }
   }

   private void loadFile() {
      try {
         DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder builder = null;
         builder = dbFactory.newDocumentBuilder();
         this.smartXmlDoc = builder.parse(new File(this.fileName));
      } catch (Error var3) {
         System.err.println("Error while parsing update_conf.xml" + var3.getMessage());
      } catch (SAXParseException var4) {
         System.err.println("Exception while parsing update_conf.xml" + var4.getMessage());
         System.err.println("The line number is " + var4.getLineNumber());
         if (var4.getException() != null) {
            Exception var9 = var4.getException();
         }
      } catch (SAXException var5) {
         System.err.println("The SAXException while loading update_conf.xml " + var5);
         if (var5.getException() != null) {
            Exception x = var5.getException();
         }
      } catch (ParserConfigurationException var6) {
         System.err.println("The ParserConfigurationException while loading update_conf.xml " + var6);
      } catch (FileNotFoundException var7) {
         System.err.println(" File not found exception " + var7);
      } catch (IOException var8) {
         System.err.println(" IOexception while parsing update_conf.xml " + var8);
      }
   }

   private Properties getPropertyValues(Element element) throws Exception {
      NodeList list = element.getElementsByTagName("property");
      int size = list.getLength();
      if (size == 0) {
         return null;
      } else {
         Properties prop = new Properties();

         for (int i = 0; i < size; i++) {
            Node node = list.item(i);
            if (node.getNodeType() == 1) {
               Element propertyElement = (Element)node;
               String key = propertyElement.getAttribute("name");
               String value = propertyElement.getAttribute("value");
               prop.setProperty(key, value);
            }
         }

         return prop;
      }
   }

   private String getElementValue(Element element) throws Exception {
      Node node = element.getFirstChild();
      if (node.getNodeType() != 3) {
         throw new Exception("" + element);
      } else {
         return node.getNodeValue();
      }
   }

   private Element getChildElementNamed(String name, Element element) throws Exception {
      NodeList list = element.getElementsByTagName(name);
      if (list.getLength() == -1) {
         throw new Exception();
      } else {
         Node node = list.item(0);
         if (node.getNodeType() != 1) {
            throw new Exception();
         } else {
            return (Element)node;
         }
      }
   }

   private void setErrorHandler(DocumentBuilder builder) {
      builder.setErrorHandler(new ErrorHandler() {
         @Override
         public void fatalError(SAXParseException exception) throws SAXException {
         }

         @Override
         public void error(SAXParseException e) throws SAXParseException {
            throw e;
         }

         @Override
         public void warning(SAXParseException err) throws SAXParseException {
            System.err.println("** Warning, line " + err.getLineNumber() + ", uri " + err.getSystemId());
            System.err.println("   " + err.getMessage());
         }
      });
   }

   void setProperty(String propertyName, String propertyValue) throws Exception {
      if (propertyName != null && !propertyName.trim().isEmpty()) {
         Element properties = this.getElement("properties");
         Element property = this.smartXmlDoc.createElement("property");
         property.setAttribute("name", propertyName);
         property.setAttribute("value", propertyValue);
         if (this.isGeneralPropertyExists(propertyName)) {
            NodeList props = properties.getChildNodes();

            for (int i = 0; i < props.getLength(); i++) {
               Node prop = props.item(i);
               if (prop.getNodeType() == 1 && prop.getNodeName().equals("property")) {
                  NamedNodeMap attributes = prop.getAttributes();
                  if (attributes != null && attributes.getNamedItem("name").getNodeValue().equals(propertyName)) {
                     boolean isPropertyModified = !this.getGeneralPropValue(propertyName).equalsIgnoreCase(propertyValue);
                     if (propertyValue == null || propertyValue.trim().isEmpty() || isPropertyModified) {
                        properties.removeChild(prop);
                        if (isPropertyModified) {
                           properties.appendChild(property);
                        }
                     }
                  }
               }
            }
         } else if (!this.isGeneralPropertyExists(propertyName) && propertyValue != null && !propertyValue.trim().isEmpty()) {
            properties.appendChild(property);
         }

         this.callTransformer();
      } else {
         throw new NullPointerException("Cannot set null/empty property name for update_conf.xml file");
      }
   }

   private boolean isGeneralPropertyExists(String propertyName) {
      return this.getGeneralProps().containsKey(propertyName);
   }

   private String getGeneralPropValue(String propertyName) {
      String value = this.getGeneralProps().getProperty(propertyName);
      return value != null && !value.trim().isEmpty() ? value : "";
   }

   private Element getElement(String name) throws Exception {
      Element properties = this.smartXmlDoc.getDocumentElement();
      return properties.getNodeName().equals(name) ? properties : this.getElementNamed(name);
   }

   private void callTransformer() throws Exception {
      TransformerFactory transformerfactory = TransformerFactory.newInstance();
      Transformer transformer = transformerfactory.newTransformer();
      transformer.setOutputProperty("indent", "yes");
      transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
      DOMSource source = new DOMSource(this.smartXmlDoc);
      StreamResult result = new StreamResult(this.fileName);
      transformer.transform(source, result);
   }
}
