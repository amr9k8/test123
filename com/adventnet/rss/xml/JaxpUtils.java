package com.adventnet.rss.xml;

import java.util.ArrayList;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class JaxpUtils {
   static Document doc = null;
   private static final String TRUE_STRING = new String("T");
   private static final String FALSE_STRING = new String("F");

   public static Node getNodeByName(Node parent, String name) {
      NodeList nodeList = parent.getChildNodes();
      int nodeList_length = nodeList.getLength();

      for (int i = 0; i < nodeList_length; i++) {
         Node childNode = nodeList.item(i);
         String childNodeName = childNode.getNodeName();
         if (name.equals(childNodeName)) {
            return childNode;
         }
      }

      return null;
   }

   public static Node getNodeByName(NodeList parent, String name) {
      if (parent != null) {
         int cnt = parent.getLength();

         for (int j = 0; j < cnt; j++) {
            Node child = parent.item(j);
            if (child.getNodeType() == 1 && child.getNodeName().equals(name)) {
               return child;
            }
         }
      }

      return null;
   }

   public static ArrayList getNodeListByName(Node parent, String name) {
      NodeList nodeList = parent.getChildNodes();
      int nodeList_length = nodeList.getLength();
      ArrayList list = new ArrayList();

      for (int i = 0; i < nodeList_length; i++) {
         Node childNode = nodeList.item(i);
         String childNodeName = childNode.getNodeName();
         if (name.equals(childNodeName)) {
            list.add(childNode);
         }
      }

      return list;
   }

   public static Node getFirstChildOfNodeByName(Node parent, String name) {
      Node firstNode = getNodeByName(parent, name);
      return firstNode != null ? firstNode.getFirstChild() : null;
   }

   public static Element getElementNode(String elementName) {
      return doc.createElement(elementName);
   }

   static {
      try {
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         DocumentBuilder db = dbf.newDocumentBuilder();
         doc = db.newDocument();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }
}
