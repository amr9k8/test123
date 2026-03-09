package com.adventnet.webclient.util;

import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import org.w3c.dom.Element;

public class XmlTreeModel implements TreeModel {
   public XmlTreeNode rootNode = null;

   public XmlTreeModel(Element xmlElement) {
      this.rootNode = new XmlTreeNode(xmlElement, null);
   }

   public void addTreeModelListener(TreeModelListener listener) {
   }

   public Object getChild(Object parent, int index) {
      return null;
   }

   public int getChildCount(Object parent) {
      return 0;
   }

   public int getIndexOfChild(Object parent, Object child) {
      return 0;
   }

   public Object getRoot() {
      return this.rootNode;
   }

   public boolean isLeaf(Object node) {
      return false;
   }

   public void removeTreeModelListener(TreeModelListener listener) {
   }

   public void valueForPathChanged(TreePath path, Object newValue) {
   }
}
