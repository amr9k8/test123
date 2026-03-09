package com.adventnet.webclient.util;

import java.util.Enumeration;
import java.util.Vector;
import javax.swing.tree.TreeNode;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class XmlTreeNode implements TreeNode {
   private Element rootElement = null;
   private Vector childList = new Vector();
   private XmlTreeNode parent = null;

   public XmlTreeNode(Element xmlElement, XmlTreeNode parent) {
      this.rootElement = xmlElement;
      NodeList list = this.rootElement.getChildNodes();
      int size = list.getLength();

      for (int i = 0; i < size; i++) {
         Node node = list.item(i);
         if (node != null && node.getNodeType() == 1) {
            Element childNode = (Element)node;
            this.childList.add(new XmlTreeNode(childNode, this));
         }
      }

      this.parent = parent;
   }

   public Enumeration children() {
      return null;
   }

   public boolean getAllowsChildren() {
      return true;
   }

   public TreeNode getChildAt(int childIndex) {
      return (XmlTreeNode)this.childList.get(childIndex);
   }

   public int getChildCount() {
      return this.childList.size();
   }

   public int getIndex(TreeNode node) {
      return 0;
   }

   public TreeNode getParent() {
      return this.parent;
   }

   public boolean isLeaf() {
      boolean hasChilds = this.rootElement.hasChildNodes();
      return !hasChilds;
   }

   public Object getUserObject() {
      return this.rootElement;
   }
}
