package com.adventnet.rss.xml;

import java.io.File;
import java.io.InputStream;
import java.io.Serializable;
import java.io.StringReader;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class XMLDataReader implements Serializable {
   private XMLNode rootNode;
   private String className;
   private ErrorHandler errHdlr = null;
   public static final int EJB_APPLICATION = 1;
   public static final int APPLICATION = 0;
   boolean doValidate = false;

   public XMLDataReader(InputStream inputStream, int applicationType) {
      this();

      try {
         this.load(inputStream, applicationType);
      } catch (Exception var4) {
         System.out.println("Exception while parsing XML Data:" + var4.getMessage());
         var4.printStackTrace();
      }
   }

   public XMLDataReader(String urlString) {
      this();
      this.load(urlString);
   }

   public XMLDataReader(String urlString, String ClassNameForXMLNode) {
      this();
      this.className = ClassNameForXMLNode;
      this.load(urlString);
   }

   public XMLDataReader(String fileName, boolean isUrl) throws Exception {
      this();
      this.load(fileName, isUrl);
   }

   public XMLDataReader(String fileName, boolean isUrl, boolean doValidate) throws Exception {
      this();
      this.doValidate = doValidate;
      this.load(fileName, isUrl);
   }

   public XMLDataReader(String fileName, boolean isUrl, boolean doValidate, ErrorHandler errHandler) throws Exception {
      this();
      this.doValidate = doValidate;
      this.errHdlr = errHandler;
      this.load(fileName, isUrl);
   }

   public XMLDataReader(InputStream istream) throws Exception {
      this();
      this.load(istream);
   }

   public XMLDataReader(InputStream istream, String ClassNameForXMLNode) {
      this();
      this.className = ClassNameForXMLNode;

      try {
         this.load(istream);
      } catch (SAXParseException var6) {
         System.out.println("Error occured while parsing the uri " + var6.getSystemId() + ", at line " + var6.getLineNumber());
         System.out.println("   " + var6.getMessage());
      } catch (SAXException var7) {
         Exception x = var7.getException();
         (x == null ? var7 : x).printStackTrace();
      } catch (Throwable var8) {
         var8.printStackTrace();
      }
   }

   public XMLDataReader() {
   }

   private void parse(InputSource source) throws Exception {
      if (this.doValidate) {
      }

      DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
      if (this.doValidate) {
         docBuilderFactory.setValidating(true);
      }

      docBuilderFactory.setIgnoringComments(true);
      DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
      if (this.errHdlr != null) {
         docBuilder.setErrorHandler(this.errHdlr);
      }

      Document doc = docBuilder.parse(source);
      this.rootNode = this.getXMLNode(doc.getDocumentElement(), null);
   }

   private void load(String urlString, boolean isUrl) throws Exception {
      String uri = isUrl ? urlString : "file:" + new File(urlString).getAbsolutePath().replace(File.separatorChar, '/');
      InputSource source = new InputSource(uri);
      this.parse(source);
   }

   public void load(String urlString) {
      try {
         this.load(urlString, true);
      } catch (SAXParseException var5) {
         System.out.println("Error occured while parsing the uri " + var5.getSystemId() + ", at line " + var5.getLineNumber());
         System.out.println("   " + var5.getMessage());
      } catch (SAXException var6) {
         Exception x = var6.getException();
         (x == null ? var6 : x).printStackTrace();
      } catch (Throwable var7) {
         var7.printStackTrace();
      }
   }

   public void load(InputStream istream) throws Exception {
      InputSource source = new InputSource(istream);
      this.parse(source);
   }

   public XMLNode getRootNode() {
      return this.rootNode;
   }

   public Vector getRootChildNodes() {
      Vector v = new Vector();
      Enumeration e = this.rootNode.children();

      while (e.hasMoreElements()) {
         v.addElement(e.nextElement());
      }

      return v;
   }

   private XMLNode getXMLNode(Node node, XMLNode pNode) {
      XMLNode xmlNode = null;
      if (this.className != null) {
         try {
            Class clsObj = Class.forName(this.className);
            if (clsObj != null) {
               xmlNode = (XMLNode)clsObj.newInstance();
            }
         } catch (Exception var11) {
            xmlNode = new XMLNode();
         }
      } else {
         xmlNode = new XMLNode();
      }

      xmlNode.setParentNode(pNode);
      if (node.getNodeType() == 8) {
         xmlNode.setNodeType(4);
         xmlNode.setNodeName(node.getNodeName());
         xmlNode.setNodeValue(node.getNodeValue());
      } else if (node.getNodeType() == 1) {
         xmlNode.setNodeType(1);
      } else if (node.getNodeType() == 9) {
         xmlNode.setNodeType(2);
      } else if (node.getNodeType() == 5) {
         xmlNode.setNodeType(3);
      }

      NodeList nl = node.getChildNodes();
      int cnt = nl.getLength();
      Node tmp1Node = null;
      String tmpStr = "";

      for (int i = 0; i < cnt; i++) {
         tmp1Node = nl.item(i);
         if (tmp1Node.getNodeType() == 3) {
            tmpStr = tmpStr + tmp1Node.getNodeValue();
         }
      }

      xmlNode.setNodeValue(tmpStr);
      if (xmlNode.getNodeType() == 4) {
         return xmlNode;
      } else {
         xmlNode.setNodeName(node.getNodeName());
         if (xmlNode.getNodeType() == 3) {
            return xmlNode;
         } else {
            xmlNode.setAttributeList(this.getAttributeList(node));
            Vector childNodes = this.getChildNodesV(node, xmlNode);

            for (int ix = 0; ix < childNodes.size(); ix++) {
               ((XMLNode)childNodes.elementAt(ix)).setParentNode(null);
               xmlNode.addChildNode((XMLNode)childNodes.elementAt(ix));
            }

            return xmlNode;
         }
      }
   }

   private Hashtable getAttributeList(Node eNode) {
      NamedNodeMap list = eNode.getAttributes();
      if (list == null) {
         return null;
      } else {
         int length = list.getLength();
         Hashtable attrList = null;
         if (length > 0) {
            attrList = new Hashtable(length);
         }

         for (int i = 0; i < length; i++) {
            Attr nextAttr = (Attr)list.item(i);
            String attrName = nextAttr.getName();
            String attrValue = nextAttr.getValue();
            attrList.put(attrName, attrValue);
         }

         return attrList;
      }
   }

   private Vector getChildNodesV(Node parentNode, XMLNode pNodeRef) {
      Vector childNodesV = new Vector();
      NodeList nodeList = parentNode.getChildNodes();
      int length = nodeList.getLength();

      for (int i = 0; i < length; i++) {
         Node childNode = nodeList.item(i);
         if (childNode.getNodeType() != 3 && childNode.getNodeType() != 8) {
            XMLNode childXMLNode = this.getXMLNode(childNode, pNodeRef);
            childNodesV.addElement(childXMLNode);
         }
      }

      return childNodesV;
   }

   public void load(InputStream inputStream, int applicationType) throws Exception {
      if (applicationType != 1) {
         this.load(inputStream);
      } else {
         StringBuffer buffy = new StringBuffer();

         int i;
         while ((i = inputStream.read()) != -1) {
            char c = (char)i;
            buffy.append(c);
         }

         String readStr = buffy.toString();
         readStr = this.removeDocType(readStr);
         InputSource source = new InputSource(new StringReader(readStr));
         this.parse(source);
      }
   }

   private String removeDocType(String xmlStr) {
      int docStart = xmlStr.indexOf("<!DOCTYPE");
      if (docStart != -1) {
         int ltCount = 0;
         int gtCount = 0;
         int docEnd = 0;
         int i = docStart;

         while (true) {
            char c = xmlStr.charAt(i);
            if (c == '<') {
               ltCount++;
            } else if (c == '>') {
               gtCount++;
            }

            if (ltCount == gtCount) {
               docEnd = i + 1;
               String var10 = xmlStr.substring(0, docStart);
               String s2 = xmlStr.substring(docEnd);
               xmlStr = var10.concat(s2);
               break;
            }

            i++;
         }
      }

      return xmlStr;
   }

   private XMLNode parseXMLStr(XMLNode myRootNode, String readStr, int close) {
      int open = readStr.indexOf("<", close);
      close = readStr.indexOf(">", open);
      if (open != -1 && close != -1) {
         String subString = readStr.substring(open + 1, close);
         if (subString.toLowerCase().indexOf("xml version") == -1 && !subString.startsWith("!")) {
            XMLNode childNode = new XMLNode();
            childNode.setNodeName(subString);
            int space = subString.indexOf(" ");
            int valueStart = subString.indexOf("=\"");
            Hashtable myTable = new Hashtable();
            boolean firstTime = true;

            while (space != -1 && valueStart != -1) {
               if (firstTime) {
                  String myString = subString.substring(0, space).trim();
                  childNode.setNodeName(myString);
                  firstTime = false;
               }

               String name = subString.substring(space + 1, valueStart).trim();
               int valueEnd = subString.indexOf("\"", valueStart + 2);
               String value = subString.substring(valueStart + 2, valueEnd).trim();
               myTable.put(name, value);
               space = valueEnd + 2;
               valueStart = subString.indexOf("=\"", valueEnd);
            }

            childNode.setAttributeList(myTable);
            String endString = this.appendEndTags(childNode.getNodeName());
            String value = null;
            int i = -1;
            if ((i = readStr.indexOf(endString, close)) != -1) {
               if (close + 1 >= readStr.length()) {
                  return myRootNode;
               }

               if ((value = readStr.substring(close + 1, i)).length() == 0) {
                  value = null;
               } else if (value.indexOf("<") != -1) {
                  this.parseXMLStr(childNode, value, -1);
               } else if (value != null) {
                  childNode.setNodeValue(value);
               }
            }

            if (myRootNode == null) {
               myRootNode = childNode;
            } else if (!childNode.getNodeName().startsWith("/")) {
               myRootNode.addChildNode(childNode);
            }

            if (i != -1) {
               this.parseXMLStr(myRootNode, readStr, i);
            } else {
               this.parseXMLStr(myRootNode, readStr, close);
            }

            return myRootNode;
         } else {
            return this.parseXMLStr(myRootNode, readStr, close);
         }
      } else {
         return myRootNode;
      }
   }

   private String appendEndTags(String str) {
      StringBuffer buff = new StringBuffer(3 + str.length());
      return buff.append("</").append(str).append(">").toString();
   }

   public static void main(String[] args) throws Exception {
      if (args.length != 1) {
         System.out.println("Usage : com.adventnet.utilities.xml.dom.XMLDataReader <xmlFilePath>");
         System.exit(1);
      }

      XMLDataReader reader = new XMLDataReader(args[0], false, true);
      XMLNode root = reader.getRootNode();
      System.out.println("Root : " + root);
      Vector childNodes = root.getChildNodes();
      System.out.println("Child count for " + root + " = " + childNodes.size());
      int i = 0;

      for (int size = childNodes.size(); i < size; i++) {
         XMLNode childNode = (XMLNode)childNodes.get(i);
         System.out.println("Child Node " + i + " = " + childNode.getNodeValue());
         Hashtable hash = childNode.getAttributeList();
         if (hash != null) {
            System.out.println("Att list for " + childNode + " = " + hash);
         }
      }
   }
}
