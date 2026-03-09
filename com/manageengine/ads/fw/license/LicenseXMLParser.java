package com.manageengine.ads.fw.license;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.StringWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class LicenseXMLParser implements LicenseConstants {
   private static Logger out = Logger.getLogger("ADSLogger");
   private Document doc = null;

   public LicenseXMLParser(String licenseFile) throws Exception {
      try {
         DocumentBuilder docB = SecurityUtil.getDocumentBuilder();
         this.doc = docB.parse(new File(licenseFile));
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Failed to parse license xml. Try with some other file.", (Throwable)var3);
         throw new Exception(getErrorObject("00000101", null).toString());
      }
   }

   public boolean isComponentPresent(String componentName) throws Exception {
      try {
         return this.getComponentNode(componentName) != null;
      } catch (Exception var3) {
         throw new Exception(var3.getMessage());
      }
   }

   public JSONArray getAllComponentNames() throws Exception {
      JSONArray components = new JSONArray();

      try {
         NodeList nodeList = this.doc.getElementsByTagName("AdventNetLicense");

         for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            components.put(node.getAttributes().getNamedItem("name").getNodeValue());
         }

         return components;
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Failed to parse license xml. Try with some other file.", (Throwable)var5);
         throw new Exception(getErrorObject("00000101", null).toString());
      }
   }

   private Node getComponentNode(String componentName) throws Exception {
      if (componentName != null) {
         try {
            NodeList componentNameNode = this.doc.getElementsByTagName("AdventNetLicense");
            if (componentNameNode.getLength() == 0) {
               componentNameNode = this.doc.getElementsByTagName("License");
            }

            NodeList productNameNode = this.doc.getElementsByTagName("Product");

            for (int i = 0; i < componentNameNode.getLength(); i++) {
               Node componentNode = componentNameNode.item(i);
               Element componentElement = (Element)componentNode;
               if (componentElement.hasAttribute("name")) {
                  String cn = componentNode.getAttributes().getNamedItem("name").getNodeValue();
                  if (cn.equals(componentName)) {
                     return componentNode;
                  }
               } else {
                  Node productNode = productNameNode.item(i);
                  String cn = productNode.getAttributes().getNamedItem("Name").getNodeValue();
                  if (cn.contains(componentName) || componentName.contains(cn)) {
                     return componentNode;
                  }
               }
            }
         } catch (Exception var9) {
            out.log(Level.SEVERE, "Invalid File!", (Throwable)var9);
            throw new Exception(getErrorObject("00000101", null).toString());
         }
      }

      return null;
   }

   public String getComponentLicense(String componentName) throws Exception {
      try {
         Node componentNode = this.getComponentNode(componentName);
         if (componentNode != null) {
            return this.convertNodeToString(componentNode);
         } else {
            out.log(Level.SEVERE, "Component not found!");
            JSONObject params = new JSONObject();
            params.put("AVAILABLE_COMPONENTS", this.getAllComponentNames());
            throw new Exception(getErrorObject("00000103", params).toString());
         }
      } catch (Exception var4) {
         throw new Exception(var4.getMessage());
      }
   }

   public JSONArray getAllProductNames() throws Exception {
      JSONArray components = new JSONArray();

      try {
         NodeList nodeList = this.doc.getElementsByTagName("Product");

         for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            components.put(node.getAttributes().getNamedItem("Name").getNodeValue());
         }

         return components;
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Invalid File", (Throwable)var5);
         throw new Exception(getErrorObject("00000101", null).toString());
      }
   }

   public String getProductLicense(String productName) throws Exception {
      try {
         Node licenseNode = this.getProductLicenseNode(productName);
         if (licenseNode != null) {
            return this.convertNodeToString(licenseNode);
         } else {
            out.log(Level.SEVERE, "Product not found!");
            JSONObject params = new JSONObject();
            params.put("AVAILABLE_PRODUCTS", this.getAllProductNames());
            throw new Exception(getErrorObject("00000102", params).toString());
         }
      } catch (Exception var4) {
         throw new Exception(var4.getMessage());
      }
   }

   private Node getProductLicenseNode(String productName) throws Exception {
      try {
         NodeList nodeList = this.doc.getElementsByTagName("Product");

         for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            String cn = node.getAttributes().getNamedItem("Name").getNodeValue();
            if (cn.equals(productName)) {
               return node.getParentNode().getParentNode();
            }
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "", (Throwable)var6);
      }

      return null;
   }

   private String convertNodeToString(Node node) throws Exception {
      if (node != null) {
         try {
            StreamResult xmlOutput = new StreamResult(new StringWriter());
            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty("omit-xml-declaration", "yes");
            transformer.transform(new DOMSource(node), xmlOutput);
            return xmlOutput.getWriter().toString();
         } catch (Exception var4) {
            throw new Exception(getErrorObject("00000101", null).toString());
         }
      } else {
         return null;
      }
   }

   public String getParentAppLicense() {
      String parentAppLicense = null;

      try {
         byte[] license = null;
         String parentApp = CommonUtil.getProductTagName(CommonUtil.getProductId(CommonUtil.getParentAppName()));
         NodeList nList = this.doc.getElementsByTagName(parentApp + "License");

         for (int temp = 0; temp < nList.getLength(); temp++) {
            Node nNode = nList.item(temp);
            if (nNode.getNodeType() == 1 && nNode.getNodeName().equals(parentApp + "License")) {
               Element eElement = (Element)nNode;
               license = eElement.getAttribute("license").getBytes();
            }
         }

         if (license != null) {
            license = Base64.decodeBase64(license);
            parentAppLicense = new String(license);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return parentAppLicense;
   }

   public static JSONObject getErrorObject(String errorCode, JSONObject params) {
      try {
         if (errorCode.equals("00000101")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.license.invalid_license", errorCode, params);
         }

         if (errorCode.equals("00000102")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.license.product_not_found", errorCode, params);
         }

         if (errorCode.equals("00000103")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.license.component_not_found", errorCode, params);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   private static JSONObject getFormattedStatus(String severity, String message, String errorCode, JSONObject params) {
      JSONObject formattedMsg = new JSONObject();

      try {
         formattedMsg.put("SEVERITY", severity);
         formattedMsg.put("ERROR_CODE", errorCode);
         formattedMsg.put("STATUS_MESSAGE", message);
         formattedMsg.put("PARAMS", params);
      } catch (Exception var6) {
         out.log(Level.FINE, "", (Throwable)var6);
      }

      return formattedMsg;
   }

   public String getLicenseExpiryDate() {
      String expiryDate = null;

      try {
         NodeList nList = this.doc.getElementsByTagName("UserInfo");

         for (int temp = 0; temp < nList.getLength(); temp++) {
            Node nNode = nList.item(temp);
            if (nNode.getNodeName().equals("UserInfo")) {
               Element eElement = (Element)nNode;
               expiryDate = eElement.getAttribute("ExpiryDate");
            }
         }

         if (expiryDate == null || expiryDate.equals("")) {
            expiryDate = "never";
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return expiryDate;
   }

   public JSONObject getLicenseDetails(String componentName) {
      JSONObject licenseDetails = new JSONObject();

      try {
         Node productNode = this.getComponentNode(componentName);
         NodeList nodes = ((Element)productNode).getElementsByTagName("Component");

         for (int i = 0; i < nodes.getLength(); i++) {
            Node currentComponent = nodes.item(i);
            if (currentComponent.getAttributes().getNamedItem("Name").getNodeValue().equals("LicenseDetails")) {
               NodeList licenseProperties = ((Element)currentComponent).getElementsByTagName("Properties");

               for (int j = 0; j < licenseProperties.getLength(); j++) {
                  Node propertyNode = licenseProperties.item(j);
                  licenseDetails.put(
                     propertyNode.getAttributes().getNamedItem("Name").getNodeValue(), propertyNode.getAttributes().getNamedItem("Value").getNodeValue()
                  );
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "", (Throwable)var10);
      }

      return licenseDetails;
   }

   public String getProductCategory(String componentName) {
      Node productNode = null;

      try {
         productNode = this.getComponentNode(componentName);
         NodeList nodes = ((Element)productNode).getElementsByTagName("Product");

         for (int i = 0; i < nodes.getLength(); i++) {
            Node a = nodes.item(i);
            if (a.getAttributes().getNamedItem("Category").getNodeValue() != null) {
               return a.getAttributes().getNamedItem("Category").getNodeValue();
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Could not get poduct category for the component : " + componentName, (Throwable)var6);
      }

      return "Unknown";
   }

   public String getProductType(String componentName) {
      Node productNode = null;

      try {
         productNode = this.getComponentNode(componentName);
         NodeList nodes = ((Element)productNode).getElementsByTagName("Product");

         for (int i = 0; i < nodes.getLength(); i++) {
            Node a = nodes.item(i);
            if (a.getAttributes().getNamedItem("Type").getNodeValue() != null) {
               return a.getAttributes().getNamedItem("Type").getNodeValue();
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Could not get product type for the component : " + componentName, (Throwable)var6);
      }

      return "Unknown";
   }

   public String getLicenseType(String componentName) {
      try {
         Node productNode = this.getComponentNode(componentName);
         NodeList nodes = ((Element)productNode).getElementsByTagName("UserInfo");

         for (int i = 0; i < nodes.getLength(); i++) {
            Node a = nodes.item(i);
            if (a.getAttributes().getNamedItem("LicenseType").getNodeValue() != null) {
               return a.getAttributes().getNamedItem("LicenseType").getNodeValue();
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Could not get license Type for the component : " + componentName, (Throwable)var6);
      }

      return null;
   }

   public String getLicense() throws Exception {
      try {
         StreamResult xmlOutput = new StreamResult(new StringWriter());
         TransformerFactory transformerFactory = TransformerFactory.newInstance();
         transformerFactory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "");
         transformerFactory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalStylesheet", "");
         Transformer transformer = transformerFactory.newTransformer();
         transformer.setOutputProperty("omit-xml-declaration", "yes");
         transformer.transform(new DOMSource(this.doc), xmlOutput);
         return xmlOutput.getWriter().toString();
      } catch (Exception var4) {
         out.log(Level.SEVERE, "License available but invalid info!", (Throwable)var4);
         throw new Exception("ads.header.tab_component.license.invalid_license");
      }
   }

   public String getLicenseExpiryDate(String componentName) {
      String expiryDate = null;

      try {
         Node productNode = this.getComponentNode(componentName);
         NodeList nList = ((Element)productNode).getElementsByTagName("UserInfo");

         for (int temp = 0; temp < nList.getLength(); temp++) {
            Node nNode = nList.item(temp);
            if (nNode.getNodeName().equals("UserInfo")) {
               Element eElement = (Element)nNode;
               expiryDate = eElement.getAttribute("ExpiryDate");
            }
         }

         if (expiryDate == null || expiryDate.equals("")) {
            expiryDate = "never";
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "", (Throwable)var8);
      }

      return expiryDate;
   }

   public void removeComponentLicense(String componentName) throws Exception {
      Node componentNode = this.getComponentNode(componentName);
      if (componentNode != null) {
         componentNode.getParentNode().removeChild(componentNode);
      }
   }
}
