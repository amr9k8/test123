package com.adventnet.rss.xml;

import java.io.Serializable;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

public class XMLNode implements Serializable {
   public static final int ELEMENT = 1;
   public static final int DOCUMENT = 2;
   public static final int ENTITYREF = 3;
   public static final int COMMENT = 4;
   public static final int PCDATA = 5;
   public static final int CDATA = 6;
   private int nodeType;
   private String nodeValue;
   private String nodeName;
   private Hashtable attributeList;
   private Vector childNodes = new Vector();
   private XMLNode parentNode;
   Vector attrNameVector;

   public int getNodeType() {
      return this.nodeType;
   }

   public void setNodeType(int nType) {
      this.nodeType = nType;
   }

   public String getNodeValue() {
      return this.nodeValue;
   }

   public void setNodeValue(String nValue) {
      this.nodeValue = nValue;
   }

   public String getNodeName() {
      return this.nodeName;
   }

   public void setNodeName(String nName) {
      this.nodeName = nName;
   }

   public Hashtable getAttributeList() {
      return this.attributeList;
   }

   public void setAttributeList(Hashtable attrList) {
      this.attributeList = attrList;
   }

   public Vector getChildNodes() {
      return (Vector)this.childNodes.clone();
   }

   public XMLNode getChildNode(String s) {
      int size = this.childNodes.size();

      for (int i = 0; i < size; i++) {
         if (this.childNodes.elementAt(i).toString().equals(s)) {
            return (XMLNode)this.childNodes.elementAt(i);
         }
      }

      return null;
   }

   public void setChildNodes(Vector childNodesV) {
      this.childNodes = childNodesV;
   }

   public XMLNode getParentNode() {
      return this.parentNode;
   }

   public void setParentNode(XMLNode pNode) {
      this.parentNode = pNode;
   }

   public Object getAttribute(String attrName) {
      return this.attributeList != null ? this.attributeList.get(attrName) : null;
   }

   public Vector getAttrKeysVector() {
      return this.attrNameVector;
   }

   public void setAttribute(String attrName, String attrValue) {
      if (this.attributeList == null) {
         this.attrNameVector = new Vector(5);
         this.attributeList = new Hashtable(5);
      }

      this.attributeList.put(attrName, attrValue);
      if (this.attrNameVector != null) {
         this.attrNameVector.addElement(attrName);
      }
   }

   public void setAttribute(String attrName, Object attrValue) {
      if (this.attributeList == null) {
         this.attrNameVector = new Vector(5);
         this.attributeList = new Hashtable(5);
      }

      this.attributeList.put(attrName, attrValue);
      if (this.attrNameVector != null) {
         this.attrNameVector.addElement(attrName);
      }
   }

   public void removeAttribute(String attrName) {
      this.attributeList.remove(attrName);
   }

   public void addChildNode(XMLNode childNode) {
      childNode.setParentNode(this);
      this.childNodes.addElement(childNode);
   }

   public void deleteNode() {
      this.childNodes.removeAllElements();
   }

   public void deleteChildNode(XMLNode node) {
      if (this.childNodes.contains(node)) {
         this.childNodes.removeElement(node);
      }
   }

   public boolean isLeaf() {
      return this.getChildCount() == 0;
   }

   public int removeFromParent() {
      int count = 0;
      Enumeration e = this.childNodes.elements();

      while (e.hasMoreElements()) {
         XMLNode temp = (XMLNode)e.nextElement();
         if (temp.getChildNodes().size() != 0) {
            count = temp.removeFromParent();
         }
      }

      this.childNodes.removeAllElements();
      this.parentNode.deleteChildNode(this);
      return count + this.childNodes.size();
   }

   public int getChildCount() {
      return this.childNodes.size();
   }

   public Enumeration children() {
      return this.childNodes.elements();
   }

   public Object clone() {
      XMLNode retVal = null;

      try {
         retVal = (XMLNode)super.clone();
         retVal.attributeList = (Hashtable)this.attributeList.clone();
         retVal.childNodes = new Vector();
         if (this.childNodes != null) {
            Enumeration e = this.childNodes.elements();

            while (e.hasMoreElements()) {
               XMLNode childNode = (XMLNode)e.nextElement();
               XMLNode childNodeClone = (XMLNode)childNode.clone();
               retVal.addChildNode(childNodeClone);
            }
         }
      } catch (Exception var5) {
         System.err.println("DeviceTreeNode: exception while cloning");
      }

      return retVal;
   }

   public String toString() {
      return this.getNodeName();
   }
}
