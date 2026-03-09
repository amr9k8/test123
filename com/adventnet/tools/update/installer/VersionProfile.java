package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.FeatureVersionComp;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.StringTokenizer;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class VersionProfile {
   private static final Logger LOG = Logger.getLogger(VersionProfile.class.getName());
   private static VersionProfile versionProfile = null;
   private static Document document = null;
   public static final int VERSION_NOTPRESENT = 0;
   public static final int CONTEXT_PRESENT = 1;
   public static final int CONTEXT_ADDED = 2;
   public static final int VERSION_ADDED = 3;
   public static final int VERSION_REMOVED = 4;
   public static final int VERSION_PRESENT = 5;
   public static final int CONTEXT_NOTPRESENT = 6;

   private VersionProfile() {
   }

   public static VersionProfile getInstance() {
      if (versionProfile == null) {
         versionProfile = new VersionProfile();
      }

      return versionProfile;
   }

   public void readDocument(String fileName, boolean validation, boolean namespaceAware) {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setValidating(validation);
      factory.setNamespaceAware(namespaceAware);

      try {
         DocumentBuilder builder = factory.newDocumentBuilder();
         this.setErrorHandler(builder);
         if (new File(fileName).exists()) {
            document = builder.parse(new File(fileName));
         }
      } catch (Error var7) {
         var7.printStackTrace();
      } catch (SAXParseException var8) {
         var8.printStackTrace();
         LOG.severe("The line number is " + var8.getLineNumber());
         if (var8.getException() != null) {
            Exception var12 = var8.getException();
            var12.printStackTrace();
         }
      } catch (SAXException var9) {
         LOG.severe("The sxe is " + var9);
         var9.printStackTrace();
         if (var9.getException() != null) {
            Exception x = var9.getException();
            x.printStackTrace();
         }
      } catch (ParserConfigurationException var10) {
         var10.printStackTrace();
      } catch (IOException var11) {
         var11.printStackTrace();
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
            ConsoleOut.println("** Warning, line " + err.getLineNumber() + ", uri " + err.getSystemId());
            ConsoleOut.println("   " + err.getMessage());
         }
      });
   }

   public Element getRootElement() {
      return document == null ? null : document.getDocumentElement();
   }

   public Element getElementByName(Element element, String versionName, String tag) {
      NodeList list = element.getElementsByTagName(tag);
      int listLen = list.getLength();
      int c = 0;

      while (c < listLen) {
         Node childNode = list.item(c);
         if (childNode.getNodeType() == 3) {
            c++;
         } else {
            String str = ((Element)childNode).getAttribute("Name");
            if (str.equals(versionName)) {
               return (Element)childNode;
            }

            c++;
         }
      }

      return null;
   }

   public Element getElementByName(Element element, String tag) {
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

   public void updateXmlFile(String fileName) {
      try {
         TransformerFactory tFactory = TransformerFactory.newInstance();
         Transformer transformer = tFactory.newTransformer();
         Node node = document.getDocumentElement();
         DOMSource source = new DOMSource(node);
         FileOutputStream fos = new FileOutputStream(new File(fileName));
         StreamResult result = new StreamResult(fos);
         transformer.transform(source, result);
      } catch (TransformerConfigurationException var8) {
         ConsoleOut.println("\n** Transformer Factory error");
         ConsoleOut.println("   " + var8.getMessage());
         if (var8.getException() != null) {
            Throwable var11 = var8.getException();
         } else {
            var8.printStackTrace();
         }
      } catch (TransformerException var9) {
         ConsoleOut.println("\n** Transformation error");
         ConsoleOut.println("   " + var9.getMessage());
         if (var9.getException() != null) {
            Throwable x = var9.getException();
         } else {
            var9.printStackTrace();
         }
      } catch (IOException var10) {
         var10.printStackTrace();
      }
   }

   public int addContext(String versionName, String contextName, String fileName, String[] details) {
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      if (version == null) {
         return 0;
      } else {
         int detailLength = details.length;

         for (int i = 0; i < detailLength; i += 2) {
            String key1 = details[i];
            String value1 = details[i + 1];
            if (key1.equals("Size")) {
               String val1 = version.getAttribute(key1);
               int first = Integer.valueOf(val1);
               int second = Integer.valueOf(value1);
               value1 = String.valueOf(first + second);
            } else {
               version.removeAttribute(key1);
            }

            if (value1 != null) {
               version.setAttribute(key1, value1);
            }
         }

         Element context = this.getElementByName(version, contextName, "CONTEXT");
         if (context != null) {
            return 1;
         } else {
            Element child = document.createElement("CONTEXT");
            child.setAttribute("Name", contextName);
            version.appendChild(child);
            this.updateXmlFile(fileName);
            return 2;
         }
      }
   }

   public int addVersion(
      String versionName,
      String contextName,
      String fileName,
      String[] details,
      String pt,
      String compPatchVersion,
      String compPatchOption,
      ArrayList compFeatureList
   ) {
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      if (version == null) {
         if (pt.equals("FP")) {
            this.updateTheRootElem(root, "FPVersions", versionName);
         } else {
            this.updateTheRootElem(root, "Versions", versionName);
         }

         this.updateTheRootElem(root, "AllVersions", versionName);
         Element elem = this.createNode(document, contextName, "VERSION", versionName, details, compPatchVersion, compPatchOption, compFeatureList, pt);
         root.appendChild(elem);
         this.updateXmlFile(fileName);
         return 3;
      } else {
         return 5;
      }
   }

   private void createCompElement(Document doc, Element elem, String compPatchVersion, String compPatchOption, ArrayList compFeatureList, String patchType) {
      if (!patchType.equals("SP")) {
         Element child = doc.createElement("Compatibility");
         if (compPatchOption != null && compPatchVersion != null) {
            Element comPat = doc.createElement("compPatchVersion");
            comPat.setAttribute("option", compPatchOption);
            child.appendChild(comPat);
            Text pcvText = doc.createTextNode(compPatchVersion);
            comPat.appendChild(pcvText);
            child.appendChild(comPat);
         }

         if (compFeatureList != null) {
            int size = compFeatureList.size();

            for (int i = 0; i < size; i += 3) {
               String featureName = (String)compFeatureList.get(i);
               String featureOption = (String)compFeatureList.get(i + 1);
               String featureVersion = (String)compFeatureList.get(i + 2);
               Element fpvElem = doc.createElement("compFPVersion");
               fpvElem.setAttribute("name", featureName);
               fpvElem.setAttribute("option", featureOption);
               Text pcvText = doc.createTextNode(featureVersion);
               fpvElem.appendChild(pcvText);
               child.appendChild(fpvElem);
            }
         }

         elem.appendChild(child);
      }
   }

   private void updateTheRootElem(Element root, String attributeName, String versionName) {
      if (root.hasAttribute(attributeName)) {
         String fpattr = root.getAttribute(attributeName);
         if (fpattr.trim().equals("")) {
            fpattr = versionName;
         } else {
            fpattr = fpattr + "," + versionName;
         }

         root.removeAttribute(attributeName);
         root.setAttribute(attributeName, fpattr);
      } else if (attributeName.equals("FPVersions")) {
         root.setAttribute(attributeName, versionName);
      } else if (attributeName.equals("Versions")) {
         root.setAttribute(attributeName, versionName);
      } else {
         String oldVer = root.getAttribute("Versions");
         String fver = root.getAttribute("FPVersions");
         if (!fver.trim().equals("")) {
            oldVer = oldVer + "," + fver;
         }

         root.setAttribute(attributeName, oldVer);
      }
   }

   public int removeVersion(String versionName, String fileName, String type) {
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      if (version != null) {
         this.updateFile(root, versionName, type, version, fileName);
         boolean bool = root.hasAttribute("AllVersions");
         if (bool) {
            String[] allVersions = this.getArray(root, versionName, "AllVersions");
            String allattr = this.getVersionsToAdd(allVersions);
            root.removeAttribute("AllVersions");
            root.setAttribute("AllVersions", allattr);
            root.setAttribute("lastReverted", versionName);
            this.updateXmlFile(fileName);
         }

         return 4;
      } else {
         return 0;
      }
   }

   private void updateFile(Element root, String versionName, String type, Element elemToRemove, String fileName) {
      String[] versionArray = null;
      String attributeName = null;
      if (type.equals("FP")) {
         attributeName = "FPVersions";
         versionArray = this.getArray(root, versionName, attributeName);
      } else {
         attributeName = "Versions";
         versionArray = this.getArray(root, versionName, attributeName);
      }

      String attr = this.getVersionsToAdd(versionArray);
      if (attr.equals("")) {
         root.removeAttribute(attributeName);
         root.setAttribute(attributeName, attr);
         root.removeChild(elemToRemove);
         this.updateXmlFile(fileName);
      } else {
         root.removeAttribute(attributeName);
         root.setAttribute(attributeName, attr);
         root.removeChild(elemToRemove);
         this.updateXmlFile(fileName);
      }
   }

   private String[] getArray(Element root, String versionName, String attrName) {
      String attribute = root.getAttribute(attrName);
      StringTokenizer st = new StringTokenizer(attribute, ",");
      String[] versionArray = new String[st.countTokens() - 1];
      int i = 0;

      while (st.hasMoreTokens()) {
         String token = st.nextToken();
         if (!token.equals(versionName)) {
            versionArray[i] = token;
            i++;
         }
      }

      return versionArray;
   }

   public int isContextPresent(String versionName, String contextName, String fileName) {
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      if (version == null) {
         return 0;
      } else {
         Element context = this.getElementByName(version, contextName, "CONTEXT");
         return context != null ? 1 : 6;
      }
   }

   public int isVersionPresent(String versionName, String fileName) {
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      return version == null ? 0 : 5;
   }

   public String[] getTheVersions() {
      Element root = this.getRootElement();
      if (root == null) {
         return null;
      } else {
         String attribute = root.getAttribute("Versions");
         StringTokenizer st = new StringTokenizer(attribute, ",");
         String[] versionArray = new String[st.countTokens()];

         for (int i = 0; st.hasMoreTokens(); i++) {
            String token = st.nextToken();
            versionArray[i] = token;
         }

         return versionArray.length == 0 ? null : versionArray;
      }
   }

   public String getLastRevertedVersion() {
      Element root = this.getRootElement();
      return root != null ? root.getAttribute("lastReverted") : null;
   }

   public String[] getAllVersions() {
      Element root = this.getRootElement();
      if (root == null) {
         return null;
      } else {
         String attribute = root.getAttribute("AllVersions");
         if (attribute.trim().equals("")) {
            attribute = root.getAttribute("Versions");
         }

         StringTokenizer st = new StringTokenizer(attribute, ",");
         String[] versionArray = new String[st.countTokens()];

         for (int i = 0; st.hasMoreTokens(); i++) {
            String token = st.nextToken();
            versionArray[i] = token;
         }

         return versionArray.length == 0 ? null : versionArray;
      }
   }

   public String[] getTheContext(String versionName) {
      Element root = this.getRootElement();
      if (root != null) {
         Element version = this.getElementByName(root, versionName, "VERSION");
         if (version != null) {
            NodeList list = version.getElementsByTagName("CONTEXT");
            int listLen = list.getLength();
            String[] versionArray = new String[listLen];
            int c = 0;

            while (c < listLen) {
               Node childNode = list.item(c);
               if (childNode.getNodeType() == 3) {
                  c++;
               } else {
                  String str = ((Element)childNode).getAttribute("Name");
                  versionArray[c] = str;
                  c++;
               }
            }

            return versionArray;
         }
      }

      return null;
   }

   public String getTheAdditionalDetail(String versionName, String option) {
      String value = null;
      Element root = this.getRootElement();
      Element version = this.getElementByName(root, versionName, "VERSION");
      if (version != null) {
         value = version.getAttribute(option);
      }

      return value;
   }

   public void createDocument(
      String fileName,
      String versionName,
      String contextName,
      String[] details,
      String pt,
      String compPatchVersion,
      String compPatchOption,
      ArrayList compFeatureList
   ) {
      String patchType = pt;
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

      try {
         DocumentBuilder builder = factory.newDocumentBuilder();
         this.setErrorHandler(builder);
         File out = new File(fileName);
         if (!out.exists()) {
            out.createNewFile();
         }

         document = builder.newDocument();
         Element glob = document.createElement("VERSION-DETAILS");
         String[] verName = new String[]{versionName};
         String string = this.getVersionsToAdd(verName);
         if (patchType.equals("FP")) {
            glob.setAttribute("FPVersions", string);
         } else {
            glob.setAttribute("Versions", string);
         }

         glob.setAttribute("AllVersions", string);
         glob.appendChild(
            this.createNode(document, contextName, "VERSION", versionName, details, compPatchVersion, compPatchOption, compFeatureList, patchType)
         );
         document.appendChild(glob);
         this.updateXmlFile(fileName);
      } catch (ParserConfigurationException var16) {
         var16.printStackTrace();
      } catch (IOException var17) {
         var17.printStackTrace();
      }
   }

   private String getVersionsToAdd(String[] contextList) {
      String string = "";
      int length = contextList.length;

      for (int i = 0; i < length; i++) {
         if (i == length - 1) {
            string = string + contextList[i];
         } else {
            string = string + contextList[i] + ",";
         }
      }

      return string;
   }

   private Element createNode(
      Document doc,
      String value,
      String name,
      String key,
      String[] details,
      String compPatchVersion,
      String compPatchOption,
      ArrayList compFeatureList,
      String patchType
   ) {
      Element childNode = doc.createElement(name);
      childNode.setAttribute("Name", key);
      int detailLength = details.length;

      for (int i = 0; i < detailLength; i += 2) {
         String key1 = details[i];
         String value1 = details[i + 1];
         if (value1 != null) {
            childNode.setAttribute(key1, value1);
         }
      }

      if (value != null || !value.equals("")) {
         Element child = doc.createElement("CONTEXT");
         child.setAttribute("Name", value);
         childNode.appendChild(child);
      }

      this.createCompElement(doc, childNode, compPatchVersion, compPatchOption, compFeatureList, patchType);
      return childNode;
   }

   public String[] getTheFPVersions() {
      Element root = this.getRootElement();
      if (root == null) {
         return null;
      } else {
         String attribute = root.getAttribute("FPVersions");
         StringTokenizer st = new StringTokenizer(attribute, ",");
         String[] versionArray = new String[st.countTokens()];

         for (int i = 0; st.hasMoreTokens(); i++) {
            String token = st.nextToken();
            versionArray[i] = token;
         }

         return versionArray.length == 0 ? null : versionArray;
      }
   }

   public FeatureVersionComp getVersionCompatibility(String versionName) {
      Element root = this.getRootElement();
      if (root == null) {
         return null;
      } else {
         Element version = this.getElementByName(root, versionName, "VERSION");
         if (version == null) {
            return null;
         } else {
            Node subChildNode = this.getElementByName(version, "Compatibility");
            NodeList patchchildList = subChildNode.getChildNodes();
            int plength = patchchildList.getLength();
            int pcount = 0;
            String patchChild = null;
            FeatureVersionComp fpComp = new FeatureVersionComp();

            while (pcount < plength) {
               Node child = patchchildList.item(pcount);
               if (child.getNodeType() != 1) {
                  pcount++;
               } else {
                  if (!child.getNodeName().equals("compFPVersion") && !child.getNodeName().equals("compPatchVersion")) {
                     ConsoleOut.println("INVALID NODE:" + child.getNodeName());
                     break;
                  }

                  if (child.getNodeName().equals("compFPVersion")) {
                     String feature = ((Element)child).getAttribute("name");
                     String featureOption = ((Element)child).getAttribute("option");
                     String featureValue = child.getFirstChild().getNodeValue();
                     fpComp.addVersion(feature, featureOption, featureValue);
                  }

                  if (child.getNodeName().equals("compPatchVersion")) {
                     String option = ((Element)child).getAttribute("option");
                     String value = child.getFirstChild().getNodeValue();
                     fpComp.setCompPatchOption(option);
                     fpComp.setCompPatchVersion(value);
                  }

                  pcount++;
               }
            }

            return fpComp;
         }
      }
   }
}
