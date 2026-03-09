package com.adventnet.rss.xml;

public class XMLUtils {
   private static final String TRUE_STRING = new String("T");
   private static final String FALSE_STRING = new String("F");

   public static boolean booleanValue(Object val) {
      if (val == null) {
         return false;
      } else {
         return val.toString().equalsIgnoreCase(TRUE_STRING) ? true : new Boolean(val.toString());
      }
   }

   public static String trueFalse(boolean value) {
      return value ? TRUE_STRING : FALSE_STRING;
   }

   public static XMLNode getXMLNode(String name) {
      XMLNode node = new XMLNode();
      node.setNodeName(name);
      node.setNodeType(1);
      return node;
   }
}
