package com.adventnet.tools.prevalent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

class AddOn {
   private static AddOn add = null;
   Element compElement = null;
   private Element root = null;
   private ArrayList components = null;
   private ArrayList oldComponents = null;
   private String userID = null;

   public static AddOn getInstance() {
      if (add == null) {
         add = new AddOn();
      }

      return add;
   }

   public boolean updateXML(ArrayList component, String lFilePath, String mapId) {
      this.userID = mapId;
      this.oldComponents = component;
      String licenseFilePath = lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml";
      if (!new File(licenseFilePath).exists()) {
         licenseFilePath = lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "StandardEvaluation.xml";
      }

      LUtil.copyFile(new File(licenseFilePath), new File(lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml_bkp"));

      try {
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         docBuilderFactory.setValidating(false);
         docBuilderFactory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
         docBuilder.setEntityResolver(new EntityResolver() {
            @Override
            public InputSource resolveEntity(String publicId, String systemId) {
               return new InputSource(new StringReader(""));
            }
         });
         Document doc = docBuilder.parse(licenseFilePath);
         this.root = doc.getDocumentElement();
         this.components = this.getNewComponents(doc, licenseFilePath);
         this.createElement(doc);
         this.UpdateXmlFile(doc, licenseFilePath);
         this.UpdateKey(doc, licenseFilePath);
         this.UpdateXmlFile(doc, licenseFilePath);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return true;
   }

   private void UpdateXmlFile(Document doc, String licenseFilePath) throws Exception {
      FileOutputStream fos = null;

      try {
         TransformerFactory tFactory = TransformerFactory.newInstance();
         Transformer transformer = tFactory.newTransformer();
         Node node = doc.getDocumentElement();
         DOMSource source = new DOMSource(node);
         fos = new FileOutputStream(new File(licenseFilePath));
         StreamResult result = new StreamResult(fos);
         transformer.transform(source, result);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         if (fos != null) {
            fos.close();
         }
      }
   }

   private Element createPropertyElement(Document docu, String name, String value, String limitValue) {
      Element ele = docu.createElement("Properties");
      if (name != null) {
         ele.setAttribute("Name", name);
      }

      if (value != null) {
         if (name.equals("Expiry") && value.indexOf("-") == -1) {
            Calendar cal = Calendar.getInstance();
            cal.add(5, Integer.parseInt(value));
            Date date = LUtil.getCurrentDate(cal);
            SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
            String expiryDate = df.format(date).toString();
            ele.setAttribute("Value", expiryDate);
         } else {
            ele.setAttribute("Value", value);
         }
      }

      if (limitValue != null) {
         ele.setAttribute("Limit", limitValue);
      }

      return ele;
   }

   private Element getElementByName(Element element, String tag) {
      NodeList list = element.getElementsByTagName(tag);
      int listLen = list.getLength();

      for (int c = 0; c < listLen; c++) {
         Node childNode = list.item(c);
         if (childNode.getNodeType() != 3) {
            return (Element)childNode;
         }
      }

      return null;
   }

   private ArrayList getNewComponents(Document document, String licenseFile) throws Exception {
      ArrayList newComponents = new ArrayList();
      InputFileParser parser = new InputFileParser(licenseFile);
      DataClass dataClass = parser.getDataClass();
      User user = dataClass.getUserObject(dataClass.getUserList().get(0).toString());
      if (user == null) {
         return newComponents;
      } else {
         ArrayList ID = user.getIDs();
         int idSize = ID.size();
         this.userID = (String)ID.get(0);
         Details details = dataClass.getDetails(this.userID);

         for (int compCount = 0; compCount < this.oldComponents.size(); compCount++) {
            Component comp = (Component)this.oldComponents.get(compCount);
            String name = comp.getName();
            if (details.isComponentPresent(name)) {
               ArrayList comProp = comp.getProperties();
               if (!comProp.contains("Expiry")) {
                  this.removeComponent(document, name);
                  newComponents.add(comp);
               } else {
                  int index = comProp.indexOf("Expiry");
                  if (comProp.get(index + 1) != null && comProp.get(index + 1).toString().indexOf("-") != -1) {
                     this.removeComponent(document, name);
                     newComponents.add(comp);
                  }
               }
            } else {
               newComponents.add(comp);
            }
         }

         return newComponents;
      }
   }

   private void removeComponent(Node node, String name) {
      if (node.getNodeName().equals("Component")) {
         NamedNodeMap list = node.getAttributes();
         if (list == null) {
            return;
         }

         int length = list.getLength();

         for (int j = 0; j < length; j++) {
            Attr nextAttr = (Attr)list.item(j);
            String attrValue = nextAttr.getValue();
            if (attrValue != null && attrValue.equals(name)) {
               node.getParentNode().removeChild(node);
            }
         }
      } else {
         NodeList list = node.getChildNodes();

         for (int i = 0; i < list.getLength(); i++) {
            this.removeComponent(list.item(i), name);
         }
      }
   }

   private void UpdateKey(Document document, String licenseFile) throws Exception {
      InputFileParser parser = new InputFileParser(licenseFile);
      DataClass dataClass = parser.getDataClass();
      Element compElement = this.getElementByName(this.root, "LicenseKey");
      String encodedKey = Encode.getFinalKey(dataClass.getWholeKeyBuffer());
      Text text = document.createTextNode(encodedKey);
      compElement.replaceChild(text, compElement.getFirstChild());
   }

   private void createElement(Document document) {
      this.compElement = this.getElementByName(this.root, "LicenseeDetails");
      if (this.components != null) {
         int compSize = this.components.size();

         for (int i = 0; i < compSize; i++) {
            Element ele = document.createElement("Component");
            Component comp = (Component)this.components.get(i);
            String compName = comp.getName();
            ele.setAttribute("Name", compName);
            ArrayList props = comp.getProperties();
            ArrayList limitList = comp.getLimitProperties();
            if (props != null) {
               int propSize = props.size();

               for (int j = 0; j < propSize; j += 2) {
                  String propName = (String)props.get(j);
                  int index = limitList.indexOf(propName);
                  if (j + 1 < propSize) {
                     String value = (String)props.get(j + 1);
                     String limitValue = null;
                     if (index != -1) {
                        limitValue = (String)limitList.get(index + 1);
                     }

                     Element propElement = this.createPropertyElement(document, propName, value, limitValue);
                     ele.appendChild(propElement);
                  }
               }
            }

            this.compElement.appendChild(ele);
         }
      }
   }
}
